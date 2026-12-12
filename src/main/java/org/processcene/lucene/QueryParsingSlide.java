package org.processcene.lucene;

import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.queryparser.complexPhrase.ComplexPhraseQueryParser;
import org.apache.lucene.queryparser.simple.SimpleQueryParser;
import org.apache.lucene.queryparser.surround.query.BasicQueryFactory;
import org.apache.lucene.queryparser.surround.query.SrndQuery;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.Query;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class QueryParsingSlide extends BaseSlide {
  private final List<String> parsers = new ArrayList<>();
  private final Map<String, List<String>> queries_by_parser = new HashMap<>();

  public QueryParsingSlide(String title) {
    super(title);

    List<String> classic_queries = new ArrayList<>();
    classic_queries.add("foo");
    classic_queries.add("foo*");
    classic_queries.add("foo~");
    classic_queries.add("size:[5 TO 10]");
    classic_queries.add("\"phrase query\"");
    classic_queries.add("\"phrase query\"~3");
    classic_queries.add("\"phrase query\"~-1");
    classic_queries.add("\"(jo* -john)  smith\"");
    classic_queries.add("loose terms");
    classic_queries.add("genre:drama AND cast:keanu");
    classic_queries.add("(bad syntax");
    classic_queries.add("actor:keanu reeves");
    parsers.add("Classic");
    queries_by_parser.put("Classic", classic_queries);

    List<String> simple_queries = new ArrayList<>();
    simple_queries.add("\"phrase query\"~-1");
    simple_queries.add("foo bar baz");
    simple_queries.add("(open paren no close");
    simple_queries.add("some ran*&dom !~-* stuff");
    parsers.add("Simple");
    queries_by_parser.put("Simple", simple_queries);

    List<String> complex_phrase_queries = new ArrayList<>();
    complex_phrase_queries.add("\"(jo* -john)  smith\"");
    parsers.add("ComplexPhrase");
    queries_by_parser.put("ComplexPhrase", complex_phrase_queries);

    List<String> surround_queries = new ArrayList<>();
    surround_queries.add("3W(a, b)");
    parsers.add("Surround");
    queries_by_parser.put("Surround", surround_queries);
  }

  /** The same parsers (one variation each), all parsing just this one query string. */
  public QueryParsingSlide(String title, String query_string) {
    super(title);

    for (String parser_name : List.of("Classic", "Simple", "ComplexPhrase", "Surround")) {
      parsers.add(parser_name);
      queries_by_parser.put(parser_name, List.of(query_string));
    }
  }

  /** Print every sample query's parse to the console once at startup (draw() runs at 20fps). */
  @Override
  public void init(ProcessCene p) {
    super.init(p);
    for (String parser_name : parsers) {
      for (String query_string : queries_by_parser.get(parser_name)) {
        String parsed;
        try {
          parsed = parse(parser_name, query_string).toString();
        } catch (Exception e) {
          parsed = "ERROR: " + e.getLocalizedMessage();
        }
        System.out.println("\n\n" + parser_name + "  " + query_string + ":");
        System.out.println(parsed);
      }
    }
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p, step);
      super.draw(p, step);
      return;
    }
    String description = getDescription(step);
    String output = getOutput(step);

    float x = 50;
    float y = p.textAscent() + p.textDescent();
    p.text(description, x, y);
    y += p.textAscent() + p.textDescent() + 100;

    p.text(output, x, y);
    y += p.textAscent() + p.textDescent();

    super.draw(p, step);
  }

  /**
   * Branded: parser name in the header; step 0 lists the parser's sample queries, later steps show the query
   * string, the resulting Lucene Query class, and its toString() in a wrapped code panel (errors in red).
   */
  private void drawBranded(ProcessCene p, int step) {
    String parser_name = parsers.get(getCurrentVariationIndex());
    float left = p.theme.margin;
    float right = p.width - left;
    float y = p.theme.header(p, "Lucene query parser  \u00b7  " + parser_name, title);
    int muted = p.theme.color_by_name("muted");

    if (step == 0) {
      p.theme.monoFont(p, 14);
      p.fill(muted);
      p.text("SAMPLE QUERIES  \u00b7  PRESS SPACE TO PARSE EACH", left, y);
      y += 40;
      List<String> queries = queries_by_parser.get(parser_name);
      for (int i = 0; i < queries.size(); i++) {
        p.theme.monoFont(p, 22);
        p.fill(muted);
        p.text(String.format("%02d", i + 1), left, y);
        p.fill(p.theme.foreground);
        p.text(queries.get(i), left + 50, y);
        y += 38;
        if (y > p.height - 90) break;
      }
      return;
    }

    p.theme.monoFont(p, 14);
    p.fill(muted);
    p.text("QUERY " + step + " OF " + getNumberOfSteps(), left, y);
    p.theme.monoFont(p, 40);
    p.fill(p.theme.foreground);
    p.text(getQueryString(parser_name, step), left, y + 54);

    String output = getOutput(step);
    boolean error = output.startsWith("ERROR:");
    String query_class = "";
    String parsed = output;
    if (!error && output.startsWith("Query class: ")) {
      int split = output.indexOf("\n\n");
      query_class = output.substring("Query class: ".length(), split);
      parsed = output.substring(split + 2);
    }
    parsed = parsed.replace("\n", "");

    float py = y + 110;
    p.theme.monoFont(p, 14);
    p.fill(muted);
    p.text(error ? "PARSE ERROR" : "PARSED  \u00b7  " + query_class.substring(query_class.lastIndexOf('.') + 1), left, py);

    p.theme.monoFont(p, 22);
    List<String> lines = wrap(p, error ? parsed.substring("ERROR:".length()).trim() : parsed, right - left - 48);
    int max_lines = (int) ((p.height - 110 - (py + 20)) / 32);
    float panel_h = Math.min(lines.size(), max_lines) * 32 + 34;
    p.stroke(error ? p.theme.color_by_name("red") : p.theme.color_by_name("token_stroke"));
    p.strokeWeight(1.5f);
    p.fill(p.theme.color_by_name("token_fill"));
    p.rect(left, py + 16, right - left, panel_h, 10);
    p.noStroke();
    p.fill(error ? p.theme.color_by_name("red") : p.theme.color_by_name("accent"));
    for (int i = 0; i < lines.size() && i < max_lines; i++) {
      p.text(lines.get(i), left + 24, py + 56 + i * 32);
    }
  }

  /** Greedy wrap for code-like text: break at spaces when possible, otherwise mid-token. */
  private static List<String> wrap(ProcessCene p, String s, float max_width) {
    List<String> lines = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String word : s.split(" ")) {
      String candidate = line.length() == 0 ? word : line + " " + word;
      if (p.textWidth(candidate) <= max_width) {
        line = new StringBuilder(candidate);
        continue;
      }
      if (line.length() > 0) lines.add(line.toString());
      line = new StringBuilder(word);
      while (p.textWidth(line.toString()) > max_width && line.length() > 1) {
        int cut = line.length() - 1;
        while (cut > 1 && p.textWidth(line.substring(0, cut)) > max_width) cut--;
        lines.add(line.substring(0, cut));
        line = new StringBuilder(line.substring(cut));
      }
    }
    if (line.length() > 0) lines.add(line.toString());
    return lines;
  }

  private String getQueryString(String parser_name, int query_index) {
    String query_string = "";
    List<String> queries = queries_by_parser.get(parser_name);
    if (query_index > 0) {
      query_string = queries.get(query_index - 1);
    }
    return query_string;
  }

  protected String getDescription(int step) {
    String parser_name = parsers.get(getCurrentVariationIndex());
    String query_string = getQueryString(parser_name, step);

    String qs = "";
    if (step > 0) {
      qs = "\nQuery: " + query_string;
    }

    String description = "Query Parser: " + parser_name + qs;

    return description;
  }

  protected String getOutput(int step) {
    if (step == 0) {
      return "";
    }
    String parser_name = parsers.get(getCurrentVariationIndex());
    String query_string = getQueryString(parser_name, step);

    StringBuilder parsed_query = new StringBuilder();
    if (!query_string.isEmpty()) {
      try {
        Query query = parse(parser_name, query_string);
        parsed_query.append("Query class: " + query.getClass().getName() + "\n\n");
        parsed_query.append(query.toString());
        if (parsed_query.length() > 200) {
          parsed_query.insert(200, '\n');
        }
      } catch (Exception e) {
        parsed_query.append("ERROR:" + e.getLocalizedMessage());
      }
    }
    return parsed_query.toString();
  }

  private static Query parse(String parser_name, String query_string) throws Exception {
    Query query = null;
    // TODO: `if` statements here need to go.... abstract this to our own "query parser" abstraction like org.processcene.TextAnalyzer
    if (parser_name.equals("Classic")) {
      QueryParser parser = new QueryParser("title", new StandardAnalyzer());
      query = parser.parse(query_string);
    }

    if (parser_name.equals("Surround")) {
      SrndQuery srndQuery = org.apache.lucene.queryparser.surround.parser.QueryParser.parse(query_string);
      query = srndQuery.makeLuceneQueryField("title", new BasicQueryFactory());
    }
    if (parser_name.equals("Simple")) {
      Map<String, Float> weights = new HashMap<>();
      weights.put("title", 5.0f);
      weights.put("category", 2.0f);
      SimpleQueryParser sqp = new SimpleQueryParser(new StandardAnalyzer(), weights);
      sqp.setDefaultOperator(BooleanClause.Occur.MUST);
      query = sqp.parse(query_string);
    }
    if (parser_name.equals("ComplexPhrase")) {
      ComplexPhraseQueryParser cpqp = new ComplexPhraseQueryParser("title", new StandardAnalyzer());
      query = cpqp.parse(query_string);
    }
    return query;
  }

  @Override
  public int getNumberOfSteps() {
    return queries_by_parser.get(parsers.get(getCurrentVariationIndex())).size();
  }

  @Override
  public int getNumberOfVariations() {
    return parsers.size();
  }
}


