package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.KeyMap;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

/**
 * Afi's Finesse: three animated slides about the fullscreen window and the key bindings menu. Each has
 * three steps (0, 1, 2) that reveal one idea at a time on the right, while the picture on the left moves.
 * <ul>
 *   <li>FULLSCREEN: a miniature screen; the window grows to fullscreen, then to a tall shape, and the
 *       1500x820 canvas scales to fit inside it.</li>
 *   <li>KEYS: the key bindings card; one key is rebound live, and the file it is saved to appears.</li>
 *   <li>ONE_CANVAS: how it works (one canvas, scaled to any window shape), and what it cost.</li>
 * </ul>
 */
public class FinesseSlide extends BaseSlide {
  public enum Kind { BEFORE_AFTER, FULLSCREEN, KEYS, FULL_LIST, ONE_CANVAS, CUE_CARD }

  private static final float CANVAS_W = 1500, CANVAS_H = 820;
  private static final String[][] CAPTIONS_FULLSCREEN = {
      {"A window that fits", "Resizable, and opens as large as your screen allows"},
      {"Shift+F or F11", "Native fullscreen on macOS; maximize elsewhere"},
      {"Any shape", "Scaled to fit, and the grid fills the bars"}};
  private static final String[][] CAPTIONS_KEYS = {
      {"Esc or ?", "A menu over any deck"},
      {"Rebind anything", "Pick an action, press a new key"},
      {"Saved per presenter", "Come back later and your keys are still yours"}};
  private static final String[][] KEY_ROWS = {
      {"Next step", ">", "."},
      {"Previous step", "<", ","},
      {"Toggle fullscreen", "Shift+F", "F11"},
      {"Open the menu", "Esc", "?"}};

  private final Kind kind;
  private final String kicker;
  private final float[] reveal = new float[4];   // 0..1 per step, eased toward 1 once the step is reached
  private float win_w = 380, win_h = 240, chrome = 1;
  private int start_ms = -1, last_frame = -10;

  public FinesseSlide(Kind kind) {
    super(switch (kind) {
      case BEFORE_AFTER -> "Before and after";
      case FULLSCREEN -> "Fullscreen, any screen";
      case KEYS -> "Your keys, your deck";
      case FULL_LIST -> "Every key";
      case ONE_CANVAS -> "One canvas";
      case CUE_CARD -> "Cue card";
    });
    this.kind = kind;
    this.kicker = switch (kind) {
      case BEFORE_AFTER -> "SECTION 04  ·  SCREEN RESOLUTION";
      case FULLSCREEN -> "SECTION 04  ·  SCREEN RESOLUTION";
      case KEYS -> "SECTION 04  ·  KEY BINDINGS";
      case FULL_LIST -> "SECTION 04  ·  KEY BINDINGS";
      case ONE_CANVAS -> "SECTION 04  ·  HOW IT WORKS";
      case CUE_CARD -> "SECTION 04  ·  LIVE DEMO";
    };
  }

  @Override
  public int getNumberOfSteps() {
    return switch (kind) {
      case CUE_CARD -> 3;
      case BEFORE_AFTER -> 1;
      default -> 2;
    };
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.frameCount - last_frame > 2) {   // (re)entering the slide: start the animation again
      start_ms = p.millis();
      java.util.Arrays.fill(reveal, 0);
      win_w = 380;
      win_h = 240;
      chrome = 1;
    }
    last_frame = p.frameCount;
    for (int i = 0; i < reveal.length; i++) reveal[i] += ((step >= i ? 1 : 0) - reveal[i]) * 0.10f;
    float intro = ease(Math.min(1, (p.millis() - start_ms) / 700f));

    p.theme.header(p, kicker, getTitle());
    switch (kind) {
      case BEFORE_AFTER -> drawBeforeAfter(p, step, intro);
      case FULLSCREEN -> drawFullscreen(p, step, intro);
      case KEYS -> drawKeys(p, step, intro);
      case FULL_LIST -> drawFullList(p, step, intro);
      case ONE_CANVAS -> drawOneCanvas(p, step, intro);
      case CUE_CARD -> drawCueCard(p, step, intro);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }

  // ---------------------------------------------------------------- BEFORE_AFTER

  /** Two monitors side by side: the old fixed window (minimize and close only), then the new fullscreen one. */
  private void drawBeforeAfter(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    float after = ease(Math.min(1, reveal[1] * 1.2f));
    float mw = 600, mh = 320, my = 260;
    float lx = 80, rx = 80 + mw + 100;

    // Panel labels
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.theme.monoFont(p, 17);
    p.fill(p.theme.color_by_name("red"), 255 * intro);
    p.text("BEFORE", lx, my - 16);
    p.fill(accent, 255 * after);
    p.text("AFTER", rx, my - 16);

    // BEFORE: a small fixed window floating on a big empty screen
    monitor(p, lx, my, mw, mh, intro);
    float ww = mw * 0.62f, wh = mh * 0.62f;
    float wx = lx + (mw - ww) / 2, wy = my + (mh - wh) / 2;
    p.fill(0xFF011520, 255 * intro);
    p.stroke(p.theme.color_by_name("line"), 255 * intro);
    p.strokeWeight(2);
    p.rect(wx, wy, ww, wh, 6);
    p.noStroke();
    p.fill(p.theme.color_by_name("token_fill"), 255 * intro);
    p.rect(wx + 6, wy + 22, ww - 12, wh - 28, 3);
    p.fill(0xFFFF6960, 255 * intro);
    p.circle(wx + 14, wy + 11, 9);       // close
    p.fill(0xFFFFC010, 255 * intro);
    p.circle(wx + 30, wy + 11, 9);       // minimize
    p.fill(p.theme.color_by_name("axis"), 150 * intro);
    p.circle(wx + 46, wy + 11, 9);       // no fullscreen button: greyed out
    p.theme.monoFont(p, 14);
    p.fill(muted, 255 * intro);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("fixed 1500 x 820", wx + ww / 2, wy + wh / 2 + 8);

    // AFTER: the window fills the screen and the canvas scales to fit
    p.pushStyle();
    monitor(p, rx, my, mw, mh, after);
    float inner = 8;
    p.noStroke();
    p.fill(0xFF011520, 255 * after);
    p.rect(rx + inner, my + inner, mw - 2 * inner, mh - 2 * inner, 6);
    grid(p, rx + inner, my + inner, mw - 2 * inner, mh - 2 * inner, 24, 38 * after);
    float fit = Math.min((mw - 2 * inner - 30) / CANVAS_W, (mh - 2 * inner - 30) / CANVAS_H);
    float cw = CANVAS_W * fit, ch = CANVAS_H * fit;
    p.fill(p.theme.color_by_name("token_fill"), 255 * after);
    p.stroke(accent, 255 * after);
    p.strokeWeight(2);
    p.rect(rx + (mw - cw) / 2, my + (mh - ch) / 2, cw, ch, 4);
    p.noStroke();
    p.fill(accent, 255 * after);
    p.theme.monoFont(p, 16);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("scaled to fit", rx + mw / 2, my + mh / 2);
    p.popStyle();

    // The arrow between them
    float pulse = 0.55f + 0.45f * PApplet.sin(p.millis() / 380f);
    float ax = lx + mw + 50, ay = my + mh / 2;
    p.stroke(accent, 255 * pulse * after);
    p.strokeWeight(3);
    p.line(ax - 28, ay, ax + 28, ay);
    p.line(ax + 28, ay, ax + 16, ay - 10);
    p.line(ax + 28, ay, ax + 16, ay + 10);
    p.noStroke();

    // Captions under each panel
    String[] before = {"Fixed size", "No resize", "No fullscreen button"};
    String[] now = {"Fits your screen", "Resizable", "Shift+F or F11"};
    for (int i = 0; i < 3; i++) {
      float y = my + mh + 46 + i * 34;
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 26);
      p.fill(muted, 255 * intro);
      p.text("x  " + before[i], lx, y);
      float on = ease(Math.max(0, Math.min(1, reveal[1] * 1.6f - i * 0.25f)));
      p.fill(accent, 255 * on);
      p.text("+  " + now[i], rx, y);
    }
  }

  private void monitor(PApplet p, float x, float y, float w, float h, float alpha) {
    p.fill(0xFF011A27, 255 * alpha);
    p.stroke(0xFF2B5566, 255 * alpha);
    p.strokeWeight(3);
    p.rect(x, y, w, h, 14);
    p.noStroke();
  }

  // ---------------------------------------------------------------- FULLSCREEN

  private void drawFullscreen(ProcessCene p, int step, float intro) {
    float mx = 80, my = 250, mw = 800, mh = 470;
    int accent = p.theme.color_by_name("accent");

    // The monitor
    p.fill(p.theme.color_by_name("panel"), 255 * intro);
    p.stroke(p.theme.color_by_name("line"), 255 * intro);
    p.strokeWeight(2);
    p.rect(mx, my, mw, mh, 14);

    // The window tweens between three shapes
    float[][] shapes = {{380, 240}, {mw, mh}, {300, mh}};
    float target_w = shapes[step][0], target_h = shapes[step][1];
    win_w += (target_w - win_w) * 0.10f;
    win_h += (target_h - win_h) * 0.10f;
    chrome += ((step == 1 ? 0 : 1) - chrome) * 0.12f;
    float wx = mx + (mw - win_w) / 2, wy = my + (mh - win_h) / 2;

    p.noStroke();
    p.fill(0xFF011520, 255 * intro);
    p.rect(wx, wy, win_w, win_h, 8 * chrome);
    grid(p, wx, wy, win_w, win_h, 24, 38 * intro);   // the grid runs across the whole window, bars included

    // The 1500x820 canvas, scaled to fit what is left of the window
    float bar = 24 * chrome;
    float fit = Math.min((win_w - 12 * chrome) / CANVAS_W, (win_h - bar - 12 * chrome) / CANVAS_H);
    float cw = CANVAS_W * fit, ch = CANVAS_H * fit;
    float cx = wx + (win_w - cw) / 2, cy = wy + bar + (win_h - bar - ch) / 2;
    p.fill(p.theme.color_by_name("token_fill"), 255 * intro);
    p.stroke(accent, 255 * intro);
    p.strokeWeight(2);
    p.rect(cx, cy, cw, ch, 4);
    grid(p, cx, cy, cw, ch, 24, 60 * intro);
    p.noStroke();
    p.fill(accent, 255 * intro);
    p.theme.monoFont(p, Math.max(10, Math.min(20, cw / 14)));
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("1500 x 820", cx + cw / 2, cy + ch / 2);

    // Window buttons, fading out as it goes fullscreen
    if (chrome > 0.05f) {
      int[] dots = {0xFFFF6960, 0xFFFFC010, 0xFF00ED64};
      for (int i = 0; i < 3; i++) {
        p.fill(dots[i], 255 * chrome * intro);
        p.circle(wx + 14 + i * 16, wy + 12, 9);
      }
    }
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("muted"));
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("one 1500x820 canvas, scaled to fit the window", mx, my + mh + 36);

    // Keys, then the three ideas
    float kx = 940, ky = 250;
    float glow = step == 1 ? 0.5f + 0.5f * PApplet.sin(p.millis() / 260f) : 0;
    float x = kx;
    x += keycap(p, "Shift", x, ky, step == 1, glow) + 10;
    x += keycap(p, "F", x, ky, step == 1, glow) + 22;
    p.theme.bodyFont(p, 22);
    p.fill(p.theme.color_by_name("muted"));
    p.text("or", x, ky + 34);
    x += 44;
    keycap(p, "F11", x, ky, step == 1, glow);
    captions(p, CAPTIONS_FULLSCREEN, step, 940, 370, 480, intro);
  }

  // ---------------------------------------------------------------- KEYS

  private void drawKeys(ProcessCene p, int step, float intro) {
    float cx = 80, cy = 250, cw = 780, ch = 470;
    int accent = p.theme.color_by_name("accent");
    float rebind = reveal[1];
    float saved = reveal[2];

    p.fill(p.theme.color_by_name("panel"), 255 * intro);
    p.stroke(p.theme.color_by_name("line"), 255 * intro);
    p.strokeWeight(2);
    p.rect(cx, cy, cw, ch, 14);
    p.noStroke();
    p.theme.monoFont(p, 15);
    p.fill(accent, 255 * intro);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("KEY BINDINGS", cx + 30, cy + 40);

    for (int i = 0; i < KEY_ROWS.length; i++) {
      String[] row = KEY_ROWS[i];
      float t = ease(Math.max(0, Math.min(1, (p.millis() - start_ms - 150 - i * 140) / 500f)));
      float ry = cy + 66 + i * 86 + (1 - t) * 24;
      boolean live = i == 0 && step >= 1;

      p.noStroke();
      p.fill(p.theme.color_by_name("token_fill"), 190 * t);
      p.rect(cx + 20, ry, cw - 40, 70, 10);
      if (live) {
        p.noFill();
        p.stroke(accent, 255 * Math.min(1, rebind * 2) * t);
        p.strokeWeight(2);
        p.rect(cx + 20, ry, cw - 40, 70, 10);
        p.noStroke();
      }
      p.theme.bodyFont(p, 26);
      p.fill(p.theme.foreground, 255 * t);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(row[0], cx + 44, ry + 33);

      float x = cx + 360;
      for (int k = 1; k < row.length; k++) {
        String label = row[k];
        float glow = 0;
        if (live && k == 1) {   // the first key flips from ">" to "N" part way through
          label = rebind < 0.5f ? row[k] : "N";
          glow = PApplet.sin(PApplet.constrain(rebind, 0, 1) * PApplet.PI);
        }
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        x += keycap(p, label, x, ry + 9, live && k == 1 && rebind > 0.5f, glow) + 12;
      }
      if (live) {
        p.theme.monoFont(p, 15);
        p.textAlign(PApplet.RIGHT, PApplet.CENTER);
        p.fill(rebind < 0.5f ? p.theme.color_by_name("muted") : accent, 255 * t);
        p.text(rebind < 0.5f ? "press a new key..." : "bound", cx + cw - 44, ry + 33);
      }
    }

    // Where it lands
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.theme.monoFont(p, 17);
    p.fill(p.theme.color_by_name("amber"), 255 * saved);
    p.text("saved to ~/.processcene/keys.properties", cx + 30, cy + ch - 24 + (1 - saved) * 12);

    captions(p, CAPTIONS_KEYS, step, 940, 270, 480, intro);
  }

  // ---------------------------------------------------------------- FULL_LIST

  private static final String[] GROUP_TITLES = {"Moving through the deck", "Within a slide", "Shortcuts"};
  private static final int[] GROUP_STARTS = {0, 4, 8};   // same grouping as the Esc menu
  private KeyMap keys;

  /** Every action and its keys, read from the same key map as the Esc menu, one group per step. */
  private void drawFullList(ProcessCene p, int step, float intro) {
    if (keys == null || p.millis() - start_ms < 100) keys = KeyMap.load();   // pick up rebinds each time you arrive
    KeyMap.Action[] actions = KeyMap.Action.values();
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    float gap = 26, x0 = 80, top = 240;
    float cw = (CANVAS_W - 2 * x0 - 2 * gap) / 3f;

    for (int g = 0; g < GROUP_TITLES.length; g++) {
      int from = GROUP_STARTS[g], to = g + 1 < GROUP_STARTS.length ? GROUP_STARTS[g + 1] : actions.length;
      float seen = ease(Math.min(1, reveal[g] * 1.4f));
      boolean now = step == g;
      float x = x0 + g * (cw + gap), y = top + (1 - seen) * 24;
      float ch = 70 + (to - from) * 62 + 12;
      float a = 70 + 185 * seen;

      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), a);
      p.rect(x, y, cw, ch, 14);
      p.noFill();
      p.stroke(now ? accent : p.theme.color_by_name("line"), a);
      p.strokeWeight(now ? 2.5f : 1.5f);
      p.rect(x, y, cw, ch, 14);
      p.noStroke();

      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.monoFont(p, 15);
      p.fill(accent, a);
      p.text(GROUP_TITLES[g].toUpperCase(), x + 24, y + 38);

      for (int i = from; i < to; i++) {
        float ry = y + 62 + (i - from) * 62;
        p.theme.bodyFont(p, 20);
        p.fill(p.theme.foreground, a);
        p.textAlign(PApplet.LEFT, PApplet.TOP);
        p.text(actions[i].label, x + 24, ry);
        float kx = x + 24;
        for (int slot = 0; slot < KeyMap.SLOTS; slot++) {
          String token = keys.get(actions[i], slot);
          if (token == null || token.isEmpty()) continue;
          kx += smallKey(p, KeyMap.display(token), kx, ry + 27, a) + 8;
        }
      }
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.theme.bodyFont(p, 20);
    p.fill(muted, 255 * reveal[2] * intro);
    p.text("Every one can be rebound in the Esc menu, and is saved per presenter.", x0, top + 70 + 6 * 62 + 12 + 40);
  }

  /** A compact keycap for the list; returns its width. */
  private float smallKey(ProcessCene p, String s, float x, float y, float alpha) {
    p.theme.monoFont(p, 15);
    float w = Math.max(30, p.textWidth(s) + 20), h = 28;
    p.noStroke();
    p.fill(p.theme.color_by_name("token_fill"), alpha);
    p.stroke(p.theme.color_by_name("axis"), alpha);
    p.strokeWeight(1.2f);
    p.rect(x, y, w, h, 7);
    p.noStroke();
    p.fill(p.theme.foreground, alpha);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text(s, x + w / 2, y + h / 2 - 1);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    return w;
  }

  // ---------------------------------------------------------------- ONE_CANVAS

  private void drawOneCanvas(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");

    // The canvas every slide draws on
    float x0 = 80, y0 = 250, w0 = 420, h0 = w0 * CANVAS_H / CANVAS_W;
    p.fill(p.theme.color_by_name("token_fill"), 255 * intro);
    p.stroke(accent, 255 * intro);
    p.strokeWeight(2);
    p.rect(x0, y0, w0, h0, 6);
    grid(p, x0, y0, w0, h0, 22, 60 * intro);
    p.noStroke();
    p.fill(accent, 255 * intro);
    p.theme.monoFont(p, 22);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("1500 x 820", x0 + w0 / 2, y0 + h0 / 2 - 12);
    p.theme.bodyFont(p, 17);
    p.fill(muted, 255 * intro);
    p.text("every slide draws here", x0 + w0 / 2, y0 + h0 / 2 + 18);

    // An arrow that pulses, then the same canvas in three window shapes
    float pulse = 0.6f + 0.4f * PApplet.sin(p.millis() / 400f);
    float ay = y0 + h0 / 2;
    p.stroke(accent, 255 * pulse * intro);
    p.strokeWeight(3);
    p.line(x0 + w0 + 20, ay, x0 + w0 + 100, ay);
    p.line(x0 + w0 + 100, ay, x0 + w0 + 88, ay - 10);
    p.line(x0 + w0 + 100, ay, x0 + w0 + 88, ay + 10);
    p.noStroke();
    p.theme.monoFont(p, 14);
    p.textAlign(PApplet.CENTER, PApplet.BASELINE);
    p.fill(accent, 255 * intro);
    p.text("scale", x0 + w0 + 60, ay - 22);
    p.text("+ translate", x0 + w0 + 60, ay + 30);

    float[][] shapes = {{300, 170}, {150, 230}, {210, 210}};
    String[] names = {"wide", "tall", "square"};
    float x = 660, base = y0 + h0 + 6;
    for (int i = 0; i < shapes.length; i++) {
      float t = ease(Math.max(0, Math.min(1, (p.millis() - start_ms - 300 - i * 200) / 600f)));
      float w = shapes[i][0], h = shapes[i][1], y = base - h;
      p.fill(0xFF011520, 255 * t);
      p.stroke(p.theme.color_by_name("line"), 255 * t);
      p.strokeWeight(2);
      p.rect(x, y, w, h, 6);
      grid(p, x, y, w, h, 18, 40 * t);
      float fit = Math.min((w - 10) / CANVAS_W, (h - 10) / CANVAS_H);
      float cw = CANVAS_W * fit, ch = CANVAS_H * fit;
      p.fill(p.theme.color_by_name("token_fill"), 255 * t);
      p.stroke(accent, 255 * t);
      p.strokeWeight(1.5f);
      p.rect(x + (w - cw) / 2, y + (h - ch) / 2, cw, ch, 3);
      p.noStroke();
      p.theme.monoFont(p, 14);
      p.fill(muted, 255 * t);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text(names[i], x + w / 2, base + 26);
      x += w + 45;
    }

    // What it cost
    String[][] stats = {{String.valueOf(KeyMap.Action.values().length), "actions you can rebind"}, {String.valueOf(KeyMap.SLOTS), "keys per action"}, {"9", "key-binding tests passing"}, {"3", "window shapes checked"}};
    float tw = 310, tx = 80, ty = 540;
    for (int i = 0; i < stats.length; i++) {
      float s = ease(Math.max(0, Math.min(1, reveal[1] * 1.4f - i * 0.2f)));
      float x1 = tx + i * (tw + 26), y1 = ty + (1 - s) * 20;
      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), 255 * s);
      p.rect(x1, y1, tw, 120, 12);
      p.noFill();
      p.stroke(p.theme.color_by_name("line"), 255 * s);
      p.strokeWeight(1.5f);
      p.rect(x1, y1, tw, 120, 12);
      p.noStroke();
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 64);
      p.fill(accent, 255 * s);
      p.text(stats[i][0], x1 + 28, y1 + 82);
      float num_w = p.textWidth(stats[i][0]);
      p.theme.bodyFont(p, 20);
      p.fill(p.theme.foreground, 255 * s);
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(stats[i][1], x1 + 28 + num_w + 16, y1 + 38, tw - num_w - 60, 60);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    }
    p.theme.bodyFont(p, 24);
    p.fill(p.theme.color_by_name("amber"), 255 * reveal[2]);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("Try it: press Esc, then Shift+F.", 80, ty + 120 + 56 + (1 - reveal[2]) * 12);
  }

  // ---------------------------------------------------------------- CUE_CARD

  private static final String[][] CUE = {
      {"a", "", "Jump to my section"},
      {"Shift", "F", "Go fullscreen"},
      {"Esc", "", "Open the menu"},
      {"Space", "", "Next step"}};

  /** The four keys pressed in the live demo, as a checklist: Space lights the next row and ticks the last. */
  private void drawCueCard(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    float x = 80, y = 260, w = 1000, rh = 96;
    p.theme.monoFont(p, 15);
    p.fill(muted, 255 * intro);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("PRESS IN THIS ORDER", x, y - 16);

    for (int i = 0; i < CUE.length; i++) {
      float t = ease(Math.max(0, Math.min(1, (p.millis() - start_ms - 150 - i * 130) / 500f)));
      float ry = y + i * (rh + 16) + (1 - t) * 20;
      boolean done = step > i, now = step == i;
      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), 255 * t);
      p.rect(x, ry, w, rh, 12);
      if (now || done) {
        p.noFill();
        p.stroke(accent, (now ? 255 : 120) * t);
        p.strokeWeight(now ? 2.5f : 1.5f);
        p.rect(x, ry, w, rh, 12);
        p.noStroke();
      }
      // Step number
      p.theme.monoFont(p, 20);
      p.fill(now || done ? accent : muted, 255 * t);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(String.valueOf(i + 1), x + 30, ry + rh / 2 - 2);

      // Keys
      float kx = x + 90, ky = ry + (rh - 52) / 2;
      float glow = now ? 0.5f + 0.5f * PApplet.sin(p.millis() / 260f) : 0;
      kx += keycap(p, CUE[i][0], kx, ky, now, glow) + 10;
      if (!CUE[i][1].isEmpty()) keycap(p, CUE[i][1], kx, ky, now, glow);

      // What it does
      p.theme.bodyFont(p, 32);
      p.fill(done ? muted : p.theme.foreground, 255 * t);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(CUE[i][2], x + 420, ry + rh / 2 - 2);

      // Done marker
      if (done) {
        p.stroke(accent, 255 * t);
        p.strokeWeight(4);
        float cx = x + w - 60, cy = ry + rh / 2;
        p.line(cx - 12, cy, cx - 3, cy + 10);
        p.line(cx - 3, cy + 10, cx + 14, cy - 10);
        p.noStroke();
      }
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.theme.bodyFont(p, 22);
    p.fill(muted, 255 * intro);
    p.textAlign(PApplet.LEFT, PApplet.TOP);
    p.text("Rebind any of these in the Esc menu.", 1140, y + 20, 280, 120);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  // ---------------------------------------------------------------- helpers

  /** The three captions on the right: the one for this step is bright, with a marker; the others stay dim. */
  private void captions(ProcessCene p, String[][] items, int step, float x, float y, float w, float intro) {
    int accent = p.theme.color_by_name("accent");
    for (int i = 0; i < items.length; i++) {
      boolean on = i == step;
      float seen = ease(Math.min(1, reveal[i] * 1.5f));
      float cy = y + i * 118;
      p.noStroke();
      p.fill(accent, (on ? 255 : 70) * intro);
      p.rect(x, cy - 4, 5, 78, 3);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 32);
      p.fill(on ? p.theme.foreground : p.theme.color_by_name("muted"), (on ? 255 : 150) * intro);
      p.text(items[i][0], x + 24, cy + 30);
      p.theme.bodyFont(p, 19);
      p.fill(p.theme.color_by_name("muted"), (on ? 255 : 110) * intro * (0.4f + 0.6f * seen));
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(items[i][1], x + 24, cy + 42, w - 24, 50);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  /** A keyboard key; returns its width. hot = accent outline, glow = a ring that grows and fades. */
  private float keycap(ProcessCene p, String s, float x, float y, boolean hot, float glow) {
    p.theme.monoFont(p, 22);
    float w = Math.max(54, p.textWidth(s) + 30), h = 52;
    p.noStroke();
    p.fill(0, 0, 0, 90);
    p.rect(x, y + 5, w, h, 10);
    p.fill(p.theme.color_by_name("token_fill"));
    p.stroke(hot ? p.theme.color_by_name("accent") : p.theme.color_by_name("axis"));
    p.strokeWeight(hot ? 2.5f : 1.5f);
    p.rect(x, y, w, h, 10);
    if (glow > 0.01f) {
      p.noFill();
      p.stroke(p.theme.color_by_name("accent"), 170 * glow);
      p.strokeWeight(3);
      float grow = 2 + 4 * (1 - glow);
      p.rect(x - grow, y - grow, w + 2 * grow, h + 2 * grow, 10 + grow);
    }
    p.noStroke();
    p.fill(hot ? p.theme.color_by_name("accent") : p.theme.foreground);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text(s, x + w / 2, y + h / 2 - 2);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    return w;
  }

  /** Blueprint grid lines inside a rectangle, like the title slides. */
  private static void grid(PApplet p, float x, float y, float w, float h, float spacing, float alpha) {
    if (alpha < 1) return;
    p.stroke(0xFF00ED64, alpha);
    p.strokeWeight(1);
    for (float gx = x + spacing; gx < x + w; gx += spacing) p.line(gx, y, gx, y + h);
    for (float gy = y + spacing; gy < y + h; gy += spacing) p.line(x, gy, x + w, gy);
    p.noStroke();
  }

  private static float ease(float t) {
    return 1 - (1 - t) * (1 - t) * (1 - t);
  }
}
