package org.processcene.core;

import processing.core.PImage;

import java.awt.*;
import java.util.HashMap;
import java.util.Map;

public class Theme {
  // TODO: provide additional colors in named fashion:
  //     * dark mode?
  //     * secondary_color, primary_inverted?, light_background, dark_foreground...
  public int foreground = 0;
  public int background = 255;
  public PImage footer_logo = null;

  public PImage bullet_image = null;

  public PImage[] number_images = new PImage[10];  // icons for numbers 0 - 9
  public PImage[] number_images_inverted = new PImage[10];  // icons for numbers 0 - 9
  public int error_color = Color.decode("#FF0000").getRGB();

  protected Map<String, Integer> color_map = new HashMap<>();
  public PImage doc_img;
  public PImage doc_img_inverted;

  public void init(ProcessCene p) {
    // TODO: use a more generic bullet graphic, but for now the heart is good!
    bullet_image = p.loadImage(ProcessCene.getFilePathFromResources("Assets/normal/General_ACTION_Favorite_Inverted10x.png"));
    bullet_image.resize(50, 0);

    // Copy the MDB theme for now, until we // TODO: generate a number in a graphic for these images
    for (int i = 0; i < 10; i++) {
      number_images[i] = p.loadImage(p.getFilePathFromResources("Assets/normal/" + i + "_10x.png"));
      number_images[i].resize(30, 30);
      number_images_inverted[i] = p.loadImage(p.getFilePathFromResources("Assets/normal/" + i + "_Inverted10x.png"));
      number_images_inverted[i].resize(30, 30);
    }

    doc_img = p.loadImage(ProcessCene.getFilePathFromResources("Assets/normal/General_ACTION_Read_10x.png"));
    doc_img.resize(30, 30);

    doc_img_inverted = p.loadImage(ProcessCene.getFilePathFromResources("Assets/normal/General_ACTION_Read_inverse_10x.png"));
    doc_img_inverted.resize(30, 30);
  }

  public int color_by_name(String name) {
    Integer c = color_map.get(name);
    return (c != null) ? c : foreground;
  }

  // ---------- layout hooks ----------
  // The defaults reproduce the original (light) look, so existing decks render unchanged.
  // A branded theme (MongoDarkTheme) overrides these to give every slide the same header,
  // typography, backdrop and footer.

  /** true when the theme draws slide headers and wants slides to use its branded layout. */
  public boolean brand_layout = false;

  /** Left/right content margin in pixels. */
  public float margin = 10;

  /** Draw a slide header (kicker line + headline). Returns the y where slide content should start. */
  public float header(ProcessCene p, String kicker, String title) {
    return 20;
  }

  public void bodyFont(ProcessCene p, float size) {
    p.textSize(size);
  }

  public void monoFont(ProcessCene p, float size) {
    p.textSize(size);
  }

  /** Drawn every frame right after the background, behind the slide. */
  public void drawBackdrop(ProcessCene p) {
  }

  /** Draw the footer for the current slide. Return false to fall back to ProcessCene's default footer. */
  public boolean drawFooter(ProcessCene p, Slide slide, int slide_index, int slide_count) {
    return false;
  }
}
