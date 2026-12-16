package org.processcene.core;

import processing.core.PApplet;

/**
 * A "slides go here" stand-in while a deck is being drafted: who owns the spot, a few ideas for it,
 * and where in the code to put the real slides. Renders in any theme.
 */
public class PlaceholderSlide extends BaseSlide {
  private final String owner;
  private final String where;
  private final String[] ideas;

  /**
   * @param owner who fills it in, e.g. "Pavel"
   * @param where where in the code, e.g. "HackathonPresentation.pavel()"
   * @param ideas a few ideas for what could go here (may be empty)
   */
  public PlaceholderSlide(String title, String owner, String where, String... ideas) {
    super(title);
    this.owner = owner;
    this.where = where;
    this.ideas = ideas;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    float margin = p.theme.margin;
    float top = p.theme.header(p, owner + "'s slides go here", getTitle()) + 30;
    float w = p.width - 2 * margin, h = p.height - top - 110;

    // A dashed frame, gently pulsing: obviously a placeholder from the back of the room
    int accent = p.theme.color_by_name("accent");
    float pulse = 0.55f + 0.25f * PApplet.sin(p.millis() / 600f);
    p.noFill();
    p.stroke(accent, 255 * pulse);
    p.strokeWeight(2);
    dashedRect(p, margin, top, w, h, 14, 10);
    p.noStroke();

    float x = margin + 40, y = top + 70;
    p.theme.bodyFont(p, 30);
    p.fill(p.theme.foreground);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("Your slides here, " + owner + ".", x, y);
    y += 48;
    if (ideas.length > 0) {
      p.theme.bodyFont(p, 18);
      p.fill(p.theme.color_by_name("muted"));
      p.text("Ideas:", x, y);
      y += 34;
      p.theme.bodyFont(p, 22);
      for (String idea : ideas) {
        p.fill(accent);
        p.circle(x + 6, y - 7, 8);
        p.fill(p.theme.foreground);
        p.text(idea, x + 24, y);
        y += 36;
      }
    }
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("muted"));
    p.text("add(new ...Slide(...)) in " + where, x, top + h - 30);

    super.draw(p, step);
  }

  private static void dashedRect(PApplet p, float x, float y, float w, float h, float dash, float gap) {
    dashedLine(p, x, y, x + w, y, dash, gap);
    dashedLine(p, x + w, y, x + w, y + h, dash, gap);
    dashedLine(p, x + w, y + h, x, y + h, dash, gap);
    dashedLine(p, x, y + h, x, y, dash, gap);
  }

  private static void dashedLine(PApplet p, float x1, float y1, float x2, float y2, float dash, float gap) {
    float len = PApplet.dist(x1, y1, x2, y2);
    for (float d = 0; d < len; d += dash + gap) {
      float e = Math.min(d + dash, len);
      p.line(PApplet.lerp(x1, x2, d / len), PApplet.lerp(y1, y2, d / len),
          PApplet.lerp(x1, x2, e / len), PApplet.lerp(y1, y2, e / len));
    }
  }
}
