package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Everything else the branch did, as a living word cloud: each feature a pill in its builder's color, drifting and
 * bouncing off the edges and off each other, linked to its neighbors by faint constellation lines. In the middle, a
 * MongoDB leaf drawn from curves breathes inside three orbiting rings and sheds sparkles. On entry the pills burst
 * out of the leaf to their places; hover one to stop it and bring it forward.
 */
public class FeatureCloudSlide extends BaseSlide {
  /** A feature: its blurb, how big to draw it (1-3), and the initials of whoever built it. */
  public record Item(String text, int weight, String... who) {}

  private static final float[] SIZES = {0, 14, 17, 21};
  private static final float SPEED_MIN = 14, SPEED_MAX = 34;   // px per second
  private static final float LINK = 190;                       // constellation lines below this distance

  private final String kicker;
  private final List<Item> items;
  private final Map<String, String> people;   // initials -> name, in legend order
  private final Map<String, String> colors;   // initials -> theme color name

  // per-pill state, built on the first draw (text widths need the font)
  private float[] x, y, vx, vy, w, h;
  private int[] color;
  private boolean laid_out = false;

  private final List<float[]> sparks = new ArrayList<>();      // x, y, vx, vy, age, life
  private final Random random = new Random(17);                // the same cloud every time
  private int start_ms = -1, last_ms = -1, last_frame = -10;

  public FeatureCloudSlide(String title, String kicker, List<Item> items, Map<String, String> people,
                           Map<String, String> colors) {
    super(title);
    this.kicker = kicker;
    this.items = items;
    this.people = people;
    this.colors = colors;
  }

  // ---------------------------------------------------------------- layout

  private float top(ProcessCene p) { return 214; }
  private float bottom(ProcessCene p) { return p.height - 120; }
  private float leafX(ProcessCene p) { return p.width / 2f; }
  private float leafY(ProcessCene p) { return (top(p) + bottom(p)) / 2f; }

  private void layout(ProcessCene p) {
    int n = items.size();
    x = new float[n]; y = new float[n]; vx = new float[n]; vy = new float[n];
    w = new float[n]; h = new float[n];
    color = new int[n];
    for (int i = 0; i < n; i++) {
      Item it = items.get(i);
      p.theme.bodyFont(p, SIZES[it.weight()]);
      w[i] = p.textWidth(it.text()) + 42;
      h[i] = SIZES[it.weight()] + 18;
      color[i] = p.theme.color_by_name(colors.getOrDefault(it.who().length > 0 ? it.who()[0] : "", "accent"));
      float a = random.nextFloat() * PApplet.TWO_PI;
      float s = SPEED_MIN + random.nextFloat() * (SPEED_MAX - SPEED_MIN);
      vx[i] = PApplet.cos(a) * s;
      vy[i] = PApplet.sin(a) * s;
    }

    // Flow the pills into rows, in a shuffled order, leaving the leaf's box clear; any that don't fit go anywhere
    List<Integer> order = new ArrayList<>();
    for (int i = 0; i < n; i++) order.add(i);
    java.util.Collections.shuffle(order, random);
    float margin = p.theme.margin, left = margin, right = p.width - margin;
    float lx0 = leafX(p) - 190, lx1 = leafX(p) + 190, ly0 = leafY(p) - 150, ly1 = leafY(p) + 150;
    float cx = left, cy = top(p), row_h = 0;
    for (int i : order) {
      boolean placed = false;
      while (!placed && cy + h[i] <= bottom(p)) {
        if (cx + w[i] > right) { cx = left; cy += row_h + 10; row_h = 0; continue; }
        boolean in_leaf = cx < lx1 && cx + w[i] > lx0 && cy < ly1 && cy + h[i] > ly0;
        if (in_leaf) { cx = lx1 + 10; continue; }
        x[i] = cx + w[i] / 2; y[i] = cy + h[i] / 2;
        cx += w[i] + 14 + random.nextFloat() * 16;
        row_h = Math.max(row_h, h[i]);
        placed = true;
      }
      if (!placed) {
        x[i] = left + w[i] / 2 + random.nextFloat() * (right - left - w[i]);
        y[i] = top(p) + h[i] / 2 + random.nextFloat() * (bottom(p) - top(p) - h[i]);
      }
    }
    // Untangle whatever overlaps before anyone sees it
    for (int pass = 0; pass < 400; pass++) {
      separate(p, -1, false);
      bounds(p, -1);
    }
    laid_out = true;
  }

  // ---------------------------------------------------------------- physics

  private void step(ProcessCene p, float dt, int hovered) {
    int n = items.size();
    for (int i = 0; i < n; i++) {
      if (i == hovered) continue;
      x[i] += vx[i] * dt;
      y[i] += vy[i] * dt;
    }
    for (int pass = 0; pass < 4; pass++) {
      bounds(p, hovered);
      separate(p, hovered, pass == 0);   // velocities trade once a frame; the other passes only untangle
    }
    bounds(p, hovered);
    // keep everyone cruising: speeds drift back into range after collisions
    for (int i = 0; i < n; i++) {
      float s = (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i]);
      float target = Math.max(SPEED_MIN, Math.min(SPEED_MAX, s));
      if (s > 0.001f && s != target) { vx[i] *= target / s; vy[i] *= target / s; }
    }
  }

  /** Keep pills inside the area and out of the leaf, bouncing their velocities off whatever they hit. */
  private void bounds(ProcessCene p, int hovered) {
    int n = items.size();
    float left = p.theme.margin, right = p.width - p.theme.margin, top = top(p), bottom = bottom(p);
    float lcx = leafX(p), lcy = leafY(p);
    for (int i = 0; i < n; i++) {
      if (i == hovered) continue;
      // bounce off the edges
      if (x[i] - w[i] / 2 < left) { x[i] = left + w[i] / 2; vx[i] = Math.abs(vx[i]); }
      if (x[i] + w[i] / 2 > right) { x[i] = right - w[i] / 2; vx[i] = -Math.abs(vx[i]); }
      if (y[i] - h[i] / 2 < top) { y[i] = top + h[i] / 2; vy[i] = Math.abs(vy[i]); }
      if (y[i] + h[i] / 2 > bottom) { y[i] = bottom - h[i] / 2; vy[i] = -Math.abs(vy[i]); }
      // and off the leaf: an ellipse around its middle
      float dx = (x[i] - lcx) / (150 + w[i] / 2), dy = (y[i] - lcy) / (120 + h[i] / 2);
      float d2 = dx * dx + dy * dy;
      if (d2 < 1 && d2 > 0.0001f) {
        float d = (float) Math.sqrt(d2), nx = dx / d, ny = dy / d;
        x[i] = lcx + nx * (150 + w[i] / 2);
        y[i] = lcy + ny * (120 + h[i] / 2);
        float dot = vx[i] * nx + vy[i] * ny;
        if (dot < 0) { vx[i] -= 2 * dot * nx; vy[i] -= 2 * dot * ny; }
      }
    }
  }

  /** Pills off each other: separate along the smaller overlap; with trade, swap velocities on that axis. */
  private void separate(ProcessCene p, int hovered, boolean trade) {
    int n = items.size();
    for (int i = 0; i < n; i++) {
      for (int j = i + 1; j < n; j++) {
        float ox = (w[i] + w[j]) / 2 + 8 - Math.abs(x[i] - x[j]);
        float oy = (h[i] + h[j]) / 2 + 8 - Math.abs(y[i] - y[j]);
        if (ox <= 0 || oy <= 0) continue;
        boolean fi = i == hovered, fj = j == hovered;
        if (ox < oy) {
          float sgn = Math.signum(x[i] - x[j]) == 0 ? 1 : Math.signum(x[i] - x[j]);
          if (!fi) x[i] += sgn * ox * (fj ? 1 : 0.5f);
          if (!fj) x[j] -= sgn * ox * (fi ? 1 : 0.5f);
          if (trade && (vx[i] - vx[j]) * sgn < 0) { float t = vx[i]; vx[i] = vx[j]; vx[j] = t; }
        } else {
          float sgn = Math.signum(y[i] - y[j]) == 0 ? 1 : Math.signum(y[i] - y[j]);
          if (!fi) y[i] += sgn * oy * (fj ? 1 : 0.5f);
          if (!fj) y[j] -= sgn * oy * (fi ? 1 : 0.5f);
          if (trade && (vy[i] - vy[j]) * sgn < 0) { float t = vy[i]; vy[i] = vy[j]; vy[j] = t; }
        }
      }
    }
  }

  // ---------------------------------------------------------------- drawing

  @Override
  public void draw(ProcessCene p, int step) {
    int now = p.millis();
    if (p.frameCount - last_frame > 2) {   // (re)entered: replay the burst
      start_ms = now;
      last_ms = now;
      sparks.clear();
    }
    last_frame = p.frameCount;
    if (!laid_out) layout(p);
    float t = (now - start_ms) / 1000f;
    float dt = Math.min(0.1f, (now - last_ms) / 1000f);
    last_ms = now;

    float top = p.theme.header(p, items.size() + " more  ·  " + kicker, getTitle());
    float lcx = leafX(p), lcy = leafY(p);

    // which pill is under the mouse (drawn positions are the physics positions once the burst is over)
    int hovered = -1;
    if (t > 1.6f) {
      for (int i = items.size() - 1; i >= 0; i--) {
        if (Math.abs(p.mouseX - x[i]) < w[i] / 2 && Math.abs(p.mouseY - y[i]) < h[i] / 2) { hovered = i; break; }
      }
    }
    step(p, dt, hovered);

    drawOrbits(p, lcx, lcy, t, false);
    drawLeaf(p, lcx, lcy, t);
    drawSparks(p, lcx, lcy, dt);

    // where each pill is drawn: flying out of the leaf at first, then where the physics has it
    float[] dx = new float[items.size()], dy = new float[items.size()], seen = new float[items.size()];
    for (int i = 0; i < items.size(); i++) {
      float e = ease(clamp((t - 0.15f - i * 0.025f) / 0.9f));
      dx[i] = PApplet.lerp(lcx, x[i], e);
      dy[i] = PApplet.lerp(lcy, y[i], e);
      seen[i] = e;
    }

    // constellation lines between near neighbors
    for (int i = 0; i < items.size(); i++) {
      for (int j = i + 1; j < items.size(); j++) {
        float d = PApplet.dist(dx[i], dy[i], dx[j], dy[j]);
        if (d > LINK) continue;
        float a = 80 * (1 - d / LINK) * Math.min(seen[i], seen[j]);
        p.stroke(p.lerpColor(color[i], color[j], 0.5f), a);
        p.strokeWeight(1);
        p.line(dx[i], dy[i], dx[j], dy[j]);
      }
    }
    p.noStroke();

    drawOrbits(p, lcx, lcy, t, true);   // the near half of each ring passes in front of the leaf

    for (int i = 0; i < items.size(); i++) {
      if (i != hovered) drawPill(p, i, dx[i], dy[i], seen[i], false, t);
    }
    if (hovered >= 0) drawPill(p, hovered, dx[hovered], dy[hovered], 1, true, t);

    drawLegend(p);
    super.draw(p, step);
  }

  private void drawPill(ProcessCene p, int i, float cx, float cy, float seen, boolean hot, float t) {
    Item it = items.get(i);
    float s = (hot ? 1.14f : 1) * (0.4f + 0.6f * seen);
    float bw = w[i] * s, bh = h[i] * s;
    p.pushMatrix();
    p.translate(cx, cy);
    // a soft halo, brighter when hovered; the heavy pills pulse slowly
    float pulse = it.weight() >= 3 ? 0.5f + 0.5f * PApplet.sin(t * 2.2f + i) : 0;
    for (int g = 3; g >= 1; g--) {
      p.fill(color[i], (hot ? 34 : 10 + 10 * pulse) * seen / g);
      p.rect(-bw / 2 - g * 4, -bh / 2 - g * 4, bw + g * 8, bh + g * 8, (bh + g * 8) / 2);
    }
    p.fill(p.theme.color_by_name("panel"), 235 * seen);
    p.stroke(color[i], (hot ? 255 : 170) * seen);
    p.strokeWeight(hot ? 2.5f : 1.5f);
    p.rect(-bw / 2, -bh / 2, bw, bh, bh / 2);
    p.noStroke();
    // the builder's dot, then the blurb
    p.fill(color[i], 255 * seen);
    p.circle(-bw / 2 + 16 * s, 0, 9 * s);
    p.theme.bodyFont(p, SIZES[it.weight()] * s);
    p.fill(hot ? 0xFFFFFFFF : p.theme.foreground, 255 * seen);
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    p.text(it.text(), -bw / 2 + 28 * s, -2 * s);
    if (hot) {   // who built it, under the pill
      StringBuilder names = new StringBuilder();
      for (String who : it.who()) names.append(names.length() > 0 ? " + " : "").append(people.getOrDefault(who, who));
      p.theme.monoFont(p, 14);
      p.fill(color[i]);
      p.textAlign(PApplet.CENTER, PApplet.TOP);
      p.text(names.toString(), 0, bh / 2 + 8);
    }
    p.popMatrix();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  /** The MongoDB leaf, from two curves and a stem, breathing and swaying, with a glow. */
  private void drawLeaf(ProcessCene p, float cx, float cy, float t) {
    float grow = ease(clamp(t / 0.8f));
    float breathe = 1 + 0.035f * PApplet.sin(t * 1.6f);
    int green = p.theme.color_by_name("green"), lime = p.theme.color_by_name("lime");
    p.pushMatrix();
    p.translate(cx, cy + 6);
    p.rotate(PApplet.radians(4) * PApplet.sin(t * 0.7f));
    p.scale(grow * breathe);
    for (int g = 5; g >= 0; g--) {   // glow: the same leaf, wider and fainter
      p.noFill();
      p.stroke(green, g == 0 ? 255 : 26);
      p.strokeWeight(g == 0 ? 2.5f : 4 + g * 7);
      leafShape(p);
    }
    p.noStroke();
    p.fill(green, 70 + 30 * PApplet.sin(t * 1.6f));
    leafShape(p);
    p.fill(green, 150);
    p.beginShape();   // the brighter right half
    p.vertex(0, -118);
    p.bezierVertex(58, -62, 64, 40, 2, 104);
    p.vertex(0, 104);
    p.endShape(PApplet.CLOSE);
    p.stroke(lime, 220);   // the vein and the stem
    p.strokeWeight(2.5f);
    p.line(0, -100, 0, 108);
    p.strokeWeight(4);
    p.line(0, 104, 0, 140);
    p.noStroke();
    p.popMatrix();
  }

  private static void leafShape(PApplet p) {
    p.beginShape();
    p.vertex(0, -118);
    p.bezierVertex(58, -62, 64, 40, 0, 106);
    p.bezierVertex(-64, 40, -58, -62, 0, -118);
    p.endShape(PApplet.CLOSE);
  }

  /** Three tilted rings turning around the leaf, each with a moon; back halves first, front halves after. */
  private void drawOrbits(ProcessCene p, float cx, float cy, float t, boolean front) {
    float grow = ease(clamp((t - 0.3f) / 1.0f));
    if (grow <= 0) return;
    int[] cols = {p.theme.color_by_name("accent"), p.theme.color_by_name("blue"), p.theme.color_by_name("purple")};
    for (int r = 0; r < 3; r++) {
      float tilt = PApplet.radians(-28 + r * 56) + t * 0.05f;
      float rx = (200 + r * 22) * grow, ry = (58 + r * 10) * grow;
      p.pushMatrix();
      p.translate(cx, cy);
      p.rotate(tilt);
      p.noFill();
      p.stroke(cols[r], 70);
      p.strokeWeight(1.5f);
      // the far half is the top of the ellipse (sin < 0), the near half the bottom
      p.arc(0, 0, rx * 2, ry * 2, front ? 0 : PApplet.PI, front ? PApplet.PI : PApplet.TWO_PI);
      float a = t * (0.6f + r * 0.25f) + r * 2.1f;
      boolean moon_front = PApplet.sin(a) >= 0;
      if (moon_front == front) {
        float mx = PApplet.cos(a) * rx, my = PApplet.sin(a) * ry;
        p.noStroke();
        p.fill(cols[r], 60);
        p.circle(mx, my, 22);
        p.fill(cols[r]);
        p.circle(mx, my, 9);
      }
      p.popMatrix();
    }
    p.noStroke();
  }

  /** Sparkles shed from the leaf, drifting up and out, fading. */
  private void drawSparks(ProcessCene p, float cx, float cy, float dt) {
    if (sparks.size() < 70) {
      float a = random.nextFloat() * PApplet.TWO_PI;
      sparks.add(new float[]{cx + PApplet.cos(a) * 40, cy + PApplet.sin(a) * 80,
          (random.nextFloat() - 0.5f) * 60, -20 - random.nextFloat() * 50, 0, 1.5f + random.nextFloat() * 2});
    }
    int lime = p.theme.color_by_name("lime"), green = p.theme.color_by_name("green");
    for (int i = sparks.size() - 1; i >= 0; i--) {
      float[] s = sparks.get(i);
      s[0] += s[2] * dt; s[1] += s[3] * dt; s[4] += dt;
      if (s[4] > s[5]) { sparks.remove(i); continue; }
      float life = 1 - s[4] / s[5];
      p.fill(i % 3 == 0 ? lime : green, 200 * life);
      p.circle(s[0], s[1], 2 + 3 * life);
    }
  }

  private void drawLegend(ProcessCene p) {
    float lx = p.theme.margin, ly = p.height - 88;
    p.theme.bodyFont(p, 18);
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    for (Map.Entry<String, String> e : people.entrySet()) {
      int c = p.theme.color_by_name(colors.getOrDefault(e.getKey(), "accent"));
      p.fill(c);
      p.circle(lx + 6, ly, 10);
      p.fill(p.theme.color_by_name("muted"));
      p.text(e.getValue(), lx + 18, ly - 2);
      lx += 18 + p.textWidth(e.getValue()) + 34;
    }
    p.theme.monoFont(p, 14);
    p.fill(p.theme.color_by_name("axis"));
    p.textAlign(PApplet.RIGHT, PApplet.CENTER);
    p.text("hover one to stop it", p.width - p.theme.margin, ly);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
  private static float ease(float v) { return 1 - (1 - v) * (1 - v) * (1 - v); }
}
