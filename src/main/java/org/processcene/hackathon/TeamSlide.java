package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.util.List;

/** The team: one card per person, with what they're bringing to the talk. Cards deal in one at a time. */
public class TeamSlide extends BaseSlide {
  public record Member(String name, String role, String blurb) {}

  private final String kicker;
  private final List<Member> members;
  private int start_ms = -1, last_frame = -10;

  public TeamSlide(String title, String kicker, List<Member> members) {
    super(title);
    this.kicker = kicker;
    this.members = members;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.frameCount - last_frame > 2) start_ms = p.millis();
    last_frame = p.frameCount;
    float margin = p.theme.margin;
    float top = p.theme.header(p, kicker, getTitle()) + 40;
    int n = members.size();
    float gap = 28, w = (p.width - 2 * margin - gap * (n - 1)) / n, h = 400;
    int accent = p.theme.color_by_name("accent");
    for (int i = 0; i < n; i++) {
      Member m = members.get(i);
      float t = Math.max(0, Math.min(1, (p.millis() - start_ms - i * 180) / 600f));
      float e = 1 - (1 - t) * (1 - t) * (1 - t);
      float x = margin + i * (w + gap), y = top + (1 - e) * 50;

      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), 255 * e);
      p.rect(x, y, w, h, 14);
      p.stroke(accent, 200 * e);
      p.strokeWeight(1.5f);
      p.noFill();
      p.rect(x, y, w, h, 14);
      p.noStroke();

      // Initials in a disc
      float cx = x + w / 2, cy = y + 90;
      p.fill(p.theme.color_by_name("green_d"), 255 * e);
      p.circle(cx, cy, 110);
      p.theme.bodyFont(p, 40);
      p.fill(p.theme.foreground, 255 * e);
      p.textAlign(PApplet.CENTER, PApplet.CENTER);
      p.text(initials(m.name()), cx, cy - 3);

      p.theme.bodyFont(p, 26);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text(m.name(), cx, y + 190);
      p.theme.monoFont(p, 14);
      p.fill(accent, 255 * e);
      p.text(m.role().toUpperCase(), cx, y + 220);

      p.theme.bodyFont(p, 18);
      p.fill(p.theme.color_by_name("muted"), 255 * e);
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(m.blurb(), x + 24, y + 250, w - 48, h - 270);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }

  private static String initials(String name) {
    StringBuilder sb = new StringBuilder();
    for (String part : name.split("\\s+")) if (!part.isEmpty()) sb.append(part.charAt(0));
    return sb.toString().toUpperCase();
  }
}
