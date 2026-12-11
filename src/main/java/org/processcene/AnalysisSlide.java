package org.processcene;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;

import java.util.List;
import java.util.Map;

/**
 * @deprecated Use {@link AllyzersSlide}, which shows every analyzer's tokens at once and gives
 * per-token details (offsets, positions, type, ...) on hover.
 */
// TODO: remove AnalysisSlide when Hackathon is merged back to main
@Deprecated
public class AnalysisSlide extends BaseSlide {
  // TODO: Consider making "org.processcene.TextAnalyzer base slide that has these like org.processcene.AllyzersSlide does
  private final String text;
  private final TextAnalyzer text_analyzer;

  public AnalysisSlide(String title, TextAnalyzer text_analyzer, String text) {
    super(title);

    this.text = text;
    this.text_analyzer = text_analyzer;
  }

  // TODO: have this report back total number of steps across ALL analyzers, so that animation can cycle through them all
  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p, step);
      super.draw(p, step);
      return;
    }
    p.textSize(40);
    String analyzer_name = text_analyzer.getAnalyzerNames().get(getCurrentVariationIndex());
    List<Map<String, Object>> tokens = text_analyzer.analyzeString(analyzer_name, text);

    p.text("Analyzer: " + analyzer_name + ((step > 0) ? "    Term: " + step + "/" + getNumberOfSteps() : ""),
        10, 10 + p.textAscent() + p.textDescent());

    float text_x = (p.width - p.textWidth(text)) / 2;
    float text_y = p.height / 2;
    p.text(text, text_x, text_y);

    if (step > 0 && step < tokens.size() + 1) {
      Map<String, Object> token = tokens.get(step - 1);
      int start_offset = (int) token.get("start_offset");
      int end_offset = (int) token.get("end_offset");
      String term = (String) token.get("term");
      String type = (String) token.get("type");
      int position_increment = (int) token.get("position_increment");
      int position_length = (int) token.get("position_length");
      int term_frequency = (int) token.get("term_frequency");

      String before = text.substring(0, start_offset);
      float before_width = p.textWidth(before);
      float token_width = p.textWidth(text.substring(start_offset, end_offset));

      p.fill(p.theme.color_by_name("spring_green"), 150);
      p.rect(text_x + before_width, text_y - p.textAscent() - p.textDescent(),
          token_width, p.textAscent() + p.textDescent() + 5);

      p.fill(p.theme.color_by_name("forest_green"));
      float term_info_x = p.width / 2;
      float term_info_y = text_y + 3 * (p.textAscent());
      p.text(term, term_info_x, term_info_y);
      p.text("Type: " + type, term_info_x, term_info_y + 1 * (p.textAscent() + p.textDescent()));
      p.text("Position increment: " + position_increment, term_info_x, term_info_y + 2 * (p.textAscent() + p.textDescent()));
      p.text("Position length: " + position_length, term_info_x, term_info_y + 3 * (p.textAscent() + p.textDescent()));
      p.text("Term frequency: " + term_frequency, term_info_x, term_info_y + 4 * (p.textAscent() + p.textDescent()));
    }

    super.draw(p, step);
  }

  /** Branded: the input in mono with the current token's offsets highlighted, token attributes in a panel below. */
  private void drawBranded(ProcessCene p, int step) {
    String analyzer_name = text_analyzer.getAnalyzerNames().get(getCurrentVariationIndex());
    List<Map<String, Object>> tokens = text_analyzer.analyzeString(analyzer_name, text);
    float left = p.theme.margin;
    float y = p.theme.header(p, "Analyzer  ·  " + analyzer_name + "  ·  " + tokens.size() + " tokens", title);

    p.theme.monoFont(p, 44);
    float text_x = left;
    float text_y = y + 110;
    float line_h = p.textAscent() + p.textDescent();

    // every token's span, faintly; then the current one in the accent color, drawn last so
    // tokens sharing its offsets (e.g. NGramTokenFilter's grams all keep their word's offsets)
    // can't paint over it
    for (int pass = 0; pass < 2; pass++) {
      for (int i = 0; i < tokens.size(); i++) {
        boolean current = (i == step - 1);
        if (current != (pass == 1)) continue;
        Map<String, Object> token = tokens.get(i);
        int so = (int) token.get("start_offset"), eo = (int) token.get("end_offset");
        if (so < 0 || eo > text.length() || so >= eo) continue;
        float bx = text_x + p.textWidth(text.substring(0, so));
        float bw = p.textWidth(text.substring(so, eo));
        p.noStroke();
        p.fill(current ? p.theme.color_by_name("accent") : p.theme.color_by_name("token_fill"));
        p.rect(bx - 4, text_y - p.textAscent() - 6, bw + 8, line_h + 12, 8);
      }
    }
    for (int c = 0; c < text.length(); c++) {
      // draw char by char so highlighted chars can switch to the background color
      boolean in_current = false;
      if (step > 0 && step <= tokens.size()) {
        Map<String, Object> token = tokens.get(step - 1);
        in_current = c >= (int) token.get("start_offset") && c < (int) token.get("end_offset");
      }
      p.fill(in_current ? p.theme.background : p.theme.foreground);
      p.text(text.charAt(c), text_x + p.textWidth(text.substring(0, c)), text_y);
    }

    if (step > 0 && step <= tokens.size()) {
      Map<String, Object> token = tokens.get(step - 1);
      float py = text_y + 90;
      p.theme.monoFont(p, 14);
      p.fill(p.theme.color_by_name("muted"));
      p.text("TOKEN " + step + " OF " + tokens.size(), left, py);
      p.theme.monoFont(p, 40);
      p.fill(p.theme.color_by_name("accent"));
      p.text((String) token.get("term"), left, py + 56);

      String[][] rows = {
          {"type", String.valueOf(token.get("type"))},
          {"offsets", token.get("start_offset") + " \u2013 " + token.get("end_offset")},
          {"position increment", String.valueOf(token.get("position_increment"))},
          {"position length", String.valueOf(token.get("position_length"))},
          {"term frequency", String.valueOf(token.get("term_frequency"))},
      };
      float ry = py + 110;
      for (String[] row : rows) {
        p.theme.monoFont(p, 18);
        p.fill(p.theme.color_by_name("muted"));
        p.text(row[0], left, ry);
        p.fill(p.theme.foreground);
        p.text(row[1], left + 260, ry);
        ry += 32;
      }
    } else {
      p.theme.bodyFont(p, 22);
      p.fill(p.theme.color_by_name("muted"));
      p.text("Press space to walk through the tokens one by one.", left, text_y + 90);
    }
  }

  @Override
  public int getNumberOfSteps() {
    // TODO: save analyzed tokens in constuctor for each analyzer name
    String analyzer_name = text_analyzer.getAnalyzerNames().get(getCurrentVariationIndex());
    return text_analyzer.analyzeString(analyzer_name, text).size();
  }

  @Override
  public int getNumberOfVariations() {
    return text_analyzer.getAnalyzerNames().size();
  }
}
