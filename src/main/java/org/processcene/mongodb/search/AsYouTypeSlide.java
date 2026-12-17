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
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A search box being typed into, one character per step, with as-you-type suggestions under it.
 * Step 0 is the empty box; step i has the first i characters of the query, and the suggestions
 * MongoDB Search returns for them.
 * <p>
 * The default implementation ("compound") follows MongoDB's as-you-type suggestions solution:
 * https://www.mongodb.com/docs/atlas/architecture/current/solutions-library/retail-as-you-type-suggestions/
 * with the query building ported from examples/movies/suggest.js in
 * https://github.com/mongodb-developer/mongodb-search-as-you-type-suggest, function for function.
 * The other ("autocomplete") is the autocomplete operator on the same name field. Both boost by the
 * entity's weight.
 * The adapter supplies the rest of that example's setup: its collection is the "entities" collection
 * (setup.js), its index_name an index defined by entities_index_config.json ("entities_index" if the adapter
 * names none). `bin/processcene setup entities` creates both from sample_mflix.movies (see Setup).
 * <p>
 * With one adapter and implementation, beside the suggestions is the article's scoring figure, filled in for the selected
 * suggestion (the hovered one, else the top one): ( clause + clause + ... ) × weight = score, each clause's
 * contribution read from the document's scoreDetails.
 * <p>
 * With two adapters, each with a named implementation, two search boxes side by side are typed into
 * together. The scoring figure only appears while a suggestion is hovered, over the other column; the
 * same entity in the other column is outlined, to compare where each implementation ranks it.
 * <p>
 * For now the adapters must be MongoDBSearchAdapters; anything else shows a message on the slide.
 * Every prefix is queried once, in init(); draw() only renders.
 */
public class AsYouTypeSlide extends BaseSlide {
  private static final int LIMIT = 10;  // as in suggest.js
  private static final int CURSOR_BLINK_MS = 500;
  private static final boolean HOVER_ENABLED = System.getenv("PROCESSCENE_TOUR") == null;

  private final String query;

  /** A suggestion's score as the article's figure has it: ( sum of the matching clauses ) × weight. */
  private record Breakdown(Map<String, Double> by_clause, double sum, double weight) {}

  /** One suggestion: an entity, its score and how it matched. */
  private record Suggestion(String name, String type, Object weight, double score,
                            List<Document> highlight, Breakdown breakdown) {}

  /** The suggestions for one prefix, index = number of characters typed. */
  private record Suggestions(List<Suggestion> list, long query_time) {}

  /** One search box: an adapter, the implementation it runs, and its suggestions for every prefix. */
  private static final class Side {
    final SearchEngineAdapter engine;
    final String implementation_name;
    Implementation implementation;
    // Filled in by a background thread (see init) while draw() reads it, hence thread-safe and volatile
    final List<Suggestions> by_prefix = new CopyOnWriteArrayList<>();
    String index_name = Setup.ENTITIES_INDEX;
    String namespace = "";
    volatile String error;
    volatile boolean loading;

    Side(SearchEngineAdapter engine, String implementation_name) {
      this.engine = engine;
      this.implementation_name = implementation_name;
    }

    Suggestions at(int step, String typed) {
      return (!typed.isEmpty() && error == null && step < by_prefix.size()) ? by_prefix.get(step) : null;
    }

    String label() {
      return (implementation == null) ? implementation_name : implementation.label;
    }
  }

  private final List<Side> sides = new ArrayList<>();

  /**
   * One implementation, with the scoring figure beside the suggestions. Implementation by name: "compound"
   * (suggest.js) or "autocomplete".
   */
  public AsYouTypeSlide(String title, SearchEngineAdapter engine, String implementation, String query) {
    super(title);
    this.query = query;
    sides.add(new Side(engine, implementation));
  }

  /**
   * Two implementations side by side, typed into together. Implementations by name: "compound" (suggest.js)
   * or "autocomplete".
   */
  public AsYouTypeSlide(String title, SearchEngineAdapter engine_a, String implementation_a,
                        SearchEngineAdapter engine_b, String implementation_b, String query) {
    super(title);
    this.query = query;
    sides.add(new Side(engine_a, implementation_a));
    sides.add(new Side(engine_b, implementation_b));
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

  /** Multiply by the entity's weight, 1.0 for entities without one. */
  static Document weight_boost() {
    return new Document("boost", new Document("path", "weight").append("undefined", 1.0));
  }

  /**
   * One clause of the scoring figure: the key scoreDetails names it by (a name multi, or for autocomplete
   * the field type), the call that builds it and its boost (shown), and its operator (null when the clause
   * is only shown, not built).
   */
  record Clause(String key, String call, Double boost, Document operator) {
    Clause(String key, String call, Document operator) { this(key, call, null, operator); }
    Clause(String key, String call, double boost, Document operator) { this(key, call, (Double) boost, AsYouTypeSlide.boost(operator, boost)); }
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

  static Document suggest_compound(String query) {
    return new Document("compound", new Document("should", shoulds(query).stream().map(Clause::operator).toList())
        .append("score", weight_boost()));
  }

  static Document autocomplete_match(String query) {
    return new Document("autocomplete", new Document("query", query)
        .append("path", "name")
        .append("score", weight_boost()));
  }

  /** The ways to suggest, by name. */
  enum Implementation {
    COMPOUND("compound", "suggest.js  ·  compound.should") {
      Document operator(String q) { return suggest_compound(q); }
      List<Clause> clauses(String q) { return shoulds(q); }
      Object highlight_path() { return List.of("name", name_path("edge"), name_path("lowercased")); }
    },
    AUTOCOMPLETE("autocomplete", "autocomplete") {
      Document operator(String q) { return autocomplete_match(q); }
      // scoreDetails: a required autocomplete (edge gram) match, plus an optional whole-word match on the
      // name string field that the autocomplete operator adds by itself
      List<Clause> clauses(String q) {
        return List.of(
            new Clause("autocomplete", "autocomplete(\"name\", q)", (Document) null)
            /* ,new Clause("string", "whole words on \"name\" (implicit)", (Document) null) */);
      }
      Object highlight_path() { return "name"; }
    };

    final String key;
    final String label;

    Implementation(String key, String label) {
      this.key = key;
      this.label = label;
    }

    abstract Document operator(String query);
    abstract List<Clause> clauses(String query);
    abstract Object highlight_path();

    static Implementation named(String key) {
      for (Implementation i : values()) if (i.key.equalsIgnoreCase(key)) return i;
      return null;
    }
  }

  static List<Document> pipeline(Implementation implementation, String query, String index) {
    return List.of(
        new Document("$search", implementation.operator(query)
            .append("index", index)
            .append("scoreDetails", true)
            .append("highlight", new Document("path", implementation.highlight_path()))),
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
    // One $search per prefix per side adds up (30 for a 15-character query), so each side runs its queries in
    // its own background thread instead of holding up the deck's start. Prefixes appear as they arrive.
    for (Side side : sides) {
      side.loading = true;
      Thread t = new Thread(() -> {
        try {
          initSide(side);
        } finally {
          side.loading = false;
        }
      }, "as-you-type-" + side.implementation_name);
      t.setDaemon(true);
      t.start();
    }
  }

  private void initSide(Side side) {
    side.implementation = Implementation.named(side.implementation_name);
    if (side.implementation == null) {
      side.error = "Unknown as-you-type implementation \"" + side.implementation_name + "\" (known: compound, autocomplete)";
      return;
    }
    if (!(side.engine instanceof MongoDBSearchAdapter mdb)) {
      side.error = "As-you-type suggestions need a MongoDBSearchAdapter (got "
          + (side.engine == null ? "none" : side.engine.getClass().getSimpleName()) + ")";
      return;
    }
    if (mdb.index_name != null) side.index_name = mdb.index_name;
    side.namespace = mdb.collection.getNamespace().getFullName();

    try {
      // A $search on a missing index silently finds nothing, so say so instead
      if (mdb.collection.aggregate(List.of(new Document("$listSearchIndexes", new Document("name", side.index_name)))).first() == null) {
        side.error = "No search index \"" + side.index_name + "\" on " + side.namespace + ". To create the entities and their index"
            + " from sample_mflix.movies: bin/processcene setup entities";
        return;
      }
      side.by_prefix.add(new Suggestions(List.of(), 0));  // nothing typed yet
      for (int i = 1; i <= query.length(); i++) {
        long start = System.currentTimeMillis();
        List<Suggestion> list = new ArrayList<>();
        for (Document d : mdb.collection.aggregate(pipeline(side.implementation, query.substring(0, i), side.index_name))) {
          list.add(new Suggestion(d.getString("name"), d.getString("type"), d.get("weight"),
              d.get("score", Number.class).doubleValue(), bestHighlight(d.getList("highlights", Document.class)),
              breakdown(d.get("scoreDetails", Document.class))));
        }
        side.by_prefix.add(new Suggestions(list, System.currentTimeMillis() - start));
      }
    } catch (RuntimeException e) {
      side.error = e.getMessage();
      System.err.println(getTitle() + " (" + side.implementation_name + "): " + side.error);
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

  /** compound: the multi a clause queries ($multi/name.edge:matr ...) */
  private static final Pattern MULTI = Pattern.compile("\\$multi/name\\.(\\w+)");
  /** autocomplete: the field type ($type:autocomplete/name:matr, $type:string/name:matr) */
  private static final Pattern TYPE = Pattern.compile("\\$type:(\\w+)/name");

  /**
   * The root of scoreDetails (the weight function score) is a "product of" a "sum of", with one child per
   * matching clause (its value includes the clause's boost), and "weight". Each clause child names what it
   * matched in its own description or a nested one: fuzzy and phonetic matches, and multi-word autocomplete,
   * come as their own "sum of".
   */
  private static Breakdown breakdown(Document score_details) {
    Map<String, Double> by_clause = new LinkedHashMap<>();
    if (score_details == null) return new Breakdown(by_clause, 0, 1);
    Document product = child(score_details, "product of");
    Document sum = child(product == null ? score_details : product, "sum of");
    Document weight = (product == null) ? null : child(product, "weight");
    if (sum != null) {
      for (Document clause : sum.getList("details", Document.class)) {
        String key = find(clause, MULTI);
        by_clause.merge(key != null ? key : find(clause, TYPE), value(clause), Double::sum);
      }
    }
    return new Breakdown(by_clause, sum == null ? value(score_details) : value(sum), weight == null ? 1 : value(weight));
  }

  /** The direct child whose description starts with this. */
  private static Document child(Document details, String description) {
    for (Document d : details.getList("details", Document.class)) {
      if (d.getString("description").startsWith(description)) return d;
    }
    return null;
  }

  /** The pattern's first group in this description or the first nested one that has it. */
  private static String find(Document details, Pattern pattern) {
    Matcher m = pattern.matcher(details.getString("description"));
    if (m.find()) return m.group(1);
    for (Document d : details.getList("details", Document.class)) {
      String found = find(d, pattern);
      if (found != null) return found;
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
    Side first = sides.get(0);

    float top;
    if (p.theme.brand_layout) {
      String kicker = (sides.size() == 1)
          ? "As-you-type suggestions  ·  " + first.namespace + "  ·  " + first.index_name
          : "As-you-type suggestions  ·  side by side  ·  " + first.namespace
            + (sameIndex() ? "  ·  " + first.index_name : "");
      top = p.theme.header(p, kicker, getTitle()) + 30;
    } else {
      p.textSize(30);
      p.fill(p.theme.foreground);
      p.text(getTitle(), margin, 50);
      top = 90;
    }

    if (sides.size() == 1) {
      drawSingle(p, first, step, typed, margin, top);
    } else {
      drawSideBySide(p, step, typed, margin, top);
    }
    super.draw(p, step);
  }

  /** Left: the search box and its suggestions. Right: the score formula for the selected one. */
  private void drawSingle(ProcessCene p, Side side, int step, String typed, float margin, float top) {
    float box_x = margin;
    float box_w = p.width * 0.54f;
    float box_h = 72;
    drawSearchBox(p, typed, box_x, top, box_w, box_h);

    if (side.error != null) {
      drawError(p, side.error, box_x, top + box_h + 40, p.width - 2 * margin);
      return;
    }

    Suggestions s = side.at(step, typed);
    Suggestion selected = null;
    if (s == null && side.loading && !typed.isEmpty()) drawSearching(p, box_x, top + box_h + 40);
    if (s != null) {
      float list_y = top + box_h + 12, bottom = p.height - 90;
      int hovered = rowAt(p, s, box_x, list_y, box_w, bottom);
      int sel = s.list().isEmpty() ? -1 : Math.max(hovered, 0);  // the hovered row, else the top suggestion
      drawSuggestions(p, s, box_x, list_y, box_w, bottom, sel, null);
      if (sel >= 0) selected = s.list().get(sel);
    }

    float panel_x = box_x + box_w + 44;
    drawFormula(p, side.implementation, typed, s, selected, panel_x, top + 6, p.width - margin - panel_x);
  }

  /** Two columns, each a labelled search box and its suggestions; the formula only for a hovered suggestion. */
  private void drawSideBySide(ProcessCene p, int step, String typed, float margin, float top) {
    float gap = 48;
    float col_w = (p.width - 2 * margin - gap) / 2;
    float box_y = top + 24, box_h = 72;
    float list_y = box_y + box_h + 12, bottom = p.height - 90;
    Side a = sides.get(0), b = sides.get(1);
    float ax = margin, bx = margin + col_w + gap;

    Suggestions sa = a.at(step, typed), sb = b.at(step, typed);
    int ha = rowAt(p, sa, ax, list_y, col_w, bottom);
    int hb = rowAt(p, sb, bx, list_y, col_w, bottom);
    Suggestion hov_a = (ha >= 0) ? sa.list().get(ha) : null;
    Suggestion hov_b = (hb >= 0) ? sb.list().get(hb) : null;

    drawColumn(p, a, sa, typed, ax, top, box_y, box_h, list_y, col_w, bottom, ha, hov_b);
    drawColumn(p, b, sb, typed, bx, top, box_y, box_h, list_y, col_w, bottom, hb, hov_a);

    // Over the other column, so the hovered one stays in view
    if (hov_a != null) drawFormulaOverlay(p, a, typed, hov_a, bx, box_y, col_w);
    else if (hov_b != null) drawFormulaOverlay(p, b, typed, hov_b, ax, box_y, col_w);
  }

  private void drawColumn(ProcessCene p, Side side, Suggestions s, String typed, float x, float label_y,
                          float box_y, float box_h, float list_y, float w, float bottom, int selected, Suggestion partner) {
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.noStroke();
    p.theme.monoFont(p, 16);
    float label_w = w - 16;
    if (s != null) {
      String stats = s.list().size() + (s.list().size() == 1 ? " suggestion" : " suggestions") + "  ·  " + s.query_time() + " ms";
      p.fill(p.theme.color_by_name("muted"));
      p.text(stats, x + w - 8 - p.textWidth(stats), label_y + 8);
      label_w -= p.textWidth(stats) + 24;
    }
    String label = side.label() + (sameIndex() ? "" : "  ·  " + side.index_name);  // a shared index is in the kicker
    p.fill(p.theme.color_by_name("accent"));
    p.text(MongoDarkTheme.fit(p, label, label_w), x + 8, label_y + 8);

    drawSearchBox(p, typed, x, box_y, w, box_h);
    if (side.error != null) {
      drawError(p, side.error, x, list_y + 28, w);
    } else if (s != null) {
      drawSuggestions(p, s, x, list_y, w, bottom, selected, partner);
    } else if (side.loading && !typed.isEmpty()) {
      drawSearching(p, x, list_y + 28);
    }
  }

  /** This prefix's suggestions are still on their way (see init). */
  private static void drawSearching(ProcessCene p, float x, float y) {
    p.fill(p.theme.color_by_name("muted"));
    p.theme.monoFont(p, 18);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("Searching…", x + 8, y);
  }

  private boolean sameIndex() {
    return sides.stream().map(side -> side.namespace + "/" + side.index_name).distinct().count() == 1;
  }

  private static void drawError(ProcessCene p, String error, float x, float y, float w) {
    p.fill(p.theme.error_color);
    p.theme.monoFont(p, 18);
    p.text(error, x, y, w, 200);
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

  private static float rowHeight(Suggestions s, float y, float bottom) {
    return Math.min(48, (bottom - y - 16) / s.list().size());
  }

  /** The index of the suggestion under the mouse in this pop-up, or -1. */
  private static int rowAt(ProcessCene p, Suggestions s, float x, float y, float w, float bottom) {
    if (!HOVER_ENABLED || s == null || s.list().isEmpty()) return -1;
    if (p.mouseX < x || p.mouseX >= x + w || p.mouseY < y + 8) return -1;
    int i = (int) Math.floor((p.mouseY - y - 8) / rowHeight(s, y, bottom));
    return (i < s.list().size()) ? i : -1;
  }

  /** The suggestions pop-up, with the selected row (-1 for none) filled and any row for partner outlined. */
  private void drawSuggestions(ProcessCene p, Suggestions s, float x, float y, float w, float bottom,
                               int selected, Suggestion partner) {
    if (s.list().isEmpty()) {
      p.theme.bodyFont(p, 22);
      p.fill(p.theme.color_by_name("muted"));
      p.text("No suggestions", x + 28, y + 40);
      return;
    }
    float row_h = rowHeight(s, y, bottom);
    float h = row_h * s.list().size() + 16;

    // Soft shadow, then the panel
    p.noStroke();
    p.fill(0, 60);
    p.rect(x + 4, y + 6, w, h, 14);
    p.fill(p.theme.background);
    p.stroke(p.theme.color_by_name("axis"));
    p.rect(x, y, w, h, 14);

    for (int i = 0; i < s.list().size(); i++) {
      Suggestion sug = s.list().get(i);
      float row_y = y + 8 + i * row_h;
      if (i == selected) {
        p.noStroke();
        p.fill(p.theme.color_by_name("token_fill"));
        p.rect(x + 8, row_y, w - 16, row_h, 10);
      }
      if (partner != null && Objects.equals(sug.name(), partner.name()) && Objects.equals(sug.type(), partner.type())) {
        p.noFill();
        p.stroke(p.theme.color_by_name("accent"));
        p.strokeWeight(2);
        p.rect(x + 8, row_y, w - 16, row_h, 10);
        p.strokeWeight(1);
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

  private static final float FORMULA_ROW_H = 34;

  /** drawFormula's height for this many clauses, with a suggestion selected. */
  private static float formulaHeight(int clauses) {
    return 100 + clauses * FORMULA_ROW_H + 44 + 66 + 30;
  }

  /** The formula on its own panel, for side-by-side mode. */
  private void drawFormulaOverlay(ProcessCene p, Side side, String typed, Suggestion sel, float x, float y, float w) {
    float pad = 24;
    float h = formulaHeight(formulaRows(side.implementation, typed, sel).size()) + 2 * pad;
    p.noStroke();
    p.fill(0, 90);
    p.rect(x + 6, y + 8, w, h, 16);
    p.fill(p.theme.background);
    p.stroke(p.theme.color_by_name("accent"));
    p.strokeWeight(2);
    p.rect(x, y, w, h, 16);
    p.strokeWeight(1);
    p.noStroke();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    drawFormula(p, side.implementation, typed, null, sel, x + pad, y + pad, w - 2 * pad);
  }

  /**
   * The article's scoring figure as text: ( one row per clause, joined by + ) × weight = score, with the
   * selected suggestion's numbers. Clauses it didn't match are dimmed. With s, the suggestion count and
   * time at the bottom of the window.
   */
  private void drawFormula(ProcessCene p, Implementation implementation, String typed, Suggestions s, Suggestion sel,
                           float x, float y, float w) {
    int muted = p.theme.color_by_name("muted");
    int accent = p.theme.color_by_name("accent");

    p.theme.monoFont(p, 14);
    p.fill(muted);
    p.text("$search  ·  " + implementation.label + "  ·  limit " + LIMIT, x, y + 10);
    p.theme.monoFont(p, 20);
    p.fill(p.theme.foreground);
    p.text("q = \"" + typed + "\"", x, y + 44);
    if (sel != null) {
      p.theme.bodyFont(p, 22);
      p.fill(accent);
      p.text(MongoDarkTheme.fit(p, sel.name(), w), x, y + 80);
    }

    // ( clause rows )
    List<Clause> clauses = formulaRows(implementation, typed, sel);
    int queried = implementation.clauses(typed).size();  // rows after these were added by MongoDB Search
    float paren_w = 18, row_h = FORMULA_ROW_H;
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
      Double v = (sel == null) ? null : sel.breakdown().by_clause().get(c.key());
      float baseline = rows_y + i * row_h + row_h / 2 + 5;
      p.fill(muted);
      if (i > 0) p.text("+", plus_x, baseline);
      p.fill(i >= queried ? p.theme.color_by_name("amber") : (v != null ? accent : muted));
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

  /**
   * The figure's rows: the implementation's clauses, then a row for each part of the selected suggestion's
   * score they don't cover. MongoDB Search adds some itself: autocomplete on a field that's also indexed as
   * a string ORs in a match on the string field (lucene.standard here), which scoreDetails shows as
   * $type:string/name. Without these rows the figure wouldn't add up to the score.
   */
  private static List<Clause> formulaRows(Implementation implementation, String typed, Suggestion sel) {
    List<Clause> rows = new ArrayList<>(implementation.clauses(typed));
    if (sel == null) return rows;
    for (String key : sel.breakdown().by_clause().keySet()) {
      if (rows.stream().noneMatch(c -> Objects.equals(c.key(), key))) {
        rows.add(new Clause(key, "implicit " + (key == null ? "match" : key + " match on \"name\""), (Document) null));
      }
    }
    return rows;
  }

  private static void formulaLine(ProcessCene p, String label, String value, int label_color, int value_color,
                                  float x, float value_right, float y) {
    p.fill(label_color);
    p.text(label, x, y);
    p.fill(value_color);
    p.text(value, value_right - p.textWidth(value), y);
  }
}
