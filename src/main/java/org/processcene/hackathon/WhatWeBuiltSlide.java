package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.util.List;
import java.util.Map;

/**
 * What the team built in Hackathon week, as four cards (run it, present it, share it, see search), one dealt in
 * per step. Each item carries the initials of whoever built it, coloured per person, with a legend underneath.
 */
public class WhatWeBuiltSlide extends BaseSlide {
  public record Item(String text, String... who) {}
  public record Card(String kicker, String title, List<Item> items) {}

  private final String kicker;
  private final List<Card> cards;
  private final Map<String, String> people;   // initials -> name, in legend order
  private final Map<String, String> colors;   // initials -> theme color name
  private final int[] dealt_at;               // millis when each card was dealt in, -1 while hidden
  private int last_frame = -10;

  public WhatWeBuiltSlide(String title, String kicker, List<Card> cards, Map<String, String> people,
                          Map<String, String> colors) {
    super(title);
    this.kicker = kicker;
    this.cards = cards;
    this.people = people;
    this.colors = colors;
    this.dealt_at = new int[cards.size()];
  }

  @Override
  public int getNumberOfSteps() {
    return cards.size() - 1;  // step 0 shows the first card, each step deals one more
  }

  @Override
  public void draw(ProcessCene p, int step) {
    boolean entering = p.frameCount - last_frame > 2;
    last_frame = p.frameCount;
    for (int i = 0; i < cards.size(); i++) {
      if (i > step || entering) dealt_at[i] = -1;               // stepping back hides it; re-entry replays
      if (i <= step && dealt_at[i] < 0) dealt_at[i] = p.millis() + (entering ? i * 160 : 0);
    }

    float margin = p.theme.margin;
    float top = p.theme.header(p, kicker, getTitle()) + 30;
    int n = cards.size();
    float gap = 24, w = (p.width - 2 * margin - gap * (n - 1)) / n, h = 470;
    int accent = p.theme.color_by_name("accent"), muted = p.theme.color_by_name("muted");

    for (int i = 0; i < n; i++) {
      if (dealt_at[i] < 0) continue;
      float t = Math.max(0, Math.min(1, (p.millis() - dealt_at[i]) / 550f));
      float e = 1 - (1 - t) * (1 - t) * (1 - t);
      if (e <= 0) continue;
      float x = margin + i * (w + gap), y = top + (1 - e) * 60;
      boolean current = i == step;
      Card card = cards.get(i);

      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), 255 * e);
      p.rect(x, y, w, h, 14);
      p.noFill();
      p.stroke(accent, (current ? 230 : 90) * e);
      p.strokeWeight(current ? 2.5f : 1.5f);
      p.rect(x, y, w, h, 14);
      p.noStroke();

      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.monoFont(p, 14);
      p.fill(accent, 255 * e);
      p.text(card.kicker(), x + 24, y + 38);
      p.theme.bodyFont(p, 30);
      p.fill(p.theme.foreground, 255 * e);
      p.text(card.title(), x + 24, y + 76);

      float row_y = y + 104, row_h = 58;
      for (int r = 0; r < card.items().size(); r++) {
        Item item = card.items().get(r);
        float re = Math.max(0, Math.min(1, (p.millis() - dealt_at[i] - 200 - r * 90) / 400f));
        if (re <= 0) continue;
        float ry = row_y + r * row_h + (1 - re) * 8;
        float chips_w = item.who().length * 30;
        p.theme.bodyFont(p, 18);
        p.fill(p.theme.foreground, 235 * re * e);
        p.textAlign(PApplet.LEFT, PApplet.TOP);
        p.text(item.text(), x + 24, ry, w - 48 - chips_w - 8, row_h);
        for (int c = 0; c < item.who().length; c++) {
          chip(p, item.who()[c], x + w - 24 - chips_w + c * 30 + 13, ry + 13, re * e);
        }
      }
    }

    // Legend: whose colour is whose
    float ly = top + h + 50, lx = margin;
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    for (Map.Entry<String, String> person : people.entrySet()) {
      chip(p, person.getKey(), lx + 13, ly, 1);
      p.theme.bodyFont(p, 18);
      p.fill(muted);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(person.getValue(), lx + 34, ly - 2);
      lx += 34 + p.textWidth(person.getValue()) + 36;
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }

  /** A person's initials in a small disc of their colour, centred on (cx, cy). */
  private void chip(ProcessCene p, String initials, float cx, float cy, float alpha) {
    int color = p.theme.color_by_name(colors.getOrDefault(initials, "accent"));
    p.noStroke();
    p.fill(color, 60 * alpha);
    p.circle(cx, cy, 26);
    p.stroke(color, 255 * alpha);
    p.strokeWeight(1.5f);
    p.noFill();
    p.circle(cx, cy, 26);
    p.noStroke();
    p.theme.monoFont(p, 11);
    p.fill(color, 255 * alpha);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text(initials, cx, cy - 1);
  }
}
