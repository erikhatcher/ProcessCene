package org.processcene.mongodb.search;

import org.processcene.core.ProcessCene;
import processing.core.PApplet;
import processing.core.PFont;

/**
 * MongoDB brand theme, dark ("Slate") variant, matching the mongodb-html-deck palette:
 * Slate background, Spring Green headlines, Special Gothic Condensed One / Inter / Source Code Pro.
 *
 * Fonts are TTFs under src/main/resources/fonts (SIL Open Font License, from Google Fonts).
 * Also holds small drawing helpers shared by the Atlas* slides (chips, footer, easing, text fitting).
 */
public class MongoDarkTheme extends MongoTheme {
  // Brand tokens (ARGB)
  public static final int BG = 0xFF001E2B;       // Slate
  public static final int PANEL = 0xFF022634;
  public static final int PANEL2 = 0xFF06303F;
  public static final int LINE = 0xFF1C4252;
  public static final int LINE2 = 0xFF2B5566;
  public static final int GREEN = 0xFF00ED64;    // Spring Green
  public static final int GREEN_D = 0xFF00A35C;
  public static final int LIME = 0xFFC6F432;
  public static final int WHITE = 0xFFFFFFFF;
  public static final int MUTED = 0xFF8AA1AB;
  public static final int RED = 0xFFFF6960;
  public static final int AMBER = 0xFFFFC010;
  public static final int BLUE = 0xFF9DD7FF;
  public static final int PURPLE = 0xFFE3A8FF;

  public static final String TAGLINE = "BUILD ANYTHING. CHANGE EVERYTHING.";

  public PFont headline;
  public PFont body;
  public PFont mono;

  public MongoDarkTheme() {
    super();
    foreground = WHITE;
    background = BG;
    error_color = RED;

    color_map.put("bg", BG);
    color_map.put("panel", PANEL);
    color_map.put("line", LINE);
    color_map.put("green", GREEN);
    color_map.put("green_d", GREEN_D);
    color_map.put("lime", LIME);
    color_map.put("muted", MUTED);
    color_map.put("red", RED);
    color_map.put("amber", AMBER);
    color_map.put("blue", BLUE);
    color_map.put("purple", PURPLE);
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    headline = p.createFont(ProcessCene.getFilePathFromResources("fonts/SpecialGothicCondensedOne-Regular.ttf"), 64, true);
    body = p.createFont(ProcessCene.getFilePathFromResources("fonts/Inter.ttf"), 22, true);
    mono = p.createFont(ProcessCene.getFilePathFromResources("fonts/SourceCodePro.ttf"), 16, true);
    p.textFont(body, 22);
  }

  // ---------- helpers ----------

  public static float clamp(float v) {
    return Math.max(0f, Math.min(1f, v));
  }

  public static float easeOutCubic(float t) {
    t = clamp(t);
    return 1f - (float) Math.pow(1f - t, 3);
  }

  public static float easeInOutCubic(float t) {
    t = clamp(t);
    return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
  }

  /** Truncate s with an ellipsis so it fits max_width in the current font. */
  public static String fit(PApplet p, String s, float max_width) {
    if (s == null) return "";
    if (p.textWidth(s) <= max_width) return s;
    String out = s;
    while (out.length() > 1 && p.textWidth(out + "…") > max_width) {
      out = out.substring(0, out.length() - 1);
    }
    return out + "…";
  }

  /** Outlined pill with mono text, right edge at right_x. Returns the left x, so chips can be chained leftward. */
  public float chip(PApplet p, String text, float right_x, float y, int color) {
    p.textFont(mono, 15);
    float w = p.textWidth(text) + 28;
    float x = right_x - w;
    p.noFill();
    p.stroke(color);
    p.strokeWeight(1.5f);
    p.rect(x, y, w, 30, 15);
    p.noStroke();
    p.fill(color);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(text, x + 14, y + 20);
    return x;
  }

  /** Brand footer: logo + tagline on the left. */
  public void footer(PApplet p) {
    float y = p.height - 44;
    float x = 60;
    if (footer_logo != null) {
      p.image(footer_logo, x, y);
      x += footer_logo.width + 14;
    }
    p.textFont(mono, 12);
    p.fill(MUTED);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(TAGLINE, x, y + 20);
  }

  /** Faint blueprint grid, for title slides. */
  public static void grid(PApplet p, float spacing) {
    p.stroke(LINE, 90);
    p.strokeWeight(1);
    for (float x = 0; x < p.width; x += spacing) p.line(x, 0, x, p.height);
    for (float y = 0; y < p.height; y += spacing) p.line(0, y, p.width, y);
    p.noStroke();
  }
}
