package org.processcene.mongodb.search;

import org.bson.Document;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.core.SearchEngineAdapter;
import processing.core.PApplet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A search box being typed into, one character per step, with as-you-type suggestions under it.
 * Step 0 is the empty box; step i has the first i characters of the query, and the suggestions
 * MongoDB Search returns for them.
 * <p>
 * The queries follow MongoDB's as-you-type suggestions solution:
 * https://www.mongodb.com/docs/atlas/architecture/current/solutions-library/retail-as-you-type-suggestions/
 * with the query building ported from examples/movies/suggest.js in
 * https://github.com/mongodb-developer/mongodb-search-as-you-type-suggest, function for function.
 * The adapter supplies the rest of that example's setup: its collection is the "entities" collection
 * (setup.js), its index_name an index defined by entities_index_config.json ("entities_index" if the adapter
 * names none). `bin/processcene setup entities` creates both from sample_mflix.movies (see Setup).
 * <p>
 * Beside the suggestions is the article's scoring figure, filled in for the selected suggestion (the
 * hovered one, else the top one): ( clause + clause + ... ) × weight = score, each clause's contribution
 * read from the document's scoreDetails.
 * <p>
 * For now the adapter must be a MongoDBSearchAdapter; anything else shows a message on the slide.
 * Every prefix is queried once, in init(); draw() only renders.
 */
public class AsYouTypeSlide extends BaseSlide {
  private static final int LIMIT = 10;  // as in suggest.js
  private static final int CURSOR_BLINK_MS = 500;
  private static final boolean HOVER_ENABLED = System.getenv("PROCESSCENE_TOUR") == null;

  private final SearchEngineAdapter engine;
  private final String query;

  /** A suggestion's score as the article's figure has it: ( sum of the matching clauses ) × weight. */
  private record Breakdown(Map<String, Double> by_multi, double sum, double weight) {}

  /** One suggestion: an entity, its score and how it matched. */
  private record Suggestion(String name, String type, Object weight, double score,
                            List<Document> highlight, Breakdown breakdown) {}

  /** The suggestions for one prefix, index = number of characters typed. */
  private record Suggestions(List<Suggestion> list, long query_time) {}

  private final List<Suggestions> by_prefix = new ArrayList<>();
  private String index_name = Setup.ENTITIES_INDEX;
  private String namespace = "";
  private String error;

  public AsYouTypeSlide(String title, SearchEngineAdapter engine, String query) {
    super(title);
    this.engine = engine;
    this.query = query;
  }

  // ---- query building, after suggest.js ----

  private static Document name_path(String multi) {
    return new Document("value", "name").append("multi", multi);
  }

  static Document text_match(String multi, String query) {
    return new Document("text", new Document("query", query)
        .append("path", name_path(multi)));
  }

  static Document phrase_match(String multi, String query) {
    return new Document("phrase", new Document("query", query)
        .append("path", name_path(multi))
        .append("slop", 100));
  }

  static Document fuzzy_text_match(String multi, String query) {
    return new Document("text", new Document("query", query)
        .append("path", name_path(multi))
        .append("fuzzy", new Document("prefixLength", 1).append("maxExpansions", 10)));
  }

  static Document prefix_match(String multi, String prefix) {
    return new Document("wildcard", new Document("query", prefix + "*")
        .append("path", name_path(multi))
        .append("allowAnalyzedField", true));
  }

  static Document boost(Document operator, double boost) {
    // Find the first/only key and set `score` under that nested object
    operator.get(operator.keySet().iterator().next(), Document.class)
        .append("score", new Document("boost", new Document("value", boost)));
    return operator;
  }

  /** One should clause: the multi-analyzed name field it queries, the call that builds it and its boost (shown), the operator. */
  record Clause(String multi, String call, Double boost, Document operator) {
    Clause(String multi, String call, Document operator) { this(multi, call, null, operator); }
    Clause(String multi, String call, double boost, Document operator) { this(multi, call, (Double) boost, AsYouTypeSlide.boost(operator, boost)); }
  }

  /** suggest.js's should clauses, in its order. */
  static List<Clause> shoulds(String query) {
    return List.of(
        new Clause("exact", "text_match(\"exact\", q)", 10, text_match("exact", query)),
        new Clause("lowercased", "prefix_match(\"lowercased\", q.lower)", 5, prefix_match("lowercased", query.toLowerCase())),
        new Clause("shingled", "text_match(\"shingled\", q)", 7, text_match("shingled", query)),
        new Clause("edge", "phrase_match(\"edge\", q)", phrase_match("edge", query)),
        new Clause("english", "fuzzy_text_match(\"english\", q)", 0.7, fuzzy_text_match("english", query)),
        new Clause("phonetic", "text_match(\"phonetic\", q)", 0.5, text_match("phonetic", query)));
  }

  static List<Document> pipeline(String query, String index) {
    return List.of(
        new Document("$search", new Document("compound", new Document("should", shoulds(query).stream().map(Clause::operator).toList())
            .append("score", new Document("boost", new Document("path", "weight").append("undefined", 1.0))))
            .append("index", index)
            .append("scoreDetails", true)
            .append("highlight", new Document("path", List.of("name", name_path("edge"), name_path("lowercased"))))),
        new Document("$project", new Document("name", 1).append("type", 1).append("year", 1).append("weight", 1)
            .append("score", new Document("$meta", "searchScore"))
            .append("scoreDetails", new Document("$meta", "searchScoreDetails"))
            .append("highlights", new Document("$meta", "searchHighlights"))),
        new Document("$limit", LIMIT));
  }

  // ---- running the queries ----

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    if (!(engine instanceof MongoDBSearchAdapter mdb)) {
      error = "As-you-type suggestions need a MongoDBSearchAdapter (got "
          + (engine == null ? "none" : engine.getClass().getSimpleName()) + ")";
      return;
    }
    if (mdb.index_name != null) index_name = mdb.index_name;
    namespace = mdb.collection.getNamespace().getFullName();

    try {
      // A $search on a missing index silently finds nothing, so say so instead
      if (mdb.collection.aggregate(List.of(new Document("$listSearchIndexes", new Document("name", index_name)))).first() == null) {
        error = "No search index \"" + index_name + "\" on " + namespace + ". To create the entities and their index"
            + " from sample_mflix.movies: bin/processcene setup entities";
        return;
      }
      by_prefix.add(new Suggestions(List.of(), 0));  // nothing typed yet
      for (int i = 1; i <= query.length(); i++) {
        long start = System.currentTimeMillis();
        List<Suggestion> list = new ArrayList<>();
        for (Document d : mdb.collection.aggregate(pipeline(query.substring(0, i), index_name))) {
          list.add(new Suggestion(d.getString("name"), d.getString("type"), d.get("weight"),
              d.get("score", Number.class).doubleValue(), bestHighlight(d.getList("highlights", Document.class)),
              breakdown(d.get("scoreDetails", Document.class))));
        }
        by_prefix.add(new Suggestions(list, System.currentTimeMillis() - start));
      }
    } catch (RuntimeException e) {
      error = e.getMessage();
      System.err.println(getTitle() + ": " + error);
    }
  }

  /** The highest scoring highlight's texts ({value, type: "hit" | "text"}), or null. */
  private static List<Document> bestHighlight(List<Document> highlights) {
    if (highlights == null) return null;
    Document best = null;
    for (Document h : highlights) {
      if (best == null || h.get("score", Number.class).doubleValue() > best.get("score", Number.class).doubleValue()) best = h;
    }
    return (best == null) ? null : best.getList("texts", Document.class);
  }

  // ---- reading scoreDetails into the figure's terms ----

  private static final Pattern MULTI = Pattern.compile("\\$multi/name\\.(\\w+)");

  /**
   * The root of scoreDetails (the weight function score) is a "product of" a "sum of", with one child per
   * matching should clause (its value includes the clause's boost), and "weight". Each clause child names
   * its multi field ($multi/name.edge:matr ...) in its own description or a nested one: fuzzy and phonetic
   * matches come as their own "sum of".
   */
  private static Breakdown breakdown(Document score_details) {
    Map<String, Double> by_multi = new LinkedHashMap<>();
    if (score_details == null) return new Breakdown(by_multi, 0, 1);
    Document product = child(score_details, "product of");
    Document sum = child(product == null ? score_details : product, "sum of");
    Document weight = (product == null) ? null : child(product, "weight");
    if (sum != null) {
      for (Document clause : sum.getList("details", Document.class)) by_multi.merge(multiOf(clause), value(clause), Double::sum);
    }
    return new Breakdown(by_multi, sum == null ? value(score_details) : value(sum), weight == null ? 1 : value(weight));
  }

  /** The direct child whose description starts with this. */
  private static Document child(Document details, String description) {
    for (Document d : details.getList("details", Document.class)) {
      if (d.getString("description").startsWith(description)) return d;
    }
    return null;
  }

  private static String multiOf(Document details) {
    Matcher m = MULTI.matcher(details.getString("description"));
    if (m.find()) return m.group(1);
    for (Document d : details.getList("details", Document.class)) {
      String multi = multiOf(d);
      if (multi != null) return multi;
    }
    return null;
  }

  private static double value(Document details) {
    return details.get("value", Number.class).doubleValue();
  }

  @Override
  public int getNumberOfSteps() {
    return query.length();  // steps 0..length: nothing typed, then one more character each step
  }

  // ---- drawing ----

  @Override
  public void draw(ProcessCene p, int step) {
    String typed = query.substring(0, Math.min(step, query.length()));
    float margin = Math.max(p.theme.margin, 40);

    float top;
    if (p.theme.brand_layout) {
      top = p.theme.header(p, "As-you-type suggestions  ·  " + namespace + "  ·  " + index_name, getTitle()) + 30;
    } else {
      p.textSize(30);
      p.fill(p.theme.foreground);
      p.text(getTitle(), margin, 50);
      top = 90;
    }

    // Left: the search box and its suggestions. Right: the score formula for the selected one.
    float box_x = margin;
    float box_w = p.width * 0.54f;
    float box_h = 72;
    drawSearchBox(p, typed, box_x, top, box_w, box_h);

    if (error != null) {
      p.fill(p.theme.error_color);
      p.theme.monoFont(p, 18);
      p.text(error, box_x, top + box_h + 40, p.width - 2 * margin, 200);
      super.draw(p, step);
      return;
    }

    Suggestions s = (!typed.isEmpty() && step < by_prefix.size()) ? by_prefix.get(step) : null;
    Suggestion selected = null;
    if (s != null) {
      int hovered = drawSuggestions(p, s, box_x, top + box_h + 12, box_w, p.height - 90);
      if (!s.list().isEmpty()) selected = s.list().get(Math.max(hovered, 0));
    }

    float panel_x = box_x + box_w + 44;
    drawFormula(p, typed, s, selected, panel_x, top + 6, p.width - margin - panel_x);

    super.draw(p, step);
  }

  private void drawSearchBox(ProcessCene p, String typed, float x, float y, float w, float h) {
    p.stroke(p.theme.color_by_name("accent"));
    p.strokeWeight(2);
    p.fill(p.theme.background);
    p.rect(x, y, w, h, h / 2);

    // Magnifying glass
    float icon_x = x + 36, icon_y = y + h / 2 - 3;
    p.noFill();
    p.stroke(p.theme.color_by_name("muted"));
    p.strokeWeight(3);
    p.circle(icon_x, icon_y, 22);
    p.line(icon_x + 8, icon_y + 8, icon_x + 16, icon_y + 16);
    p.strokeWeight(1);

    // Typed text (or placeholder), then the blinking cursor right after it
    float text_size = 32;
    float text_x = icon_x + 36;
    float baseline = y + h / 2 + text_size * 0.35f;
    p.theme.bodyFont(p, text_size);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.noStroke();
    p.fill(typed.isEmpty() ? p.theme.color_by_name("muted") : p.theme.foreground);
    p.text(typed.isEmpty() ? "Search..." : typed, text_x, baseline);
    if ((p.millis() / CURSOR_BLINK_MS) % 2 == 0) {
      float cursor_x = text_x + (typed.isEmpty() ? 0 : p.textWidth(typed)) + 3;
      p.stroke(p.theme.color_by_name("accent"));
      p.strokeWeight(3);
      p.line(cursor_x, y + 18, cursor_x, y + h - 18);
      p.strokeWeight(1);
    }
  }

  /** The suggestions pop-up; returns the index of the suggestion under the mouse, or -1. */
  private int drawSuggestions(ProcessCene p, Suggestions s, float x, float y, float w, float bottom) {
    if (s.list().isEmpty()) {
      p.theme.bodyFont(p, 22);
      p.fill(p.theme.color_by_name("muted"));
      p.text("No suggestions", x + 28, y + 40);
      return -1;
    }
    float row_h = Math.min(48, (bottom - y - 16) / s.list().size());
    float h = row_h * s.list().size() + 16;

    // Soft shadow, then the panel
    p.noStroke();
    p.fill(0, 60);
    p.rect(x + 4, y + 6, w, h, 14);
    p.fill(p.theme.background);
    p.stroke(p.theme.color_by_name("axis"));
    p.rect(x, y, w, h, 14);

    int hovered = -1;
    if (HOVER_ENABLED && p.mouseX >= x && p.mouseX < x + w) {
      int i = (int) Math.floor((p.mouseY - y - 8) / row_h);
      if (p.mouseY >= y + 8 && i < s.list().size()) hovered = i;
    }
    int selected = Math.max(hovered, 0);  // the hovered row, else the top suggestion

    for (int i = 0; i < s.list().size(); i++) {
      Suggestion sug = s.list().get(i);
      float row_y = y + 8 + i * row_h;
      if (i == selected) {
        p.noStroke();
        p.fill(p.theme.color_by_name("token_fill"));
        p.rect(x + 8, row_y, w - 16, row_h, 10);
      }

      float baseline = row_y + row_h / 2 + 8;

      // Right side: score, then the type chip to its left
      p.theme.monoFont(p, 14);
      p.fill(p.theme.color_by_name("muted"));
      String score = String.format("%.2f", sug.score());
      float score_x = x + w - 24 - p.textWidth(score);
      p.text(score, score_x, baseline - 2);
      String type = sug.type() == null ? "?" : sug.type().toUpperCase();
      float chip_w = p.textWidth(type) + 16;
      float chip_x = score_x - 16 - chip_w;
      p.noFill();
      p.stroke(typeColor(p, sug.type()));
      p.rect(chip_x, row_y + row_h / 2 - 12, chip_w, 22, 11);
      p.noStroke();
      p.fill(typeColor(p, sug.type()));
      p.text(type, chip_x + 8, baseline - 2);

      // Left: the name, with MongoDB Search's highlight hits in the accent color
      p.theme.bodyFont(p, Math.min(24, row_h * 0.55f));
      drawHighlighted(p, sug, x + 28, baseline, chip_x - 16 - (x + 28));
    }
    return hovered;
  }

  private void drawHighlighted(ProcessCene p, Suggestion sug, float x, float baseline, float max_w) {
    String name = sug.name() == null ? "" : sug.name();
    List<Document> texts = sug.highlight();
    StringBuilder joined = new StringBuilder();
    if (texts != null) for (Document t : texts) joined.append(t.getString("value"));
    if (texts == null || !joined.toString().equals(name) || p.textWidth(name) > max_w) {
      p.fill(p.theme.foreground);  // no usable highlight, or too long to split up: the plain (fitted) name
      p.text(MongoDarkTheme.fit(p, name, max_w), x, baseline);
      return;
    }
    for (Document t : texts) {
      String value = t.getString("value");
      p.fill("hit".equals(t.getString("type")) ? p.theme.color_by_name("accent") : p.theme.foreground);
      p.text(value, x, baseline);
      x += p.textWidth(value);
    }
  }

  private static int typeColor(ProcessCene p, String type) {
    if ("title".equals(type)) return p.theme.color_by_name("blue");
    if ("cast".equals(type)) return p.theme.color_by_name("amber");
    if ("genre".equals(type)) return p.theme.color_by_name("purple");
    return p.theme.color_by_name("accent");
  }

  /**
   * The article's scoring figure as text: ( one row per suggest.js clause, joined by + ) × weight = score,
   * with the selected suggestion's numbers. Clauses it didn't match are dimmed.
   */
  private void drawFormula(ProcessCene p, String typed, Suggestions s, Suggestion sel, float x, float y, float w) {
    int muted = p.theme.color_by_name("muted");
    int accent = p.theme.color_by_name("accent");

    p.theme.monoFont(p, 14);
    p.fill(muted);
    p.text("$search  ·  compound.should  ·  limit " + LIMIT, x, y + 10);
    p.theme.monoFont(p, 20);
    p.fill(p.theme.foreground);
    p.text("q = \"" + typed + "\"", x, y + 44);
    if (sel != null) {
      p.theme.bodyFont(p, 22);
      p.fill(accent);
      p.text(MongoDarkTheme.fit(p, sel.name(), w), x, y + 80);
    }

    // ( clause rows )
    List<Clause> clauses = shoulds(typed);
    float paren_w = 18, row_h = 34;
    float rows_y = y + 100;
    float rows_h = clauses.size() * row_h;
    float plus_x = x + paren_w + 8;
    float call_x = plus_x + 20;
    float value_right = x + w - paren_w - 12;

    p.noFill();
    p.stroke(p.theme.color_by_name("axis"));
    p.strokeWeight(4);
    p.arc(x + paren_w, rows_y + rows_h / 2, paren_w * 2, rows_h + 10, PApplet.HALF_PI, PApplet.PI + PApplet.HALF_PI);
    p.arc(x + w - paren_w, rows_y + rows_h / 2, paren_w * 2, rows_h + 10, -PApplet.HALF_PI, PApplet.HALF_PI);
    p.strokeWeight(1);
    p.noStroke();

    p.theme.monoFont(p, 14);
    for (int i = 0; i < clauses.size(); i++) {
      Clause c = clauses.get(i);
      Double v = (sel == null) ? null : sel.breakdown().by_multi().get(c.multi());
      float baseline = rows_y + i * row_h + row_h / 2 + 5;
      p.fill(muted);
      if (i > 0) p.text("+", plus_x, baseline);
      p.fill(v != null ? accent : muted);
      String call = MongoDarkTheme.fit(p, c.call(), value_right - 110 - call_x);
      p.text(call, call_x, baseline);
      if (c.boost() != null) {
        p.fill(muted);
        p.text("\u00d7" + java.math.BigDecimal.valueOf(c.boost()).stripTrailingZeros().toPlainString(),
            call_x + p.textWidth(call) + 10, baseline);
      }
      String value = (v != null) ? String.format("%.2f", v) : (sel == null ? "" : "\u2014");
      p.fill(v != null ? p.theme.foreground : muted);
      p.text(value, value_right - p.textWidth(value), baseline);
    }

    // × weight = score
    if (sel != null) {
      Breakdown b = sel.breakdown();
      float line_y = rows_y + rows_h + 44;
      p.theme.monoFont(p, 16);
      formulaLine(p, "sum", String.format("%.2f", b.sum()), muted, p.theme.foreground, call_x, value_right, line_y);
      String weight_label = "\u00d7 weight" + (sel.weight() == null ? "  (none: 1.0)" : "");
      formulaLine(p, weight_label, String.format("%.2f", b.weight()), muted, p.theme.foreground, call_x, value_right, line_y + 30);
      p.theme.monoFont(p, 22);
      formulaLine(p, "= score", String.format("%.2f", sel.score()), accent, accent, call_x, value_right, line_y + 66);
      if (Math.abs(b.sum() * b.weight() - sel.score()) > 0.01 * Math.max(1, sel.score())) {
        p.theme.monoFont(p, 13);
        p.fill(p.theme.color_by_name("amber"));
        p.text("scoreDetails didn't add up to the score as expected", call_x, line_y + 92);
      }
    }

    if (s != null) {
      p.theme.monoFont(p, 16);
      p.fill(muted);
      p.text(s.list().size() + (s.list().size() == 1 ? " suggestion" : " suggestions") + "  ·  " + s.query_time() + " ms",
          x, p.height - 110);
    }
  }

  private static void formulaLine(ProcessCene p, String label, String value, int label_color, int value_color,
                                  float x, float value_right, float y) {
    p.fill(label_color);
    p.text(label, x, y);
    p.fill(value_color);
    p.text(value, value_right - p.textWidth(value), y);
  }
}
