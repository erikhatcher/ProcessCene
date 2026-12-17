package org.processcene.core;

import org.processcene.mongodb.search.MongoTheme;
import processing.core.PApplet;
import processing.core.PFont;
import processing.event.KeyEvent;
import processing.event.MouseEvent;

/**
 * Wraps any slide so it draws "as it was back in the day", before Hackathon week: the original MongoTheme
 * (white background, Courier 20, the old footer), whatever theme the deck uses.
 *
 *   add(new RetroSlide(new TopDocsSlide("Top Docs: purple rain", movies, requests)));
 *
 * A theme belongs to the whole deck (slides read p.theme), so the wrapper swaps its own MongoTheme into p.theme
 * around the wrapped slide's init, draw, clicks and keys, then puts the deck's theme back. Slides that branch on
 * p.theme.brand_layout (TopDocsSlide, VectorSearchSlide, DocumentAvatar) then take their original code path.
 * Everything else (steps, variations, title) passes straight through.
 */
public class RetroSlide implements Slide {
  private static MongoTheme retro_theme;
  private static PFont retro_font;

  private final Slide slide;
  private ProcessCene p;

  public RetroSlide(Slide slide) {
    this.slide = slide;
  }

  @Override
  public void init(ProcessCene p) {
    this.p = p;
    if (retro_theme == null) {
      // MongoTheme.init sets the font (Courier 20): keep it for the retro slides, and restore the deck's
      PFont deck_font = p.g.textFont;
      float deck_size = p.g.textSize;
      retro_theme = new MongoTheme();
      retro_theme.init(p);
      retro_font = p.g.textFont;
      if (deck_font != null) p.textFont(deck_font, deck_size);
    }
    retro(() -> slide.init(p));
  }

  @Override
  public void draw(ProcessCene p, int step) {
    retro(() -> {
      p.background(retro_theme.background);
      p.textFont(retro_font, 20);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.fill(retro_theme.foreground);
      p.stroke(0);
      p.strokeWeight(1);

      p.push();
      slide.draw(p, step);
      p.pop();
      drawFooter(p, step);
    });
  }

  @Override
  public void mouseClicked(MouseEvent event) {
    retro(() -> slide.mouseClicked(event));
  }

  @Override
  public void keyTyped(KeyEvent event) {
    retro(() -> slide.keyTyped(event));
  }

  /** Run with the original theme in place of the deck's. */
  private void retro(Runnable r) {
    Theme deck_theme = p.theme;
    p.theme = retro_theme;
    try {
      r.run();
    } finally {
      p.theme = deck_theme;
    }
  }

  @Override
  public boolean drawsOwnFooter() {
    return true;
  }

  /** The original footer: slide counter, centered title, step and variation counters, the MongoDB leaf. */
  private void drawFooter(ProcessCene p, int step) {
    int index = p.slides.indexOf(this);
    if (index <= 0 || !p.show_footer) return;
    p.push();
    p.translate(0, p.footerDrop());
    p.fill(retro_theme.foreground);
    String slide_counter = index + 1 + "/" + p.slides.size();
    p.text(slide_counter, p.width - p.textWidth(slide_counter) - 10, p.height - p.textDescent());
    String title = getTitle() != null ? getTitle() : "";
    p.text(title, (p.width - p.textWidth(title)) / 2, p.height - p.textDescent());
    if (getNumberOfSteps() > 0) {
      String step_text = "Step: " + step + "/" + getNumberOfSteps();
      p.text(step_text, p.width - p.textWidth(step_text) - 10, p.height - 2 * p.textAscent());
    }
    if (getNumberOfVariations() > 0) {
      String variation_text = "Variation: " + getCurrentVariation() + "/" + getNumberOfVariations();
      p.text(variation_text, p.width - p.textWidth(variation_text) - 10, p.height - 3 * p.textAscent());
    }
    if (retro_theme.footer_logo != null) {
      p.image(retro_theme.footer_logo, 10, p.height - retro_theme.footer_logo.height - 2);
    }
    p.pop();
  }

  // ---------- everything else passes through ----------

  @Override public String getTitle() { return slide.getTitle(); }
  @Override public int getCurrentStep() { return slide.getCurrentStep(); }
  @Override public void setStep(int i) { slide.setStep(i); }
  @Override public int getNumberOfSteps() { return slide.getNumberOfSteps(); }
  @Override public int getCurrentVariation() { return slide.getCurrentVariation(); }
  @Override public void setVariation(int i) { slide.setVariation(i); }
  @Override public int getNumberOfVariations() { return slide.getNumberOfVariations(); }
  @Override public boolean getShowOnTOC() { return slide.getShowOnTOC(); }
}
