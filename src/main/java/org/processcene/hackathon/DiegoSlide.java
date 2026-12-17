package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

/**
 * Diego's Demo: two animated slides. No MongoDB, Solr or Docker needed to show them.
 * <ul>
 *   <li>DOCKER: a diagram of the stack in the devcontainer (app, mongod, mongot, solr and the loaders that fill
 *       them) and, in the app container, the pipeline that puts a desktop window in a browser: the Java app
 *       draws on Xvfb (a virtual X11 screen), x11vnc shares that screen over VNC, noVNC shows it as a web page.
 *       Steps 0, 1, 2 light up the whole stack, the display pipeline, then the data loaders.</li>
 *   <li>LEARNINGS: what we learned building with Claude, in three columns that appear one step at a time.
 *       Each point says who it came from: the hackathon notes doc, or this build.</li>
 * </ul>
 */
public class DiegoSlide extends BaseSlide {
  public enum Kind { DOCKER, LEARNINGS }

  private static final int BLUE = 0xFF5CC6FF, LIME = 0xFFB1FF05;

  private static final String[][] CAPTIONS_DOCKER = {
      {"One command", "docker compose up starts the app, MongoDB with Search, Solr and the loaders that fill them"},
      {"A screen with no screen", "Xvfb is a virtual X11 display, x11vnc shares it over VNC, noVNC shows it as a web page"},
      {"Data loads itself", "sample_mflix into MongoDB, then the movies, tagger and GeoNames into Solr; later starts skip it"}};

  // Pipeline in the app container, left to right
  private static final String[][] PIPE = {
      {"ProcessCene", "Java 21 + JOGL", "Asks X11 for a window and draws with OpenGL, as on a desktop."},
      {"Xvfb :1", "virtual X11", "X11 server in memory: a 1080p screen, no monitor. Mesa draws OpenGL on the CPU."},
      {"x11vnc", "VNC server :5900", "Shares that screen over VNC: pixels out, keys and clicks in."},
      {"noVNC", "web page :6080", "websockify turns VNC into a WebSocket; a web page paints it and sends keys back."}};
  private static final String[] GAP_LABELS = {"X11 protocol", "screen pixels", "VNC (RFB)"};

  // Learnings: {text, who}. Who is a person from the hackathon notes doc, or "this build".
  private static final String[] COLUMN_TITLES = {"Claude is great at", "Do it yourself", "Habits that helped"};
  private static final String[][][] LEARNINGS = {
      {
          {"Running it and looking. Tour screenshots caught bugs a compiler never would.", "this build"},
          {"Debug output: it picked up our print-debugging tricks.", "Erik"},
          {"Leaving // TODO: markers in the code as it goes.", "Erik"},
          {"The UI. Blown away.", "Pavel"}},
      {
          {"Simple edits, like renaming a class: the IDE is faster and costs no tokens.", "Diego"},
          {"Doc pages can be wrong. The mongot config from the docs failed; the one inside the image worked.", "this build"},
          {"Check what it wrote. A wait loop on a field that never appears ran its full ten minutes.", "this build"}},
      {
          {"Rules for git: you are the only author, short messages, ask before committing.", "Diego"},
          {"A notes folder in the repo (context/), so every session starts informed.", "this build"},
          {"Ask it to review a PR: it ran PR #11 and found a Linux-only warning.", "this build"},
          {"Start every session with /status and /model.", "the team"}}};

  private final Kind kind;
  private final String kicker;
  private final float[] reveal = new float[3];   // 0..1 per step, eased toward 1 once the step is reached
  private float pipe_e = 0.9f, data_e = 0.9f;    // DOCKER: how lit the pipeline / the data row is
  private int start_ms = -1, last_frame = -10;

  public DiegoSlide(Kind kind) {
    super(switch (kind) {
      case DOCKER -> "Run it all in Docker";
      case LEARNINGS -> "What we learned building with Claude";
    });
    this.kind = kind;
    this.kicker = switch (kind) {
      case DOCKER -> "SECTION 03  ·  DEVCONTAINER";
      case LEARNINGS -> "SECTION 03  ·  LEARNINGS";
    };
  }

  @Override
  public int getNumberOfSteps() {
    return 2;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.frameCount - last_frame > 2) {   // (re)entering the slide: start the animation again
      start_ms = p.millis();
      java.util.Arrays.fill(reveal, 0);
      pipe_e = 0.9f;
      data_e = 0.9f;
    }
    last_frame = p.frameCount;
    for (int i = 0; i < reveal.length; i++) reveal[i] += ((step >= i ? 1 : 0) - reveal[i]) * 0.10f;
    float intro = ease(Math.min(1, (p.millis() - start_ms) / 700f));

    p.theme.header(p, kicker, getTitle());
    switch (kind) {
      case DOCKER -> drawDocker(p, step, intro);
      case LEARNINGS -> drawLearnings(p, step, intro);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }

  // ---------------------------------------------------------------- DOCKER

  private void drawDocker(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    int line = p.theme.color_by_name("line");
    int panel = p.theme.color_by_name("panel");
    float[] pipe_target = {0.9f, 1f, 0.3f}, data_target = {0.9f, 0.3f, 1f};
    pipe_e += (pipe_target[step] - pipe_e) * 0.10f;
    data_e += (data_target[step] - data_e) * 0.10f;
    float pa = 255 * intro * (0.35f + 0.65f * pipe_e);   // pipeline alpha
    float da = 255 * intro * (0.35f + 0.65f * data_e);   // data row alpha
    float t = p.millis() / 1000f;

    // The Docker box and the app container inside it
    p.noFill();
    p.stroke(line, 255 * intro);
    p.strokeWeight(1.5f);
    p.rect(80, 236, 720, 500, 16);
    p.theme.monoFont(p, 13);
    p.fill(muted, 255 * intro);
    p.noStroke();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("docker compose", 98, 256);

    p.fill(panel, 120 * intro);
    p.stroke(accent, 120 * intro * (0.4f + 0.6f * pipe_e));
    p.rect(100, 270, 680, 234, 12);
    p.noStroke();
    p.fill(accent, pa);
    p.theme.monoFont(p, 14);
    p.text("app", 116, 292);

    // Pipeline boxes
    float bw = 142, gap = 30, by = 304, bh = 170;
    for (int i = 0; i < PIPE.length; i++) {
      float bx = 116 + i * (bw + gap);
      float appear = ease(Math.min(1, Math.max(0, (p.millis() - start_ms - i * 160) / 600f)));
      p.fill(0xFF011520, 235 * appear * intro * (0.5f + 0.5f * pipe_e));
      p.stroke(accent, pa * appear);
      p.strokeWeight(step == 1 ? 2.2f : 1.5f);
      p.rect(bx, by + (1 - appear) * 14, bw, bh, 10);
      p.noStroke();
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.monoFont(p, 17);
      p.fill(accent, pa * appear);
      p.text(PIPE[i][0], bx + 10, by + 28 + (1 - appear) * 14);
      p.theme.monoFont(p, 12);
      p.fill(muted, pa * appear);
      p.text(PIPE[i][1], bx + 10, by + 48 + (1 - appear) * 14);
      p.theme.bodyFont(p, 13);
      p.fill(p.theme.foreground, pa * appear * (0.55f + 0.45f * pipe_e));
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.textLeading(17);
      p.text(PIPE[i][2], bx + 10, by + 64, bw - 18, bh - 66);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    // Arrows between pipeline boxes, with pixels flowing right and a few key presses flowing back
    float ay = by + 100;
    for (int i = 0; i < 3; i++) {
      float x0 = 116 + i * (bw + gap) + bw + 3, x1 = x0 + gap - 6;
      p.stroke(accent, pa * 0.8f);
      p.strokeWeight(2);
      p.line(x0, ay, x1, ay);
      arrowHead(p, x1, ay, accent, pa, false);
      p.noStroke();
      dots(p, x0, ay, x1, ay, accent, pa, t, 2);
      dots(p, x1, ay + 18, x0, ay + 18, BLUE, pa * 0.9f, t * 0.6f, 1);
      p.theme.monoFont(p, 12);
      p.fill(muted, pa);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text(GAP_LABELS[i], x0 + gap / 2f, 492);
    }

    // The browser, outside Docker
    float brx = 830, bry = 304, brw = 130;
    p.theme.monoFont(p, 13);
    p.fill(muted, 255 * intro);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("your computer", brx, 292);
    p.fill(0xFF011520, 235 * intro);
    p.stroke(LIME, pa);
    p.strokeWeight(step == 1 ? 2.2f : 1.5f);
    p.rect(brx, bry, brw, 100, 10);
    p.noStroke();
    p.fill(LIME, pa * 0.35f);
    p.rect(brx + 1, bry + 1, brw - 2, 20, 9, 9, 0, 0);
    for (int d = 0; d < 3; d++) {
      p.fill(LIME, pa);
      p.circle(brx + 14 + d * 14, bry + 11, 6);
    }
    p.fill(accent, pa * 0.5f);
    p.rect(brx + 14, bry + 36, brw - 28, 46, 5);
    p.fill(0xFF011520, pa);
    p.triangle(brx + brw / 2f - 7, bry + 46, brx + brw / 2f - 7, bry + 72, brx + brw / 2f + 13, bry + 59);
    p.theme.monoFont(p, 17);
    p.fill(LIME, pa);
    p.text("Browser", brx, bry + 128);
    p.theme.monoFont(p, 12);
    p.fill(muted, pa);
    p.text("localhost:6080", brx, bry + 148);
    float nvx = 116 + 3 * (bw + gap) + bw + 3;
    p.stroke(LIME, pa * 0.8f);
    p.strokeWeight(2);
    p.line(nvx, ay, brx - 4, ay);
    arrowHead(p, brx - 4, ay, LIME, pa, false);
    p.noStroke();
    dots(p, nvx, ay, brx - 4, ay, LIME, pa, t, 2);
    dots(p, brx - 4, ay + 18, nvx, ay + 18, BLUE, pa * 0.9f, t * 0.6f, 1);
    p.theme.monoFont(p, 12);
    p.fill(muted, pa);
    p.textAlign(PApplet.CENTER, PApplet.BASELINE);
    p.text("WebSocket", (nvx + brx) / 2f + 2, 492);

    // The services, and the app reading them
    String[][] services = {{"mongod", "MongoDB 9.0.4, replica set"}, {"mongot", "MongoDB Search 0.60.1"}, {"solr", "Solr 9.11.0"}};
    float sw = 212, sy = 530, sh = 76, sgap = 22;
    for (int i = 0; i < 3; i++) {
      float sx = 100 + i * (sw + sgap);
      p.fill(panel, 255 * intro * (0.35f + 0.65f * Math.max(data_e, step == 1 ? 0.6f : 0)));
      p.stroke(BLUE, da);
      p.strokeWeight(1.5f);
      p.rect(sx, sy, sw, sh, 10);
      p.noStroke();
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.monoFont(p, 17);
      p.fill(BLUE, da);
      p.text(services[i][0], sx + 14, sy + 30);
      p.theme.monoFont(p, 12);
      p.fill(muted, da);
      p.text(services[i][1], sx + 14, sy + 54);
    }
    // app -> mongod and app -> solr
    for (int i : new int[]{0, 2}) {
      float cx = 100 + i * (sw + sgap) + sw / 2f;
      p.stroke(BLUE, 150 * intro * (0.35f + 0.65f * data_e));
      p.strokeWeight(1.5f);
      p.line(cx, 504, cx, sy - 2);
      p.noStroke();
      dots(p, cx, 504, cx, sy - 2, BLUE, da, t, 1);
    }
    // mongot follows mongod
    p.stroke(BLUE, 150 * intro * (0.35f + 0.65f * data_e));
    p.strokeWeight(1.5f);
    p.line(100 + sw + 2, sy + sh / 2f, 100 + sw + sgap - 2, sy + sh / 2f);
    p.noStroke();

    // Loaders: run once, then exit
    String[][] loaders = {{"mongo-init", "rs.initiate + mongot user"}, {"sample-data", "restore sample_mflix + search indexes"}, {"solr-init", "movies, tagger, geonames cores"}};
    float ly = 642, lh = 72;
    for (int i = 0; i < 3; i++) {
      float lx = 100 + i * (sw + sgap);
      p.fill(0xFF011520, 200 * intro);
      p.stroke(accent, da);
      p.strokeWeight(1.5f);
      p.rect(lx, ly, sw, lh, 10);
      p.noStroke();
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.monoFont(p, 16);
      p.fill(accent, da);
      p.text(loaders[i][0], lx + 14, ly + 28);
      p.theme.bodyFont(p, 13);
      p.fill(muted, da);
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(loaders[i][1], lx + 14, ly + 40, sw - 24, 30);
      // up to the service it fills
      float cx = lx + sw / 2f;
      p.stroke(accent, 150 * intro * (0.35f + 0.65f * data_e));
      p.strokeWeight(1.5f);
      p.line(cx, ly - 2, cx, sy + sh + 3);
      arrowHead(p, cx, sy + sh + 3, accent, da, true);
      p.noStroke();
      dots(p, cx, ly - 2, cx, sy + sh + 3, accent, da, t, 1);
    }
    // sample-data hands the Solr files to solr-init
    float hx0 = 100 + (sw + sgap) + sw + 2, hx1 = 100 + 2 * (sw + sgap) - 2, hy = ly + lh / 2f;
    p.stroke(accent, da * 0.8f);
    p.strokeWeight(1.5f);
    p.line(hx0, hy, hx1, hy);
    arrowHead(p, hx1, hy, accent, da, false);
    p.noStroke();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    captions(p, CAPTIONS_DOCKER, step, 1000, 262, 430, intro);
  }

  /** Small arrow head with its tip at (x, y): pointing right, or up if vertical. */
  private static void arrowHead(PApplet p, float x, float y, int color, float alpha, boolean vertical) {
    p.noStroke();
    p.fill(color, alpha);
    if (vertical) p.triangle(x, y, x - 5, y + 9, x + 5, y + 9);
    else p.triangle(x + 1, y, x - 8, y - 5, x - 8, y + 5);
  }

  /** Dots travelling from (x0, y0) to (x1, y1). */
  private static void dots(PApplet p, float x0, float y0, float x1, float y1, int color, float alpha, float t, int n) {
    p.noStroke();
    for (int d = 0; d < n; d++) {
      float u = (t * 0.9f + d / (float) n) % 1;
      p.fill(color, alpha * (1 - Math.abs(u - 0.5f) * 1.2f));
      p.circle(PApplet.lerp(x0, x1, u), PApplet.lerp(y0, y1, u), 7);
    }
  }

  // ---------------------------------------------------------------- LEARNINGS

  private void drawLearnings(ProcessCene p, int step, float intro) {
    int[] colors = {p.theme.color_by_name("accent"), p.theme.color_by_name("amber"), BLUE};
    float cw = 420, gap = 40, y0 = 240, ch = 500;
    for (int c = 0; c < 3; c++) {
      float x = 80 + c * (cw + gap);
      float seen = ease(Math.min(1, reveal[c] * 1.5f));
      boolean on = c == step;
      float a = 255 * intro * (0.15f + 0.85f * seen);
      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), a);
      p.stroke(colors[c], (on ? 255 : 90) * intro * (0.2f + 0.8f * seen));
      p.strokeWeight(on ? 2.5f : 1.5f);
      p.rect(x, y0 + (1 - seen) * 24, cw, ch, 14);
      p.noStroke();
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 30);
      p.fill(colors[c], a);
      p.text(COLUMN_TITLES[c], x + 24, y0 + 50 + (1 - seen) * 24);

      float y = y0 + 84 + (1 - seen) * 24;
      for (String[] item : LEARNINGS[c]) {
        p.theme.bodyFont(p, 18);
        p.textLeading(24);
        p.textAlign(PApplet.LEFT, PApplet.TOP);
        p.fill(p.theme.foreground, a);
        float th = textHeight(p, item[0], cw - 48, 24);
        p.text(item[0], x + 24, y, cw - 48, th + 4);
        p.theme.monoFont(p, 12);
        p.fill(colors[c], a * 0.85f);
        p.text(item[1].toUpperCase(), x + 24, y + th + 6);
        y += th + 6 + 16 + 14;
      }
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  /** Height of text wrapped to width w, by greedy word wrap, at the current font. */
  private static float textHeight(PApplet p, String text, float w, float leading) {
    int lines = 1;
    float x = 0;
    for (String word : text.split(" ")) {
      float ww = p.textWidth(word + " ");
      if (x + ww > w && x > 0) {
        lines++;
        x = 0;
      }
      x += ww;
    }
    return lines * leading;
  }

  // ---------------------------------------------------------------- helpers

  /** The three captions on the right: the one for this step is bright, with a marker; the others stay dim. */
  private void captions(ProcessCene p, String[][] items, int step, float x, float y, float w, float intro) {
    int accent = p.theme.color_by_name("accent");
    for (int i = 0; i < items.length; i++) {
      boolean on = i == step;
      float seen = ease(Math.min(1, reveal[i] * 1.5f));
      float cy = y + i * 150;
      p.noStroke();
      p.fill(accent, (on ? 255 : 70) * intro);
      p.rect(x, cy - 4, 5, 112, 3);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 30);
      p.fill(on ? p.theme.foreground : p.theme.color_by_name("muted"), (on ? 255 : 150) * intro);
      p.text(items[i][0], x + 24, cy + 30);
      p.theme.bodyFont(p, 19);
      p.fill(p.theme.color_by_name("muted"), (on ? 255 : 110) * intro * (0.4f + 0.6f * seen));
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(items[i][1], x + 24, cy + 42, w - 24, 90);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  private static float ease(float t) {
    return 1 - (1 - t) * (1 - t) * (1 - t);
  }
}
