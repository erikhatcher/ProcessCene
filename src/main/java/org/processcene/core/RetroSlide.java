package org.processcene.core;

import org.processcene.mongodb.search.MongoTheme;
import processing.core.PApplet;
import processing.core.PFont;
import processing.core.PGraphics;
import processing.event.KeyEvent;
import processing.event.MouseEvent;

import java.awt.Graphics2D;
import java.awt.RenderingHints;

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
 *
 * It also draws the slide the way it was drawn back then: at pixel density 1, on an unscaled 1500x820 canvas.
 * The slide draws into an offscreen buffer (p.g points at it meanwhile; every p.image/p.text goes through p.g),
 * then the buffer goes to the window as one image. Today's window is density 2 on Retina and scaled to fit, and
 * Java2D resamples every image() under either; Top Docs draws all 21,349 movies each frame, which took
 * 1-3 s per frame that way instead of ~20 ms, so the falling documents crawled. Text is softer than on the
 * deck's other slides, as it was at density 1.
 */
public class RetroSlide implements Slide {
  private static MongoTheme retro_theme;
  private static PFont retro_font;

  private final Slide slide;
  private ProcessCene p;
  private PGraphics buffer;   // density 1, 1500x820: where the wrapped slide draws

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
    if (buffer == null) {
      buffer = p.createGraphics(p.width, p.height);
      buffer.pixelDensity = 1;   // createGraphics inherits the window's density; the OG slides drew at 1
      buffer.setSize(p.width, p.height);
    }
    retro(() -> {
      PGraphics window = p.g;
      buffer.beginDraw();
      p.g = buffer;
      try {
        p.background(retro_theme.background);
        p.textFont(retro_font, 20);
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        p.fill(retro_theme.foreground);
        p.stroke(0);
        p.strokeWeight(1);
        slide.draw(p, step);
      } finally {
        p.g = window;
        buffer.endDraw();
      }

      // One image to the window, under the deck's canvas scale; bilinear keeps this ~20 ms (bicubic doubles it)
      p.background(retro_theme.background);
      Graphics2D g2 = (Graphics2D) p.g.getNative();
      Object hint = g2.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
      g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g2.drawImage(buffer.image, 0, 0, p.width, p.height, null);
      if (hint != null) g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);

      // The footer goes on the window, so it can drop into the letterbox bars like every other footer
      p.textFont(retro_font, 20);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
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
    float timer_x = 10;
    if (retro_theme.footer_logo != null) {
      p.image(retro_theme.footer_logo, 10, p.height - retro_theme.footer_logo.height - 2);
      timer_x += retro_theme.footer_logo.width + 10;
    }
    if (p.timerVisible()) {
      p.timer.drawPlain(p, timer_x, p.height - p.textDescent(), retro_theme.foreground);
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
