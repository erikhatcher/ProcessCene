package org.processcene.core;

import processing.core.PImage;
import processing.event.MouseEvent;

import java.util.ArrayList;
import java.util.List;

public class TableOfContentsSlide extends BaseSlide {
  private final List<Slide> slides;
  private int current_slide_index = -1; // main ToC, don't highlight any

  PImage bullet_image;

  public TableOfContentsSlide(List<Slide> slides, PImage bullet_image) {
    super("Table of Contents");

    this.slides = new ArrayList<>(slides);
    this.bullet_image = bullet_image;
    setShowOnTOC(false);
  }

  public TableOfContentsSlide(List<Slide> slides, PImage bullet_image, int current_slide_index) {
    this(slides, bullet_image);
    this.current_slide_index = current_slide_index;
    title = ((current_slide_index > -1) ? slides.get(current_slide_index).getTitle() : "Table Of Contents: ");
  }

  @Override
  public void mouseClicked(MouseEvent event) {
    // TODO: create array of rectangles/objects and test whether mouse coordinates are in one and then go there

    // presentation.setSlide(3);
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p);
      super.draw(p, step);
      return;
    }
    int x = 50;
    int y = 50;

    for (int i = 0; i < slides.size(); i++) {
      Slide slide = slides.get(i);

      if (slide.getShowOnTOC()) {
        String title = slide.getTitle();
        if (title != null) {
          p.image(bullet_image, x, y);

          int fill = p.theme.foreground;
          if (current_slide_index != -1) {
            if (i < current_slide_index) {
              fill = p.theme.color_by_name("spring_green");
            } else {
              fill = p.theme.color_by_name("evergreen");
            }
          }
          p.fill(fill);
          p.text(title, x + bullet_image.width, y + bullet_image.height - p.textAscent());

          if (current_slide_index == i) {
            p.fill(p.theme.color_by_name("spring_green"), 100);
            p.rect(x + bullet_image.width - 5,
                y - 5 + bullet_image.height - 2 * p.textAscent(),
                p.textWidth(title) + 10,
                p.textAscent() + p.textDescent() + 5, 10);
          }

          y = y + bullet_image.height + 10;
        }
      }
    }

    super.draw(p, step);
  }

  /**
   * Branded: numbered entries in up to two columns. In a "you are here" ToC (current_slide_index set),
   * earlier entries are muted, the current one is highlighted, later ones are plain.
   */
  private void drawBranded(ProcessCene p) {
    List<String> titles = new ArrayList<>();
    List<Integer> indexes = new ArrayList<>();
    for (int i = 0; i < slides.size(); i++) {
      Slide slide = slides.get(i);
      if (slide.getShowOnTOC() && slide.getTitle() != null) {
        titles.add(slide.getTitle());
        indexes.add(i);
      }
    }

    String heading = (current_slide_index > -1) ? "Up next" : "Contents";
    float top = p.theme.header(p, titles.size() + " sections", heading) + 10;
    float row_h = 54;
    int per_column = Math.max(1, (int) ((p.height - 100 - top) / row_h));
    float col_w = (p.width - 2 * p.theme.margin) / 2f;

    for (int n = 0; n < titles.size(); n++) {
      int col = n / per_column;
      if (col > 1) break; // more than two columns' worth: the rest would run off the slide
      float x = p.theme.margin + col * col_w;
      float y = top + (n % per_column) * row_h;
      int slide_index = indexes.get(n);
      boolean current = (slide_index == current_slide_index);
      boolean past = current_slide_index > -1 && slide_index < current_slide_index;

      if (current) {
        p.noStroke();
        p.fill(p.theme.color_by_name("token_fill"));
        p.rect(x - 14, y - 6, col_w - 30, row_h - 8, 10);
      }
      p.theme.monoFont(p, 18);
      p.fill(current ? p.theme.color_by_name("accent") : p.theme.color_by_name("muted"));
      p.text(String.format("%02d", n + 1), x, y + 28);
      p.theme.bodyFont(p, 26);
      p.fill(past ? p.theme.color_by_name("muted") : (current ? p.theme.color_by_name("accent") : p.theme.foreground));
      p.text(title_fit(p, titles.get(n), col_w - 110), x + 50, y + 29);
    }
  }

  private static String title_fit(ProcessCene p, String s, float max_width) {
    if (p.textWidth(s) <= max_width) return s;
    String out = s;
    while (out.length() > 1 && p.textWidth(out + "\u2026") > max_width) out = out.substring(0, out.length() - 1);
    return out + "\u2026";
  }
}
