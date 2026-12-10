package org.processcene.mongodb.search;

import processing.core.PApplet;
import processing.core.PGraphics;

import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

import static org.processcene.mongodb.search.MongoDarkTheme.*;

/**
 * Every document as a star in a three-armed spiral galaxy.
 *
 * Star i is document index i+1 (DocumentAvatar.id / ResponseDocument.id are 1-based), so a search
 * hit can be traced back to "its" star. Positions are seeded, so every slide built with the same
 * seed and geometry shows the same galaxy. The field is rendered once into an offscreen buffer;
 * per frame we only blit it and draw a handful of twinkling stars.
 */
public class Galaxy {
  private final float[] xs;
  private final float[] ys;
  private final float cx, cy;
  private final int gw, gh;
  private final PGraphics field;

  public Galaxy(PApplet p, int n, float cx, float cy, float rx, float ry, long seed) {
    this.cx = cx;
    this.cy = cy;
    this.xs = new float[n];
    this.ys = new float[n];
    this.gw = (int) (2 * rx + 80);
    this.gh = (int) (2 * ry + 80);

    Random rnd = new Random(seed);
    int arms = 3;
    for (int i = 0; i < n; i++) {
      float u = rnd.nextFloat();
      float r = 0.03f + 0.97f * (float) Math.pow(u, 1.25);          // denser core
      float spread = 0.30f * (1.15f - r);
      float a = (i % arms) * PApplet.TWO_PI / arms + r * 3.4f + (float) rnd.nextGaussian() * spread;
      float jitter = 7f * (float) rnd.nextGaussian();
      xs[i] = cx + PApplet.cos(a) * r * rx + jitter;
      ys[i] = cy + PApplet.sin(a) * r * ry + jitter * 0.7f;
    }

    field = p.createGraphics(gw, gh);
    field.beginDraw();
    field.clear();
    field.noStroke();

    // soft core glow
    for (int k = 14; k > 0; k--) {
      field.fill(GREEN, 4);
      field.ellipse(gw / 2f, gh / 2f, rx * 0.9f * k / 14f, ry * 0.9f * k / 14f);
    }

    Random paint = new Random(seed * 31 + 7);
    for (int i = 0; i < n; i++) {
      float px = xs[i] - cx + gw / 2f;
      float py = ys[i] - cy + gh / 2f;
      float roll = paint.nextFloat();
      int c;
      float alpha;
      float size;
      if (roll < 0.04f) {
        c = LIME; alpha = 170; size = 2.4f;
      } else if (roll < 0.22f) {
        c = GREEN; alpha = 120 + paint.nextFloat() * 90; size = 1.6f + paint.nextFloat();
      } else {
        c = GREEN_D; alpha = 60 + paint.nextFloat() * 100; size = 1.1f + paint.nextFloat() * 1.2f;
      }
      field.fill(c, alpha);
      field.ellipse(px, py, size, size);
    }
    field.endDraw();
  }

  public float x(int index) { return xs[index]; }

  public float y(int index) { return ys[index]; }

  public int size() { return xs.length; }

  public float left() { return cx - gw / 2f; }

  public float top() { return cy - gh / 2f; }

  public int width() { return gw; }

  public int height() { return gh; }

  public void draw(PApplet p) {
    p.image(field, cx - gw / 2f, cy - gh / 2f);
  }

  /** Cover the galaxy with translucent background, to push it into the background. */
  public void dim(PApplet p, float alpha) {
    if (alpha <= 0) return;
    p.noStroke();
    p.fill(BG, alpha);
    p.rect(cx - gw / 2f, cy - gh / 2f, gw, gh);
  }

  public void twinkle(PApplet p, int count) {
    p.noStroke();
    ThreadLocalRandom r = ThreadLocalRandom.current();
    for (int k = 0; k < count; k++) {
      int i = r.nextInt(xs.length);
      p.fill(GREEN, 35);
      p.ellipse(xs[i], ys[i], 9, 9);
      p.fill(GREEN, 220);
      p.ellipse(xs[i], ys[i], 2.6f, 2.6f);
    }
  }

  /** Draw the whole galaxy spun by angle around its centre (title slide). */
  public void drawRotated(PApplet p, float angle, int twinkles) {
    p.pushMatrix();
    p.translate(cx, cy);
    p.rotate(angle);
    p.image(field, -gw / 2f, -gh / 2f);
    p.translate(-cx, -cy);
    twinkle(p, twinkles);
    p.popMatrix();
  }
}
