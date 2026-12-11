package org.processcene.core;

import processing.core.PApplet;
import processing.core.PImage;

public class SplashSlide extends BaseSlide {
  private final int background_color;
  private final PImage images[];

  private String caption;

  public SplashSlide(String title, int background_color, PImage image) {
    super(title);
    this.background_color = background_color;
    this.images = (image == null) ? null : new PImage[]{image};
  }

  public SplashSlide(String title, int background_color, PImage image, String caption) {
    this(title, background_color, image);
    this.caption = caption;
  }

  public SplashSlide(String title, int background_color, PImage[] images, String caption) {
    super(title);
    this.background_color = background_color;
    this.caption = caption;
    this.images = images;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p, step);
      super.draw(p, step);
      return;
    }
    p.background(background_color);

    float caption_y = p.textAscent() + p.textDescent() + p.height / 2;
    if (images != null) {
      PImage image = images[getCurrentStep()];
      p.image(image, (p.width - image.width) / 2, (p.height - image.height) / 2 - 50);
      caption_y += image.height / 2;
    }

    if (caption != null) {
      p.text(caption, (p.width - p.textWidth(caption)) / 2, caption_y);
    }

    super.draw(p, step);
  }

  /** Branded: theme background, image centered on a soft disc, slide title as a centered headline. */
  private void drawBranded(ProcessCene p, int step) {
    float cy = 330;
    if (images != null) {
      PImage image = images[getCurrentStep()];
      float scale = Math.min(1f, 300f / Math.max(image.width, image.height));
      float w = image.width * scale, h = image.height * scale;
      p.noStroke();
      p.fill(p.theme.color_by_name("token_fill"));
      p.circle(p.width / 2f, cy, Math.max(w, h) + 90);
      p.image(image, (p.width - w) / 2, cy - h / 2, w, h);
    }
    float y = (images != null) ? 620 : p.height / 2f;
    if (title != null) {
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      if (p.theme instanceof org.processcene.mongodb.search.MongoDarkTheme) {
        p.textFont(((org.processcene.mongodb.search.MongoDarkTheme) p.theme).headline, 96);
      } else {
        p.textSize(64);
      }
      p.fill(p.theme.color_by_name("accent"));
      p.text(title.toUpperCase(), p.width / 2f, y);
    }
    if (caption != null) {
      p.theme.bodyFont(p, 26);
      p.fill(p.theme.foreground);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text(caption, p.width / 2f, y + 56);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  @Override
  public int getNumberOfSteps() {
    return (images == null) ? 0 : images.length - 1;
  }
}
