package org.processcene.mongodb.search;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import static org.processcene.mongodb.search.MongoDarkTheme.*;

/**
 * Generic title slide in the Atlas Galaxy look: kicker, two-line headline and subtitle on the left,
 * a slowly turning galaxy on the right. Unlike AtlasTitleSlide it needs no search engine, so any deck
 * using MongoDarkTheme can open with it.
 */
public class GalaxyTitleSlide extends BaseSlide {
  private final String kicker;
  private final String line1;
  private final String line2;
  private final String subtitle;
  private final String detail;
  private final int stars;
  private Galaxy galaxy;

  public GalaxyTitleSlide(String title, String kicker, String line1, String line2, String subtitle, String detail, int stars) {
    super(title);
    this.kicker = kicker;
    this.line1 = line1;
    this.line2 = line2;
    this.subtitle = subtitle;
    this.detail = detail;
    this.stars = stars;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    galaxy = new Galaxy(p, stars, 1090, 400, 340, 300, 7);
  }

  @Override
  public boolean drawsOwnFooter() {
    return true;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    super.draw(p, step);
    MongoDarkTheme t = MongoDarkTheme.of(p);

    p.background(BG); // cover any theme backdrop: the title slide has its own galaxy
    grid(p, 48);
    galaxy.drawRotated(p, p.millis() / 60000f * PApplet.TWO_PI, 140);

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    // Without a second headline line, close its gap and move the whole block down to stay centred
    boolean two_lines = line2 != null && !line2.isBlank();
    float down = two_lines ? 0 : 70;              // the block is 140 shorter: half of that above, half below
    float up = two_lines ? 0 : 140;               // what follows the headline moves up by a headline line

    p.textFont(t.mono, 15);
    p.fill(GREEN);
    p.text(kicker, 80, 200 + down);

    p.textFont(t.headline, 150);
    p.fill(GREEN);
    p.text(line1, 72, 340 + down);
    if (two_lines) p.text(line2, 72, 480);

    p.textFont(t.body, 28);
    p.fill(WHITE);
    p.text(subtitle, 80, 545 + down - up);

    if (detail != null) {
      p.textFont(t.body, 21);
      p.fill(MUTED);
      p.text(detail, 80, 585 + down - up);
    }

    float pulse = 0.7f + 0.3f * PApplet.sin(p.millis() / 380f);
    p.textFont(t.mono, 15);
    p.fill(GREEN, 255 * pulse);

    t.footer(p);
  }
}
