package org.processcene.mongodb.search;

import org.processcene.core.ProcessCene;
import org.processcene.core.Slide;
import processing.core.PApplet;
import processing.core.PFont;

/**
 * MongoDB brand theme, dark ("Slate") variant, matching the mongodb-html-deck palette:
 * Slate background, Spring Green headlines, Special Gothic Condensed One / Inter / Source Code Pro.
 *
 * Fonts are TTFs under src/main/resources/fonts (SIL Open Font License, from Google Fonts).
 * Also holds small drawing helpers shared by the Atlas* slides (chips, footer, easing, text fitting).
 *
 * TODO: pull the brand-neutral methods here (header, bodyFont/monoFont, drawBackdrop, drawFooter,
 *  clamp/easing, fit, chip, footer, grid) up into the Theme base class, so other themes render
 *  the same way and slides don't need MongoDarkTheme-specific code paths.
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
  public static final int MUTED = 0xFFB8C9D0;    // secondary text; was 0xFF8AA1AB, too dim to read at small sizes
  public static final int AXIS = 0xFF56808F;     // dim text and axes ("axis"); brighter than LINE2, which stays for strokes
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

    // Semantic names (see MongoTheme): legible on Slate
    color_map.put("accent", GREEN);
    color_map.put("axis", AXIS);
    color_map.put("token_fill", PANEL2);
    color_map.put("token_stroke", GREEN_D);
    color_map.put("token_text", WHITE);
    // Light-theme names used by older slides, remapped so they stay readable on a dark background
    color_map.put("mist", PANEL2);
    color_map.put("lavender", PANEL2);
    color_map.put("evergreen", LINE);

    brand_layout = true;
    margin = 80;
  }

  /** Draw a faint, static galaxy behind every slide (bottom right). Off by default; AtlasDemo slides draw their own. */
  public boolean backdrop_galaxy = false;
  private Galaxy backdrop;

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    headline = p.createFont(ProcessCene.getFilePathFromResources("fonts/SpecialGothicCondensedOne-Regular.ttf"), 64, true);
    body = p.createFont(ProcessCene.getFilePathFromResources("fonts/Inter.ttf"), 22, true);
    // SourceCodePro.ttf is a variable font, and Java renders its default instance, ExtraLight (weight 200).
    // SourceCodePro-Medium.ttf is weight 500, cut from it with: fonttools varLib.instancer SourceCodePro.ttf wght=500
    mono = p.createFont(ProcessCene.getFilePathFromResources("fonts/SourceCodePro-Medium.ttf"), 16, true);
    p.textFont(body, 22);
    if (backdrop_galaxy) {
      backdrop = new Galaxy(p, 1100, p.width - 230, p.height - 260, 330, 270, 11);
    }
  }

  // ---------- Theme layout hooks ----------

  @Override
  public float header(ProcessCene p, String kicker, String title) {
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    if (kicker != null && !kicker.isEmpty()) {
      p.textFont(mono, 15);
      p.fill(GREEN);
      p.text(kicker.toUpperCase(), margin, 84);
    }
    if (title != null) {
      p.textFont(headline, 64);
      p.fill(GREEN);
      p.text(fit(p, title.toUpperCase(), p.width - 2 * margin), margin, 150);
    }
    return 200;
  }

  @Override
  public void bodyFont(ProcessCene p, float size) {
    p.textFont(body, size);
  }

  @Override
  public void monoFont(ProcessCene p, float size) {
    p.textFont(mono, size);
  }

  @Override
  public void drawBackdrop(ProcessCene p) {
    if (backdrop != null) {
      backdrop.draw(p);
      backdrop.dim(p, 170);
    }
  }

  @Override
  public boolean drawFooter(ProcessCene p, Slide slide, int slide_index, int slide_count) {
    p.push();
    footer(p);
    float y = p.height - 44 + drop(p);
    String page = String.format("%02d / %02d", slide_index + 1, slide_count);
    p.textFont(mono, 13);
    p.fill(MUTED);
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    p.text(page, p.width - margin, y + 20);
    float right = p.width - margin - p.textWidth(page) - 18;
    if (slide.getNumberOfSteps() > 0) {
      right = chip(p, "STEP " + slide.getCurrentStep() + "/" + slide.getNumberOfSteps(), right, y, MUTED) - 10;
    }
    if (slide.getNumberOfVariations() > 1) {
      chip(p, "VAR " + slide.getCurrentVariation() + "/" + slide.getNumberOfVariations(), right, y, MUTED);
    }
    p.pop();
    return true;
  }

  // ---------- helpers ----------

  private static MongoDarkTheme fallback;

  /**
   * The deck's theme when it's a MongoDarkTheme; otherwise a dark theme of its own, initialized once, for the
   * slides built on its fonts and footer (title and splash slides, Top Docs). Those slides then draw in their
   * dark look in any deck, instead of failing on a cast with the light theme (issue #13).
   * TODO: once the brand-neutral methods move up into Theme (see the class comment), drop this.
   */
  public static MongoDarkTheme of(ProcessCene p) {
    if (p.theme instanceof MongoDarkTheme dark) return dark;
    if (fallback == null) {
      fallback = new MongoDarkTheme();
      fallback.init(p);
    }
    return fallback;
  }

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
  /** How far footers move down, so they sit two lines below the slides when the deck is letterboxed. */
  private static float drop(PApplet p) {
    return (p instanceof ProcessCene) ? ((ProcessCene) p).footerDrop() : 0;
  }

  public void footer(PApplet p) {
    float y = p.height - 44 + drop(p);
    float x = 60;
    if (footer_logo != null) {
      p.image(footer_logo, x, y);
      x += footer_logo.width + 14;
    }
    // The talk's running time, as a chip at the far left (hidden with the footer)
    if (p instanceof ProcessCene deck && deck.timerVisible()) {
      p.textFont(mono, 15);
      float w = p.textWidth(deck.timer.text()) + 28;
      if (!deck.timer.blinkedOff()) chip(p, deck.timer.text(), x + w, y, MUTED);
      x += w + 14;  // the tagline holds its place while the chip blinks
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
    // Runs well past the canvas edges, so when the deck is scaled to a window of another shape the grid
    // still fills the bars around it. Lines stay aligned to the canvas origin.
    float pad = 1600;
    float start = -spacing * (float) Math.ceil(pad / spacing);
    for (float x = start; x < p.width + pad; x += spacing) p.line(x, -pad, x, p.height + pad);
    for (float y = start; y < p.height + pad; y += spacing) p.line(-pad, y, p.width + pad, y);
    p.noStroke();
  }
}
