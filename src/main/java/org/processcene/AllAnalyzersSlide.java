package org.processcene;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PImage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AllAnalyzersSlide extends BaseSlide {
  private final String text;
//  private final org.processcene.TextAnalyzer[] text_analyzers = new org.processcene.TextAnalyzer[] {
//      new org.processcene.lucene.LuceneAnalyzer(), new org.processcene.solr.SolrAnalyzer()
//  };
//  private int text_analyzer_index = 0;

  private final TextAnalyzer text_analyzer;
  private PImage step_0_image;

  // Hover (branded layout): the token under the mouse gets a details popup and its offsets are
  // highlighted in the input line. Off in tour mode, where the mouse is wherever it happens to be.
  private static final boolean HOVER_ENABLED = System.getenv("PROCESSCENE_TOUR") == null;
  private Map<String, Object> hovered_token;
  private String hovered_analyzer;
  private int hovered_position;

  public AllAnalyzersSlide(String title, TextAnalyzer text_analyzer, String text) {
    super(title);

    this.text_analyzer = text_analyzer;
    this.text = text;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    step_0_image = p.loadImage(p.getFilePathFromResources("Assets/normal/Technical_ENTERPRISEADVANCED_EnterpriseServer10x.png"));
    step_0_image.resize(0, 300);
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (step == 0) {
      step = text_analyzer.getAnalyzerNames().size();
      //p.image(step_0_image, (p.width - step_0_image.width) / 2, (p.height - step_0_image.height) / 2);
    }

    if (p.theme.brand_layout) {
      drawBranded(p, step);
    } else {
      drawClassic(p, step);
    }

    super.draw(p, step);
  }

  /**
   * Branded layout: header, the input text, then one row per analyzer. Each token is a pill; tokens that share
   * a position (position_increment == 0) stack under the first one, and rows wrap at the right margin.
   */
  private void drawBranded(ProcessCene p, int step) {
    float left = p.theme.margin;
    float right = p.width - p.theme.margin;
    float y = p.theme.header(p, "Text analysis  ·  how each analyzer tokenizes the same input", title);

    p.theme.monoFont(p, 18);
    p.fill(p.theme.color_by_name("muted"));
    p.text("input", left, y);
    p.fill(p.theme.foreground);
    p.text("\"" + text + "\"", left + p.textWidth("input  "), y);
    float input_x = left + p.textWidth("input  \"");  // where the text's first char starts
    float input_y = y;
    y += 44;

    hovered_token = null;

    float pill_h = 30;
    float gap = 8;
    float bottom_limit = p.height - 70; // keep clear of the footer

    List<String> analyzer_names = text_analyzer.getAnalyzerNames();
    for (int i = 0; i < step && i < analyzer_names.size(); i++) {
      String analyzer_name = analyzer_names.get(i);
      List<Map<String, Object>> tokens = text_analyzer.analyzeString(analyzer_name, text);

      p.theme.monoFont(p, 16);
      p.fill(p.theme.color_by_name("accent"));
      p.text(analyzer_name, left, y);
      float lw = p.textWidth(analyzer_name);
      p.fill(p.theme.color_by_name("muted"));
      p.text("  ·  " + tokens.size() + (tokens.size() == 1 ? " token" : " tokens"), left + lw, y);
      y += 14;

      float label_y = y - 14; // baseline of the label, so a "not shown" note can be added after the loop
      float label_end = left + lw + p.textWidth("  ·  " + tokens.size() + (tokens.size() == 1 ? " token" : " tokens"));
      int hidden = 0;

      p.theme.monoFont(p, 16);
      float line_top = y;
      float line_bottom = y + pill_h;
      float col_x = left;
      float col_w = 0;
      float stack_y = line_top;
      boolean first = true;
      int position = -1;

      for (Map<String, Object> token : tokens) {
        String term = visible((String) token.get("term"));
        int position_increment = (int) token.get("position_increment");
        position = (token.get("position") instanceof Integer) ? (Integer) token.get("position") : position + position_increment;
        float tw = p.textWidth(term) + 22;

        if (!first && position_increment == 0) {
          // same position as the previous token: stack below it
          stack_y += pill_h + 4;
          col_w = Math.max(col_w, tw);
        } else {
          float x = first ? left : col_x + col_w + gap;
          if (x + tw > right) {
            x = left;
            line_top = line_bottom + 8;
            line_bottom = line_top + pill_h;
          }
          col_x = x;
          col_w = tw;
          stack_y = line_top;
        }
        first = false;
        if (stack_y + pill_h > bottom_limit) { // out of room: don't draw over the footer
          hidden++;
          continue;
        }
        line_bottom = Math.max(line_bottom, stack_y + pill_h);

        boolean is_hovered = HOVER_ENABLED && hovered_token == null
            && p.mouseX >= col_x && p.mouseX < col_x + tw && p.mouseY >= stack_y && p.mouseY < stack_y + pill_h;
        if (is_hovered) {
          hovered_token = token;
          hovered_analyzer = analyzer_name;
          hovered_position = position;
        }

        p.fill(is_hovered ? p.theme.color_by_name("accent") : p.theme.color_by_name("token_fill"));
        p.stroke(is_hovered ? p.theme.color_by_name("accent") : p.theme.color_by_name("token_stroke"));
        p.strokeWeight(1.5f);
        p.rect(col_x, stack_y, tw, pill_h, 8);
        p.noStroke();
        p.fill(is_hovered ? p.theme.background : p.theme.color_by_name("token_text"));
        p.text(term, col_x + 11, stack_y + 21);
      }

      if (hidden > 0) {
        p.theme.monoFont(p, 16);
        p.fill(p.theme.color_by_name("amber"));
        p.text("  ·  " + hidden + " not shown", label_end, label_y);
      }

      y = line_bottom + 40;
    }

    if (hovered_token != null) {
      highlightInput(p, input_x, input_y);
      drawTokenDetails(p);
    }
  }

  /** Control characters as escapes (\0, \t, \n, \x1F): fonts have no glyph for them, so they'd draw as boxes. */
  static String visible(String term) {
    StringBuilder sb = new StringBuilder();
    for (char c : term.toCharArray()) {
      if (c >= 0x20) sb.append(c);
      else if (c == 0) sb.append("\\0");
      else if (c == '\t') sb.append("\\t");
      else if (c == '\n') sb.append("\\n");
      else sb.append(String.format("\\x%02X", (int) c));
    }
    return sb.toString();
  }

  private static int intOf(Object o, int fallback) {
    return (o instanceof Number) ? ((Number) o).intValue() : fallback;
  }

  /** Redraw the hovered token's offsets span of the input line in the accent color. */
  private void highlightInput(ProcessCene p, float input_x, float input_y) {
    int so = intOf(hovered_token.get("start_offset"), -1);
    int eo = intOf(hovered_token.get("end_offset"), -1);
    if (so < 0 || eo > text.length() || so >= eo) return;

    p.theme.monoFont(p, 18);
    float x = input_x + p.textWidth(text.substring(0, so));
    String span = text.substring(so, eo);
    p.noStroke();
    p.fill(p.theme.color_by_name("accent"));
    p.rect(x - 3, input_y - p.textAscent() - 3, p.textWidth(span) + 6, p.textAscent() + p.textDescent() + 6, 5);
    p.fill(p.theme.background);
    p.text(span, x, input_y);
  }

  /** A details box next to the mouse for the hovered token. */
  private void drawTokenDetails(ProcessCene p) {
    Map<String, Object> t = hovered_token;
    int so = intOf(t.get("start_offset"), -1);
    int eo = intOf(t.get("end_offset"), -1);
    String term = String.valueOf(t.get("term"));

    List<String[]> rows = new ArrayList<>();
    String span = (so >= 0 && eo <= text.length() && so < eo) ? "  \"" + text.substring(so, eo) + "\"" : "";
    rows.add(new String[]{"offsets", so + " \u2013 " + eo + span});
    rows.add(new String[]{"position", String.valueOf(hovered_position)});
    rows.add(new String[]{"position increment", String.valueOf(t.get("position_increment"))});
    if (t.get("position_length") != null) rows.add(new String[]{"position length", String.valueOf(t.get("position_length"))});
    if (t.get("type") != null) rows.add(new String[]{"type", String.valueOf(t.get("type"))});
    if (t.get("term_frequency") != null) rows.add(new String[]{"term frequency", String.valueOf(t.get("term_frequency"))});
    rows.add(new String[]{"UTF-8 bytes", String.valueOf(term.getBytes(java.nio.charset.StandardCharsets.UTF_8).length)});

    float pad = 16, row_h = 26, label_w = 210;
    p.theme.monoFont(p, 16);
    float value_w = 0;
    for (String[] r : rows) value_w = Math.max(value_w, p.textWidth(r[1]));
    p.theme.monoFont(p, 26);
    String shown = visible(term);
    float w = Math.max(label_w + value_w, p.textWidth(shown)) + 2 * pad;
    w = Math.max(w, 320);
    float h = pad + 34 + 26 + rows.size() * row_h + pad;

    // Beside the mouse, flipped to stay on screen
    float bx = p.mouseX + 18, by = p.mouseY + 18;
    if (bx + w > p.width - 8) bx = p.mouseX - 18 - w;
    if (by + h > p.height - 8) by = p.mouseY - 18 - h;
    bx = Math.max(8, bx);
    by = Math.max(8, by);

    p.push();
    p.stroke(p.theme.color_by_name("accent"));
    p.strokeWeight(1.5f);
    p.fill(p.theme.background, 240);
    p.rect(bx, by, w, h, 10);
    p.noStroke();

    float y = by + pad + 26;
    p.theme.monoFont(p, 26);
    p.fill(p.theme.color_by_name("accent"));
    p.text(shown, bx + pad, y);
    y += 26;
    p.theme.monoFont(p, 13);
    p.fill(p.theme.color_by_name("muted"));
    p.text(hovered_analyzer.toUpperCase(), bx + pad, y);
    y += row_h + 4;

    p.theme.monoFont(p, 16);
    for (String[] r : rows) {
      p.fill(p.theme.color_by_name("muted"));
      p.text(r[0], bx + pad, y);
      p.fill(p.theme.foreground);
      p.text(r[1], bx + pad + label_w, y);
      y += row_h;
    }
    p.pop();
  }

  private void drawClassic(ProcessCene p, int step) {
    int x;
    int y = 20;

    List<String> analyzer_names = text_analyzer.getAnalyzerNames();
    for (int i = 0; i < step; i++) {
      String analyzer_name = analyzer_names.get(i);
//      System.out.println("\n\nanalyzer_name = " + analyzer_name);

      float last_token_width = 50;
      float x_offset = 0;
      float y_offset = 0;
      float max_y_offset = 0;

      x = 10;

      List<Map<String, Object>> tokens = text_analyzer.analyzeString(analyzer_name, text);

//      p.fill(0, 0, 0);
      p.textSize(20);
      String label = analyzer_name + " (" + tokens.size() + "): ";
      p.text(label, x, y);

      int last_term_position = 0;

      Set<String> unique_terms = new HashSet<String>();
      for (Map<String, Object> token : tokens) {
        String term = visible((String) token.get("term"));// + "(" + token.get("type") + ")";
        unique_terms.add(term);
        int current_term_position = last_term_position + (int) token.get("position_increment");

        if (current_term_position == last_term_position) {
          // we have an overlap
          x_offset += 20; //10;
          y_offset += 25;
          max_y_offset += 10;
        } else {
          x = (int) (x + last_token_width);  //  + x_offset
          x_offset = 0;
          y_offset = 0;
          max_y_offset = 0;
        }

        float tw = p.textWidth(term);
        float th = p.textAscent() + p.textDescent();
        float tx = x + x_offset;
        float ty = y + 25 + y_offset;

        p.fill(p.theme.color_by_name("mist"));
        p.rect(tx - 5, ty - th, tw + 10, th + 5, 7);

        p.fill(p.theme.foreground);
        p.text(term, tx, ty);

        last_token_width = p.textWidth(term) + 20;
      }

      y = (int) (y + max_y_offset + 50);
    }
  }

  @Override
  public int getNumberOfSteps() {
    return 0; // text_analyzer.getAnalyzerNames().size();
  }
}
