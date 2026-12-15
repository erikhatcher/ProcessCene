package org.processcene.core;

import processing.core.PApplet;
import processing.core.PImage;

public class BulletPointsSlide extends BaseSlide {
  private final String[] bullets;
  private PImage bullet_image;
  private PImage main_image;

  public BulletPointsSlide(String title, String[] bullets) {
    super(title);

    this.bullets = bullets;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);

    bullet_image = p.theme.bullet_image;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p);
      super.draw(p, step);
      return;
    }
    p.background(p.theme.background);  // redundant?   make this overridable?
    if (main_image != null) {
      p.image(main_image, 10, 10);
    }

    float x = 400;
    float y = 100;

    for (String bullet_text : bullets) {
      p.image(bullet_image, x, y);
      p.text(bullet_text, x + bullet_image.width + 15, y + (bullet_image.height + p.textAscent()) / 2);

      y += p.textAscent() + p.textDescent() + 25;
    }

    p.textSize(30);
    p.text(getTitle(), (p.width - p.textWidth(getTitle())) / 2, 50);

    super.draw(p, step);
  }

  private static final float BRANDED_ROW_H = 72;
  private static final float FOOTER_CLEARANCE = 100;

  /**
   * Branded: header, then numbered rows (green number disc + body text), one per bullet. Bullets that
   * don't fit above the footer flow into more columns, balanced; text too wide for its column ends in "...".
   */
  private void drawBranded(ProcessCene p) {
    float left = p.theme.margin;
    float top = p.theme.header(p, null, getTitle()) + 40;
    int fits = Math.max(1, (int) ((p.height - FOOTER_CLEARANCE - top) / BRANDED_ROW_H) + 1);
    int columns = Math.max(1, (bullets.length + fits - 1) / fits);
    int per_column = (bullets.length + columns - 1) / columns;
    float column_w = (p.width - 2 * left) / columns;
    for (int i = 0; i < bullets.length; i++) {
      float x = left + (i / per_column) * column_w;
      float y = top + (i % per_column) * BRANDED_ROW_H;
      p.noStroke();
      p.fill(p.theme.color_by_name("accent"));
      p.circle(x + 20, y - 9, 40);
      p.theme.monoFont(p, 18);
      p.fill(p.theme.background);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text("" + (i + 1), x + 20, y - 3);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 30);
      p.fill(p.theme.foreground);
      p.text(fit(p, bullets[i], column_w - 64 - 24), x + 64, y);
    }
  }

  /** The text, cut short with "..." if it's wider than max_w in the current font. */
  private static String fit(ProcessCene p, String text, float max_w) {
    if (p.textWidth(text) <= max_w) return text;
    String ellipsis = "...";
    int end = text.length();
    while (end > 0 && p.textWidth(text.substring(0, end) + ellipsis) > max_w) end--;
    return text.substring(0, end).stripTrailing() + ellipsis;
  }
}
