package org.processcene.core;

import processing.core.PApplet;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Exports a deck as a self-contained HTML player: no Java, no Lucene, no live backend needed to view it.
 *
 * It walks the deck exactly like the spacebar does (slide, variation, step). For each step it records the
 * animation (a frame whenever the screen changes, at ANIM_FPS) until the screen settles, then one
 * full-resolution frame of the settled state. Backend results are frozen as they were at export time.
 *
 * Output: {@code <dir>/index.html}, {@code <dir>/frames/*.jpg} and {@code <dir>.zip} of the same, ready to send.
 * Also {@code <dir>/movie.ffconcat}: the frames in order, each with the time it was on screen, then each step's
 * still held PROCESSCENE_MOVIE_STILL_SECONDS (default 1); bin/processcene turns it into {@code <dir>.mp4}.
 * Start it from the Esc menu ("Export to HTML") or with {@code PROCESSCENE_EXPORT=<dir>}.
 */
public class HtmlExporter {
  // capture
  private static final int ANIM_FPS = 8;
  private static final int ANIM_WIDTH = 1200;          // animation frames are smaller than the settled frame
  private static final float ANIM_QUALITY = 0.72f, FINAL_QUALITY = 0.88f;
  private static final int MIN_STEP_MS = 500;          // always look at a step at least this long
  private static final int SETTLE_MS = 900;            // no visible change for this long = settled
  private static final int MAX_STEP_MS = 4000;         // endless animations get cut off here
  private static final int MAX_ANIM_FRAMES = 40;
  // movie.ffconcat: how long each step's settled still is held, on top of the time it took to settle
  private static final double STILL_SECONDS = stillSeconds();
  // change detection: a grid of cells, each the average of a few sampled pixels
  private static final int GRID_W = 150, GRID_H = 82, SAMPLES = 4;
  private static final float CELL_CHANGE = 9f;         // mean luminance difference (0-255) that counts as change
  // A change confined to this many cells (of 12,300; about 0.5% of the screen), measured against the screen as it
  // was at the last big change, doesn't hold off settling: a pulsing label or a blinking cursor. It is still
  // recorded as an animation frame. Change that adds up (typing, a fade-in, a list growing) crosses it and counts.
  private static final int SMALL_CHANGE_CELLS = 60;

  private final ProcessCene p;
  private final File dir;
  private final File frames_dir;
  private final boolean exit_when_done;
  private final ExecutorService encoder = Executors.newSingleThreadExecutor(r -> {
    Thread t = new Thread(r, "html-export-encoder");
    t.setDaemon(true);
    return t;
  });
  private final List<Future<?>> pending = new ArrayList<>();

  private final int start_slide, start_variation, start_step;
  private final List<StepRecord> steps = new ArrayList<>();
  private StepRecord current;
  private int step_start = -1, last_capture = -1, last_change = -1;
  private float[] last_signature;
  private float[] major_signature;   // the screen at the step's last big change
  private int small_changes;         // changes this step that were too small to hold off settling
  private boolean done = false;
  private String status = "";

  private static final class StepRecord {
    int slide, variation, step, variations, steps;
    String title;
    final List<String> anim = new ArrayList<>();
    final List<Integer> anim_ms = new ArrayList<>();
    String still;
    int still_ms;   // when the step settled, from its start
    boolean capped; // hit MAX_STEP_MS instead of settling
  }

  public HtmlExporter(ProcessCene p, File dir, boolean exit_when_done) {
    this.p = p;
    this.dir = dir;
    this.frames_dir = new File(dir, "frames");
    this.exit_when_done = exit_when_done;
    frames_dir.mkdirs();

    Slide s = p.currentSlide();
    start_slide = p.currentSlideIndex();
    start_variation = s.getCurrentVariation();
    start_step = s.getCurrentStep();
    p.setSlide(0);
    System.out.println("HtmlExporter: exporting " + p.getClass().getSimpleName() + " to " + dir);
  }

  private static String exportName(ProcessCene p) {
    String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
    return p.getClass().getSimpleName() + "-" + stamp;
  }

  public static File defaultDir(ProcessCene p) {
    return new File(new File(System.getProperty("user.home"), "ProcessCene Exports"), exportName(p));
  }

  static File createExportDir(ProcessCene p, File parent) throws IOException {
    String base = exportName(p);
    for (int copy = 1; ; copy++) {
      String name = copy == 1 ? base : base + "-" + copy;
      if (new File(parent, name + ".zip").exists()) continue;
      try {
        return Files.createDirectory(parent.toPath().resolve(name)).toFile();
      } catch (FileAlreadyExistsException e) {
        // Another export already has this name. Keep its folder and ZIP together.
      }
    }
  }

  public boolean isDone() {
    return done;
  }

  /**
   * Called at the end of every draw(), after the slide and footer and before any overlay, so only the
   * slide itself is captured.
   */
  public void frame() {
    if (done) return;
    int now = p.millis();
    if (current == null) beginStep(now);

    if (last_capture >= 0 && now - last_capture < 1000 / ANIM_FPS) return;
    last_capture = now;

    p.loadPixels();
    int[] px = p.pixels.clone();
    int pw = p.pixelWidth, ph = p.pixelHeight;
    float[] sig = signature(px, pw, ph);
    boolean changed = last_signature == null || differs(sig, last_signature);
    int t = now - step_start;

    if (changed) {
      last_signature = sig;
      if (major_signature == null || changedCells(sig, major_signature) > SMALL_CHANGE_CELLS) {
        major_signature = sig;
        last_change = now;
      } else {
        small_changes++;
      }
      if (current.anim.size() < MAX_ANIM_FRAMES) {
        String name = String.format("s%03d-a%02d.jpg", steps.size() - 1, current.anim.size());
        current.anim.add(name);
        current.anim_ms.add(t);
        encode(px, pw, ph, ANIM_WIDTH, ANIM_QUALITY, name);
      }
    }

    boolean settled = t >= MIN_STEP_MS && now - last_change >= SETTLE_MS;
    if (settled || t >= MAX_STEP_MS) {
      current.still = String.format("s%03d.jpg", steps.size() - 1);
      current.still_ms = t;
      current.capped = !settled;
      System.out.printf("HtmlExporter: step %d  slide %d v%d step %d  %-40s %s after %,d ms, %d frames%s%n",
          steps.size() - 1, current.slide, current.variation, current.step, "\"" + current.title + "\"",
          settled ? "settled" : "CAPPED ", t, current.anim.size() + 1,
          small_changes > 0 ? String.format(" (%d small changes ignored)", small_changes) : "");
      encode(px, pw, ph, pw, FINAL_QUALITY, current.still);
      // a step that never moved needs no animation: the still is enough
      if (current.anim.size() <= 1) {
        current.anim.clear();
        current.anim_ms.clear();
      }
      current = null;
      if (!p.advance()) finish();
    }
  }

  private void beginStep(int now) {
    Slide s = p.currentSlide();
    current = new StepRecord();
    current.slide = p.currentSlideIndex();
    current.variation = s.getCurrentVariation();
    current.variations = s.getNumberOfVariations();
    current.step = s.getCurrentStep();
    current.steps = s.getNumberOfSteps();
    current.title = s.getTitle() != null ? s.getTitle() : s.getClass().getSimpleName();
    steps.add(current);
    step_start = now;
    last_change = now;
    last_capture = -1;
    last_signature = null;
    major_signature = null;
    small_changes = 0;
    status = String.format("slide %d/%d  ·  %s", current.slide + 1, p.slideCount(), current.title);
  }

  /** Average luminance of GRID_W x GRID_H cells, each sampled SAMPLES x SAMPLES times. */
  private static float[] signature(int[] px, int w, int h) {
    float[] sig = new float[GRID_W * GRID_H];
    for (int gy = 0; gy < GRID_H; gy++) {
      for (int gx = 0; gx < GRID_W; gx++) {
        float sum = 0;
        for (int sy = 0; sy < SAMPLES; sy++) {
          int y = (int) ((gy + (sy + 0.5f) / SAMPLES) * h / GRID_H);
          for (int sx = 0; sx < SAMPLES; sx++) {
            int x = (int) ((gx + (sx + 0.5f) / SAMPLES) * w / GRID_W);
            int c = px[Math.min(h - 1, y) * w + Math.min(w - 1, x)];
            sum += ((c >> 16) & 0xFF) * 0.299f + ((c >> 8) & 0xFF) * 0.587f + (c & 0xFF) * 0.114f;
          }
        }
        sig[gy * GRID_W + gx] = sum / (SAMPLES * SAMPLES);
      }
    }
    return sig;
  }

  private static int changedCells(float[] a, float[] b) {
    int n = 0;
    for (int i = 0; i < a.length; i++) {
      if (Math.abs(a[i] - b[i]) > CELL_CHANGE) n++;
    }
    return n;
  }

  private static boolean differs(float[] a, float[] b) {
    for (int i = 0; i < a.length; i++) {
      if (Math.abs(a[i] - b[i]) > CELL_CHANGE) return true;
    }
    return false;
  }

  /** JPEG-encode a copy of the frame off the draw thread. */
  private void encode(int[] px, int w, int h, int out_w, float quality, String name) {
    pending.add(encoder.submit(() -> {
      BufferedImage src = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      src.setRGB(0, 0, w, h, px, 0, w);
      BufferedImage img = src;
      if (out_w < w) {
        int out_h = Math.round(h * (out_w / (float) w));
        img = new BufferedImage(out_w, out_h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, out_w, out_h, null);
        g.dispose();
      }
      writeJpeg(img, new File(frames_dir, name), quality);
      return null;
    }));
  }

  private static void writeJpeg(BufferedImage img, File file, float quality) throws IOException {
    ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
    ImageWriteParam param = writer.getDefaultWriteParam();
    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
    param.setCompressionQuality(quality);
    try (ImageOutputStream out = ImageIO.createImageOutputStream(file)) {
      writer.setOutput(out);
      writer.write(null, new IIOImage(img, null, null), param);
    } finally {
      writer.dispose();
    }
  }

  /** Esc during the export: stop, keep nothing, go back to where the presenter was. */
  public void cancel() {
    if (done) return;
    done = true;
    encoder.shutdownNow();
    restorePosition();
    p.exportFinished(null, "Export cancelled");
    if (exit_when_done) p.exit();
  }

  private void finish() {
    done = true;
    status = "writing files…";
    String message;
    File index = new File(dir, "index.html");
    try {
      for (Future<?> f : pending) f.get();
      encoder.shutdown();
      encoder.awaitTermination(1, TimeUnit.MINUTES);
      removeUnusedFrames();
      writeHtml(index);
      writeMovieList(new File(dir, "movie.ffconcat"));
      File zip = new File(dir.getParentFile(), dir.getName() + ".zip");
      zip(dir.toPath(), zip);
      long frames = steps.stream().mapToLong(s -> s.anim.size() + 1).sum();
      logTimeSummary();
      message = String.format("Exported %d steps (%d frames) to %s  ·  zip: %s",
          steps.size(), frames, index.getAbsolutePath(), zip.getName());
      System.out.println("HtmlExporter: " + message);
    } catch (Exception e) {
      e.printStackTrace();
      message = "Export failed: " + e;
      index = null;
    }
    restorePosition();
    p.exportFinished(index, message);
    if (exit_when_done) p.exit();
  }

  private void restorePosition() {
    p.setSlide(start_slide);
    Slide s = p.currentSlide();
    if (start_variation > 1) s.setVariation(start_variation);
    s.setStep(start_step);
  }

  /** Where the export's time went: total, how many steps hit the cap, and the slowest steps. */
  private void logTimeSummary() {
    long total_ms = steps.stream().mapToLong(s -> s.still_ms).sum();
    long capped = steps.stream().filter(s -> s.capped).count();
    System.out.printf("HtmlExporter: %d steps recorded in %.1f s; %d hit the %.0f s cap (%.1f s of the total)%n",
        steps.size(), total_ms / 1000.0, capped, MAX_STEP_MS / 1000.0,
        steps.stream().filter(s -> s.capped).mapToLong(s -> s.still_ms).sum() / 1000.0);
    steps.stream().sorted((a, b) -> b.still_ms - a.still_ms).limit(8).forEach(s ->
        System.out.printf("HtmlExporter:   %5.1f s  %s  slide %d v%d step %d  \"%s\"%n",
            s.still_ms / 1000.0, s.capped ? "capped " : "settled", s.slide, s.variation, s.step, s.title));
  }

  // ---------------------------------------------------------------- movie

  private static double stillSeconds() {
    try {
      String s = System.getenv("PROCESSCENE_MOVIE_STILL_SECONDS");
      return (s == null || s.isBlank()) ? 1.0 : Math.max(0.1, Double.parseDouble(s.trim()));
    } catch (NumberFormatException e) {
      return 1.0;
    }
  }

  /**
   * An ffmpeg concat list replaying the deck at the pace it was recorded: each animation frame lasts until the
   * next one (frames are only saved when the screen changed), the last one until the step settled, then the
   * settled still for STILL_SECONDS. A step that never moved shows its still for its settle time plus that.
   */
  private void writeMovieList(File file) throws IOException {
    StringBuilder out = new StringBuilder("ffconcat version 1.0\n");
    String last = null;
    for (StepRecord s : steps) {
      for (int k = 0; k < s.anim.size(); k++) {
        int next_ms = (k + 1 < s.anim.size()) ? s.anim_ms.get(k + 1) : s.still_ms;
        out.append(entry(s.anim.get(k), Math.max(1, next_ms - s.anim_ms.get(k)) / 1000.0));
      }
      double still = STILL_SECONDS + (s.anim.isEmpty() ? s.still_ms / 1000.0 : 0);
      out.append(entry(s.still, still));
      last = s.still;
    }
    if (last != null) out.append("file 'frames/").append(last).append("'\n");  // ffmpeg needs the last file twice
    Files.writeString(file.toPath(), out.toString());
  }

  private static String entry(String frame, double seconds) {
    return String.format(java.util.Locale.ROOT, "file 'frames/%s'\nduration %.3f\n", frame, seconds);
  }

  // ---------------------------------------------------------------- HTML

  private void writeHtml(File index) throws IOException {
    StringBuilder json = new StringBuilder("[");
    for (int i = 0; i < steps.size(); i++) {
      StepRecord s = steps.get(i);
      if (i > 0) json.append(",\n");
      json.append("{\"slide\":").append(s.slide)
          .append(",\"title\":").append(jsonString(s.title))
          .append(",\"variation\":").append(s.variation).append(",\"variations\":").append(s.variations)
          .append(",\"step\":").append(s.step).append(",\"steps\":").append(s.steps)
          .append(",\"still\":").append(jsonString(s.still))
          .append(",\"anim\":[");
      for (int k = 0; k < s.anim.size(); k++) {
        if (k > 0) json.append(",");
        json.append("[").append(jsonString(s.anim.get(k))).append(",").append(s.anim_ms.get(k)).append("]");
      }
      json.append("]}");
    }
    json.append("]");

    String template;
    try (InputStream in = HtmlExporter.class.getResourceAsStream("/export/player.html")) {
      if (in == null) throw new IOException("export/player.html resource is missing");
      template = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    String deck = p.window_title_prefix != null && !p.window_title_prefix.equals("ProcessCene")
        ? p.window_title_prefix : p.getClass().getSimpleName();
    String bg = String.format("#%06X", p.theme.background & 0xFFFFFF);
    String html = template
        .replace("__TITLE__", escapeHtml(deck))
        .replace("__BACKGROUND__", bg)
        .replace("__EXPORTED__", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
        .replace("__STEPS__", json.toString());
    Files.writeString(index.toPath(), html, StandardCharsets.UTF_8);
  }

  /** Steps that never moved keep only their still; drop the animation frame they started with. */
  private void removeUnusedFrames() throws IOException {
    java.util.Set<String> used = new java.util.HashSet<>();
    for (StepRecord s : steps) {
      used.add(s.still);
      used.addAll(s.anim);
    }
    File[] files = frames_dir.listFiles();
    if (files == null) return;
    for (File f : files) {
      if (!used.contains(f.getName())) Files.delete(f.toPath());
    }
  }

  private static String jsonString(String s) {
    if (s == null) return "null";
    StringBuilder b = new StringBuilder("\"");
    for (char c : s.toCharArray()) {
      switch (c) {
        case '"': b.append("\\\""); break;
        case '\\': b.append("\\\\"); break;
        case '\n': b.append("\\n"); break;
        case '<': b.append("\\u003c"); break;   // never close the <script> it lives in
        default:
          if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
      }
    }
    return b.append('"').toString();
  }

  private static String escapeHtml(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
  }

  private static void zip(Path root, File zip) throws IOException {
    try (OutputStream fout = Files.newOutputStream(zip.toPath()); ZipOutputStream out = new ZipOutputStream(fout)) {
      List<Path> files;
      try (var walk = Files.walk(root)) {
        files = walk.filter(Files::isRegularFile).sorted().toList();
      }
      for (Path f : files) {
        out.putNextEntry(new ZipEntry(root.getFileName() + "/" + root.relativize(f).toString().replace(File.separatorChar, '/')));
        Files.copy(f, out);
        out.closeEntry();
      }
    }
  }

  // ---------------------------------------------------------------- on-screen progress (never captured)

  public void drawOverlay() {
    float w = Math.min(760, p.width - 40), h = 56;
    float x = (p.width - w) / 2, y = p.height - h - 18;
    p.push();
    p.noStroke();
    p.fill(0, 190);
    p.rect(x, y, w, h, 12);
    int accent = p.theme.color_by_name("accent");
    p.fill(accent);
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    p.theme.bodyFont(p, 15);
    p.text("Exporting to HTML  ·  " + steps.size() + " steps  ·  " + status, x + 18, y + h / 2 - 8,
        w - 36, 20);
    p.fill(255, 160);
    p.theme.bodyFont(p, 12);
    p.text("Esc cancels. Don't resize the window.", x + 18, y + h / 2 + 12);
    float progress = p.slideCount() > 0 ? (p.currentSlideIndex() + 1f) / p.slideCount() : 0;
    p.fill(255, 40);
    p.rect(x + 18, y + h - 6, w - 36, 3, 2);
    p.fill(accent);
    p.rect(x + 18, y + h - 6, (w - 36) * progress, 3, 2);
    p.pop();
  }
}
