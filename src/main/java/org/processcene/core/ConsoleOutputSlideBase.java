package org.processcene.core;

import processing.core.PApplet;

/**
 * A handy base class to dump text output quickly: each step shows a description (e.g. the
 * command that ran) and its output.
 * <p>
 * Under a branded theme ({@code theme.brand_layout}) it draws the theme's header, the
 * description in the accent color, and the output in the mono font, shrinking the output
 * text so it fits between the header and the footer.
 */
abstract public class ConsoleOutputSlideBase extends BaseSlide {
  /** Branded layout: output text size range, and the space kept clear for the theme's footer. */
  private static final float MAX_OUTPUT_SIZE = 17;
  private static final float MIN_OUTPUT_SIZE = 11;
  private static final float FOOTER_CLEARANCE = 70;

  public ConsoleOutputSlideBase(String title) {
    super(title);
  }

  @Override
  public void draw(ProcessCene p, int step) {
    String description = getDescription(step);
    String output = getOutput(step);

    if (p.theme.brand_layout) {
      drawBranded(p, description, output);
      super.draw(p, step);
      return;
    }

    float x = 0;
    float y = p.textAscent() + p.textDescent();
    p.text(description, x, y);
    y += p.textAscent() + p.textDescent();

    p.text(output, x, y);
    y += p.textAscent() + p.textDescent();

    super.draw(p, step);
  }

  private void drawBranded(ProcessCene p, String description, String output) {
    float left = p.theme.margin;
    float width = p.width - 2 * left;
    float y = p.theme.header(p, null, getTitle()) + 10;
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    // The description (the command), in the accent color
    p.theme.monoFont(p, 20);
    p.fill(p.theme.color_by_name("accent"));
    p.text(fit(p, description.strip(), width), left, y);
    y += 44;

    // The output, sized so as many lines as possible fit above the footer
    String[] lines = output.strip().split("\n", -1);
    float bottom = p.height - FOOTER_CLEARANCE;
    float size = MAX_OUTPUT_SIZE;
    while (size > MIN_OUTPUT_SIZE && lines.length * lineHeight(size) > bottom - y) {
      size -= 0.5f;
    }
    float line_height = lineHeight(size);
    int fits = (int) ((bottom - y) / line_height);
    int shown = (lines.length <= fits) ? lines.length : Math.max(fits - 1, 0);

    p.theme.monoFont(p, size);
    p.fill(p.theme.foreground);
    for (int i = 0; i < shown; i++) {
      p.text(fit(p, lines[i], width), left, y);
      y += line_height;
    }
    if (shown < lines.length) {
      p.fill(p.theme.color_by_name("muted"));
      p.text("... " + (lines.length - shown) + " more lines", left, y);
    }
  }

  private static float lineHeight(float size) {
    return size * 1.3f;
  }

  /** Cut text to fit the width, ending it with an ellipsis when cut. */
  private static String fit(ProcessCene p, String text, float width) {
    if (p.textWidth(text) <= width) return text;
    String ellipsis = "…";
    int end = text.length();
    while (end > 0 && p.textWidth(text.substring(0, end) + ellipsis) > width) end--;
    return text.substring(0, end) + ellipsis;
  }

  protected abstract String getDescription(int step);

  protected abstract String getOutput(int step);
}
