package org.processcene.mongodb.search;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.util.Random;

import static org.processcene.mongodb.search.MongoDarkTheme.*;

/**
 * A section opener in the dark Galaxy look: a big outlined section number, kicker, headline and
 * subtitle over a full-bleed animation. Each {@link Style} is a different animation, so every section
 * of a talk gets its own entrance. Cheap per frame (a few hundred shapes at 20fps).
 */
public class SectionSplashSlide extends BaseSlide {
  public enum Style {
    /** Stars streaming out of a vanishing point. */
    WARP,
    /** Columns of falling search terms, each column a word being typed. */
    RAIN,
    /** Drifting points joined to their near neighbors, like a KNN graph. */
    CONSTELLATION,
    /** Layered ribbons of sine waves. */
    WAVES,
    /** The slowly turning MongoDB galaxy. */
    GALAXY
  }

  private final int number;
  private final String kicker, headline, subtitle;
  private final Style style;
  private String[] words = {"lucene", "token", "$search", "analyzer", "posting", "score", "facet", "vector",
      "knn", "bm25", "phrase", "highlight", "mongot", "solr", "index", "query", "stem", "ngram"};

  private float[] xs, ys, zs, vx, vy;
  private int[] word_of, offset;
  private Galaxy galaxy;
  private int start_ms = -1, last_frame = -10;

  /**
   * @param number   section number, drawn large and outlined (0 for none)
   * @param kicker   small mono line above the headline, e.g. "SECTION 02  ·  PAVEL DUCHOVNY"
   * @param headline big headline; "\n" splits it onto two lines
   */
  public SectionSplashSlide(String title, int number, String kicker, String headline, String subtitle, Style style) {
    super(title);
    this.number = number;
    this.kicker = kicker;
    this.headline = headline;
    this.subtitle = subtitle;
    this.style = style;
  }

  /** The words the RAIN style drops. */
  public SectionSplashSlide words(String... words) {
    this.words = words;
    return this;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    Random r = new Random(number * 31L + style.ordinal());
    int n = switch (style) {
      case WARP -> 420;
      case RAIN -> 46;
      case CONSTELLATION -> 95;
      default -> 0;
    };
    xs = new float[n];
    ys = new float[n];
    zs = new float[n];
    vx = new float[n];
    vy = new float[n];
    word_of = new int[n];
    offset = new int[n];
    for (int i = 0; i < n; i++) {
      xs[i] = r.nextFloat() * 2 - 1;
      ys[i] = r.nextFloat() * 2 - 1;
      zs[i] = r.nextFloat();
      vx[i] = (r.nextFloat() - 0.5f) * 0.6f;
      vy[i] = (r.nextFloat() - 0.5f) * 0.6f;
      word_of[i] = r.nextInt(words.length);
      offset[i] = r.nextInt(4000);
    }
    if (style == Style.GALAXY) galaxy = new Galaxy(p, 1500, 1080, 390, 360, 300, 11 + number);
  }

  @Override
  public boolean drawsOwnFooter() {
    return true;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    super.draw(p, step);
    MongoDarkTheme t = (MongoDarkTheme) p.theme;
    if (p.frameCount - last_frame > 2) start_ms = p.millis();  // (re)entering the slide: replay the intro
    last_frame = p.frameCount;
    float secs = p.millis() / 1000f;
    float intro = clamp((p.millis() - start_ms) / 900f);  // eases the text in after each (re)visit

    p.background(BG);
    grid(p, 48);
    switch (style) {
      case WARP -> warp(p, secs);
      case RAIN -> rain(p, t, secs);
      case CONSTELLATION -> constellation(p, secs);
      case WAVES -> waves(p, secs);
      case GALAXY -> galaxy.drawRotated(p, secs / 60f * PApplet.TWO_PI, 160);
    }

    // A soft scrim on the left, so the text reads over the animation
    p.noStroke();
    for (int i = 0; i < 24; i++) {
      p.fill(BG, 200 * (1 - i / 24f));
      p.rect(i * 32, 0, 32, p.height);
    }

    float slide = (1 - easeOutCubic(intro)) * 60;
    if (number > 0) {
      p.textFont(t.headline, 420);
      p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
      p.fill(GREEN, 28 * intro);
      p.text(String.format("%02d", number), p.width - 60 + slide, p.height - 90);
    }

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.textFont(t.mono, 16);
    p.fill(GREEN, 255 * intro);
    p.text(kicker, 80 - slide, 210);

    p.textFont(t.headline, 140);
    p.fill(GREEN, 255 * intro);
    String[] lines = headline.split("\n");
    float y = 345;
    for (String line : lines) {
      p.text(line, 72 - slide, y);
      y += 130;
    }

    if (subtitle != null) {
      p.textFont(t.body, 28);
      p.fill(WHITE, 255 * intro);
      p.text(subtitle, 80 - slide, y - 130 + 70);
    }

    t.footer(p);
  }

  // ---------- the animations ----------

  private void warp(PApplet p, float secs) {
    float cx = p.width * 0.68f, cy = p.height * 0.48f;
    for (int i = 0; i < xs.length; i++) {
      float z = (zs[i] - secs * 0.12f) % 1f;
      if (z < 0) z += 1;
      float depth = 0.04f + z;
      float sx = cx + xs[i] * 520 / depth, sy = cy + ys[i] * 330 / depth;
      float tail = 0.03f;
      float px = cx + xs[i] * 520 / (depth + tail), py = cy + ys[i] * 330 / (depth + tail);
      float a = 255 * clamp((1 - z) * 1.4f);
      p.stroke(i % 9 == 0 ? LIME : (i % 3 == 0 ? GREEN : WHITE), a);
      p.strokeWeight(1 + 2.2f * (1 - z));
      p.line(px, py, sx, sy);
    }
    p.noStroke();
  }

  private void rain(PApplet p, MongoDarkTheme t, float secs) {
    p.textFont(t.mono, 18);
    p.textAlign(PApplet.CENTER, PApplet.BASELINE);
    float col_w = p.width / (float) xs.length, lh = 22;
    for (int i = 0; i < xs.length; i++) {
      String w = words[word_of[i]];
      float speed = 90 + zs[i] * 140;
      float head = ((secs * 1000 + offset[i]) / 1000f * speed) % (p.height + 400) - 100;
      for (int k = 0; k < w.length(); k++) {
        float y = head - (w.length() - 1 - k) * lh;
        if (y < -lh || y > p.height + lh) continue;
        boolean lead = k == w.length() - 1;
        p.fill(lead ? WHITE : GREEN, lead ? 255 : 70 + 150 * (k + 1f) / w.length());
        p.text(w.charAt(k), col_w * (i + 0.5f), y);
      }
    }
  }

  private void constellation(PApplet p, float secs) {
    int n = xs.length;
    float[] px = new float[n], py = new float[n];
    for (int i = 0; i < n; i++) {
      float x = 0.5f + 0.5f * PApplet.sin(xs[i] * 7 + secs * vx[i] * 0.5f);
      float y = 0.5f + 0.5f * PApplet.cos(ys[i] * 7 + secs * vy[i] * 0.5f);
      px[i] = 420 + x * (p.width - 460);
      py[i] = 40 + y * (p.height - 130);
    }
    float reach = 150;
    for (int i = 0; i < n; i++) {
      for (int j = i + 1; j < n; j++) {
        float d = PApplet.dist(px[i], py[i], px[j], py[j]);
        if (d < reach) {
          p.stroke(GREEN, 150 * (1 - d / reach));
          p.strokeWeight(1.2f);
          p.line(px[i], py[i], px[j], py[j]);
        }
      }
    }
    p.noStroke();
    for (int i = 0; i < n; i++) {
      float pulse = 0.6f + 0.4f * PApplet.sin(secs * 2 + i);
      p.fill(i % 7 == 0 ? LIME : GREEN, 220 * pulse);
      p.circle(px[i], py[i], 4 + 5 * zs[i]);
    }
  }

  private void waves(PApplet p, float secs) {
    p.noFill();
    int ribbons = 7;
    for (int r = 0; r < ribbons; r++) {
      float f = r / (float) (ribbons - 1);
      int c = p.lerpColor(GREEN, PURPLE, f);
      p.stroke(c, 150);
      p.strokeWeight(2.2f);
      p.beginShape();
      for (int x = 380; x <= p.width + 20; x += 12) {
        float u = x / (float) p.width;
        float y = p.height * 0.5f
            + PApplet.sin(u * 9 + secs * (0.8f + 0.25f * r) + r) * (70 + 40 * f)
            + PApplet.sin(u * 23 - secs * 1.3f + r * 2) * 18
            + (r - ribbons / 2f) * 34;
        p.vertex(x, y);
      }
      p.endShape();
    }
    p.noStroke();
  }
}
