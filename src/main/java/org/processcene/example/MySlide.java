package org.processcene.example;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;

import static processing.core.PApplet.*;

public class MySlide extends BaseSlide {
  private final String text;

  public MySlide(String text) {
    super(text);
    this.text = text;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    // once, at startup: indexes, queries, images
  }

  @Override
  public void draw(ProcessCene p, int step) {
    super.draw(p, step);
    p.theme.bodyFont(p, 96);
    p.fill(p.theme.foreground);
    sineWave(p, text);
  }

  private void sineWave(ProcessCene p, String s) {
    // letters ride a sine wave, scrolling and wrapping
    // (ShowMeTheCodeSlide hides the code from here to "end of details")
    float amplitude = 100, wavelength = 1100;
    float margin = 100;                                   // letters wrap off-screen, not at the edge
    float lap = Math.max(p.width, p.textWidth(s)) + 2 * margin;
    float scroll = p.frameCount * 5;                      // pixels per frame
    p.textAlign(CENTER, BASELINE);
    float x = 0;
    for (char c : s.toCharArray()) {
      float w = p.textWidth(c);
      float cx = ((x + w / 2 - scroll) % lap + lap) % lap - margin;
      float angle = cx / wavelength * TWO_PI;
      p.pushMatrix();
      p.translate(cx, p.height / 2f + amplitude * sin(angle));
      p.rotate(atan(amplitude * TWO_PI / wavelength * cos(angle)));  // lean along the curve
      p.text(c, 0, 0);
      p.popMatrix();
      x += w;
    }
    // end of details
  }
}
