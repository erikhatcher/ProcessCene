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

  /** Branded: header, then numbered rows (green number disc + body text), one per bullet. */
  private void drawBranded(ProcessCene p) {
    float left = p.theme.margin;
    float y = p.theme.header(p, null, getTitle()) + 40;
    for (int i = 0; i < bullets.length; i++) {
      p.noStroke();
      p.fill(p.theme.color_by_name("accent"));
      p.circle(left + 20, y - 9, 40);
      p.theme.monoFont(p, 18);
      p.fill(p.theme.background);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text("" + (i + 1), left + 20, y - 3);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 30);
      p.fill(p.theme.foreground);
      p.text(bullets[i], left + 64, y);
      y += 72;
    }
  }
}
