package org.processcene;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PImage;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AllyzersSlide extends BaseSlide {
  private final String text;
//  private final org.processcene.TextAnalyzer[] text_analyzers = new org.processcene.TextAnalyzer[] {
//      new org.processcene.lucene.LuceneAnalyzer(), new org.processcene.solr.SolrAnalyzer()
//  };
//  private int text_analyzer_index = 0;

  private final TextAnalyzer text_analyzer;
  private PImage step_0_image;

  public AllyzersSlide(String title, TextAnalyzer text_analyzer, String text) {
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
    y += 44;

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

      for (Map<String, Object> token : tokens) {
        String term = (String) token.get("term");
        int position_increment = (int) token.get("position_increment");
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

        p.fill(p.theme.color_by_name("token_fill"));
        p.stroke(p.theme.color_by_name("token_stroke"));
        p.strokeWeight(1.5f);
        p.rect(col_x, stack_y, tw, pill_h, 8);
        p.noStroke();
        p.fill(p.theme.color_by_name("token_text"));
        p.text(term, col_x + 11, stack_y + 21);
      }

      if (hidden > 0) {
        p.theme.monoFont(p, 16);
        p.fill(p.theme.color_by_name("amber"));
        p.text("  ·  " + hidden + " not shown", label_end, label_y);
      }

      y = line_bottom + 40;
    }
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
        String term = (String) token.get("term");// + "(" + token.get("type") + ")";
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
