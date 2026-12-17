package org.processcene.core;

import org.apache.lucene.util.Version;
import org.processcene.mongodb.search.MongoDarkTheme;
import processing.core.PApplet;
import processing.core.PImage;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * ProcessCene = Processing + Lucene. The Processing logo draws itself on, the Lucene wordmark assembles
 * from a scattered field of particles (documents finding their place in the index), then PROCESS and CENE
 * slide in and meet. The intro replays each time the slide is entered; afterwards a pen dot keeps tracing
 * the Processing curve, a shimmer sweeps the wordmark, and the particles scatter away from the mouse.
 */
public class AboutProcessCeneSlide extends BaseSlide {

  // Processing 2021 logo, drawn natively from Processing_2021_logo.svg (viewBox 10 -10 710 690):
  // three butt-capped strokes of width 150, painted in this order.
  private static final int P_BLUE = 0xFF0468FF;
  private static final int P_NAVY = 0xFF1F34AB;
  private static final int P_SKY = 0xFF85AEFF;
  private static final int P_WORD = 0xFF3D8BFF;  // P_BLUE, lifted a little so the word reads on a dark background
  private static final float LOGO_S = 0.46f;     // 710 x 690 viewBox -> ~327 x 317 on the canvas
  private static final float LOGO_X = 200, LOGO_Y = 175;  // canvas position of viewBox origin (10, -10)

  // Lucene wordmark (lucene_green_300.png, 300 x 67), resampled into square cells
  private static final int SAMPLE = 2;   // source pixels per cell
  private static final float CELL = 4;   // canvas pixels per cell -> 600 x 134 wordmark
  private static final float LUCENE_X = 760;

  // Timeline (ms after entering the slide)
  private static final int PARTICLES_START = 250, PARTICLES_SPREAD = 1000, PARTICLE_FLIGHT = 1000;
  private static final int PLUS_START = 1900, WORDS_START = 2300, WORDS_MS = 800, TAGLINE_START = 3200;

  private float[] hx, hy, sx, sy, dx, dy, delay;
  private int[] color;
  private float lucene_y, lucene_w, lucene_h;
  private int lucene_green = 0xFF00A97F;  // sampled from the wordmark; the particles keep the exact pixels
  private int lucene_word = 0xFF2CC9A6;   // lucene_green lifted, for the big word, underline and chip

  private int start_ms = -1, last_frame = -10;

  public AboutProcessCeneSlide(String title) {
    super(title);
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    PImage img = p.loadImage(ProcessCene.getFilePathFromResources("lucene_green_300.png"));
    img.loadPixels();
    int cols = img.width / SAMPLE, rows = img.height / SAMPLE;
    lucene_w = cols * CELL;
    lucene_h = rows * CELL;
    lucene_y = logoCenterY() - lucene_h / 2;

    List<float[]> cells = new ArrayList<>();
    List<Integer> colors = new ArrayList<>();
    for (int r = 0; r < rows; r++) {
      for (int c = 0; c < cols; c++) {
        int argb = img.pixels[(r * SAMPLE + SAMPLE / 2) * img.width + c * SAMPLE + SAMPLE / 2];
        if ((argb >>> 24) < 128) continue;
        cells.add(new float[]{LUCENE_X + c * CELL, lucene_y + r * CELL});
        colors.add(argb | 0xFF000000);
      }
    }
    if (!colors.isEmpty()) lucene_green = colors.get(colors.size() / 2);
    lucene_word = p.lerpColor(lucene_green, 0xFFFFFFFF, 0.18f);

    int n = cells.size();
    hx = new float[n]; hy = new float[n]; sx = new float[n]; sy = new float[n];
    dx = new float[n]; dy = new float[n]; delay = new float[n]; color = new int[n];
    Random random = new Random(1999);  // Lucene's birth year; fixed, so every run assembles the same way
    for (int i = 0; i < n; i++) {
      hx[i] = cells.get(i)[0];
      hy[i] = cells.get(i)[1];
      sx[i] = random.nextFloat() * 1500;
      sy[i] = random.nextFloat() * 820;
      // the wordmark fills in roughly left to right, with some scatter
      delay[i] = PARTICLES_START + PARTICLES_SPREAD * (0.6f * (hx[i] - LUCENE_X) / lucene_w + 0.4f * random.nextFloat());
      color[i] = colors.get(i);
    }
  }

  private static float logoCenterY() {
    return LOGO_Y + (335 + 10) * LOGO_S;  // viewBox center y is 335
  }

  private static float lx(float vx) {
    return LOGO_X + (vx - 10) * LOGO_S;
  }

  private static float ly(float vy) {
    return LOGO_Y + (vy + 10) * LOGO_S;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.frameCount - last_frame > 2) {  // (re)entering the slide: replay the intro
      start_ms = p.millis();
      for (int i = 0; i < dx.length; i++) { dx[i] = 0; dy[i] = 0; }
    }
    last_frame = p.frameCount;
    float t = p.millis() - start_ms;

    p.background(p.theme.background);
    p.theme.header(p, "About  ·  ProcessCene = Processing + Lucene", null);

    drawProcessingLogo(p, t);
    drawLucene(p, t);
    drawPlus(p, t);
    drawWords(p, t);
    drawTagline(p, t);

    p.strokeCap(PApplet.ROUND);
    p.strokeJoin(PApplet.MITER);
    p.noStroke();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }

  // ---------- Processing: three strokes draw themselves on ----------

  private void drawProcessingLogo(ProcessCene p, float t) {
    float w = 150 * LOGO_S;
    p.noFill();
    p.strokeCap(PApplet.SQUARE);  // SVG's default butt cap
    p.strokeJoin(PApplet.ROUND);
    p.strokeWeight(w);

    // the "P" bowl: cubic from (400,500) around to (400,100)
    float a = MongoDarkTheme.easeInOutCubic(t / 900f);
    if (a > 0) {
      p.stroke(P_BLUE);
      p.beginShape();
      int segments = Math.max(2, Math.round(48 * a));
      for (int i = 0; i <= segments; i++) {
        float u = a * i / segments;
        p.vertex(lx(p.bezierPoint(400, 700, 700, 400, u)), ly(p.bezierPoint(500, 500, 100, 100, u)));
      }
      p.endShape();
    }
    // the stem, (400,200) down to (100,600)
    float b = MongoDarkTheme.easeOutCubic((t - 500) / 600f);
    if (b > 0) {
      p.stroke(P_NAVY);
      p.line(lx(400), ly(200), lx(PApplet.lerp(400, 100, b)), ly(PApplet.lerp(200, 600, b)));
    }
    // the little flick, (100,300) to (200,500)
    float c = MongoDarkTheme.easeOutCubic((t - 850) / 450f);
    if (c > 0) {
      p.stroke(P_SKY);
      p.line(lx(100), ly(300), lx(PApplet.lerp(100, 200, c)), ly(PApplet.lerp(300, 500, c)));
    }

    // afterwards, a pen keeps tracing the bowl
    if (t > 1400) {
      float fade = MongoDarkTheme.clamp((t - 1400) / 600f);
      float u = ((t - 1400) % 3200) / 3200f;
      u = 0.5f - 0.5f * PApplet.cos(u * PApplet.TWO_PI);  // back and forth, easing at the ends
      float x = lx(p.bezierPoint(400, 700, 700, 400, u));
      float y = ly(p.bezierPoint(500, 500, 100, 100, u));
      p.noStroke();
      for (int r = 5; r >= 1; r--) {
        p.fill(255, 255, 255, 28 * fade);
        p.circle(x, y, r * 9);
      }
      p.fill(255, 255, 255, 230 * fade);
      p.circle(x, y, 10);
    }
  }

  // ---------- Lucene: scattered particles find their place ----------

  private void drawLucene(ProcessCene p, float t) {
    float shimmer_x = LUCENE_X - 150 + ((t - 2600) % 4200) / 2600f * (lucene_w + 300);
    boolean shimmering = t > 2600 && shimmer_x < LUCENE_X + lucene_w + 150;
    boolean mouse_in = p.mouseX >= 0 && p.mouseY >= 0;
    p.noStroke();
    for (int i = 0; i < hx.length; i++) {
      float k = (t - delay[i]) / PARTICLE_FLIGHT;
      if (k <= 0) {
        // waiting: a faint speck where the particle will come from
        p.fill(color[i], 40);
        p.rect(sx[i], sy[i], 2, 2);
        continue;
      }
      float e = MongoDarkTheme.easeOutCubic(k);
      float x = PApplet.lerp(sx[i], hx[i], e);
      float y = PApplet.lerp(sy[i], hy[i], e);

      if (k >= 1) {
        // settled: scatter from the mouse, spring back home
        if (mouse_in) {
          float mx = hx[i] + dx[i] - p.mouseX, my = hy[i] + dy[i] - p.mouseY;
          float d2 = mx * mx + my * my;
          if (d2 < 90 * 90 && d2 > 0.01f) {
            float d = PApplet.sqrt(d2), push = (90 - d) * 0.35f;
            dx[i] += mx / d * push;
            dy[i] += my / d * push;
          }
        }
        dx[i] *= 0.82f;
        dy[i] *= 0.82f;
        x += dx[i];
        y += dy[i];
      }

      int c = color[i];
      if (shimmering) {
        float g = 1 - Math.abs(hx[i] - shimmer_x) / 90f;
        if (g > 0) c = p.lerpColor(c, 0xFFFFFFFF, 0.75f * g);
      }
      float size = k >= 1 ? CELL - 0.6f : PApplet.lerp(2, CELL - 0.6f, e);
      p.fill(c);
      p.rect(x, y, size, size);
    }
  }

  private void drawPlus(ProcessCene p, float t) {
    float a = MongoDarkTheme.easeOutCubic((t - PLUS_START) / 500f);
    if (a <= 0) return;
    float cx = (lx(720) + LUCENE_X) / 2 + 10, cy = logoCenterY();
    float pulse = t > PLUS_START + 500 ? 1 + 0.06f * PApplet.sin((t - PLUS_START) / 380f) : 1;
    float arm = 34 * a * pulse;
    p.pushMatrix();
    p.translate(cx, cy);
    p.rotate((1 - a) * PApplet.HALF_PI);
    p.stroke(p.theme.foreground, 255 * a);
    p.strokeCap(PApplet.ROUND);
    p.strokeWeight(10);
    p.line(-arm, 0, arm, 0);
    p.line(0, -arm, 0, arm);
    p.popMatrix();
  }

  // ---------- PROCESS + CENE ----------

  private void headlineFont(ProcessCene p, float size) {
    if (p.theme instanceof MongoDarkTheme dark && dark.headline != null) {
      p.textFont(dark.headline, size);
    } else {
      p.textSize(size);
    }
  }

  private void drawWords(ProcessCene p, float t) {
    float a = MongoDarkTheme.easeOutCubic((t - WORDS_START) / WORDS_MS);
    if (a <= 0) return;
    headlineFont(p, 132);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    float w_process = p.textWidth("PROCESS"), w_all = p.textWidth("PROCESSCENE");
    float x0 = (p.width - w_all) / 2, y = 645;

    // a spark where the two halves meet
    float flash = MongoDarkTheme.clamp((t - WORDS_START - WORDS_MS + 80) / 600f);
    if (flash > 0 && flash < 1) {
      float seam = x0 + w_process;
      p.noStroke();
      p.fill(255, 255, 255, 120 * (1 - flash));
      p.ellipse(seam, y - 46, 30 + 500 * flash, 130 * (1 - flash) + 6);
    }

    p.fill(P_WORD, 255 * a);
    p.text("PROCESS", PApplet.lerp(-w_process - 40, x0, a), y);
    p.fill(lucene_word, 255 * a);
    p.text("CENE", PApplet.lerp(p.width + 40, x0 + w_process, a), y);

    // underline sweeps out from the seam
    float u = MongoDarkTheme.easeInOutCubic((t - WORDS_START - WORDS_MS) / 600f);
    if (u > 0) {
      float seam = x0 + w_process;
      p.strokeCap(PApplet.ROUND);
      p.strokeWeight(5);
      p.stroke(P_WORD);
      p.line(seam, y + 18, PApplet.lerp(seam, x0, u), y + 18);
      p.stroke(lucene_word);
      p.line(seam, y + 18, PApplet.lerp(seam, x0 + w_all, u), y + 18);
      p.noStroke();
    }
  }

  private void drawTagline(ProcessCene p, float t) {
    float a = MongoDarkTheme.easeOutCubic((t - TAGLINE_START) / 700f);
    if (a <= 0) return;
    float rise = 14 * (1 - a);
    p.theme.bodyFont(p, 26);
    p.textAlign(PApplet.CENTER, PApplet.BASELINE);
    p.fill(p.theme.foreground, 255 * a);
    p.text("Search, visualized: real indexes and real queries, drawn live.", p.width / 2f, 705 + rise);

    String[] chips = {"Processing 4", "Lucene " + Version.LATEST, "MongoDB Search", "Solr"};
    p.theme.monoFont(p, 15);
    float gap = 14, total = -gap;
    for (String s : chips) total += p.textWidth(s) + 28 + gap;
    float x = (p.width - total) / 2, y = 728 + rise;
    int muted = p.theme.color_by_name("muted");
    for (int i = 0; i < chips.length; i++) {
      // the chips land one after another
      float ca = MongoDarkTheme.easeOutCubic((t - TAGLINE_START - 150 - i * 120) / 400f);
      float w = p.textWidth(chips[i]) + 28;
      int c = i == 0 ? P_WORD : i == 1 ? lucene_word : muted;
      p.noFill();
      p.stroke(c, 255 * ca);
      p.strokeWeight(1.5f);
      p.rect(x, y, w, 30, 15);
      p.noStroke();
      p.fill(c, 255 * ca);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.text(chips[i], x + 14, y + 20);
      x += w + gap;
    }
  }
}
