package org.processcene.solr;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;
import processing.core.PImage;
import processing.event.KeyEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tags each text against a Solr Tagger collection and shows what was found.
 * Variations are the texts. Step 0 highlights every tag and summarizes its matches;
 * step N focuses on tag N and shows a card per matching document.
 * <p>
 * See https://solr.apache.org/guide/solr/latest/query-guide/tagger-handler.html
 * and bin/install solr.tagger for the "geonames" collection.
 */
public class SolrTaggerSlide extends BaseSlide {
  private final String collection;
  private final List<String> texts;
  private PImage solr_logo;
  private final List<JSONObject> tagger_responses = new ArrayList<>();
  private int last_frame = -10;

  // Fields shown first on a card, when present; any others follow in document order
  private static final List<String> PREFERRED_FIELDS = List.of(
      "countrycode", "population", "latitude", "longitude", "elevation", "timezone");
  private static final Set<String> HIDDEN_FIELDS = Set.of(
      "id", "name", "type", "_version_", "_root_", "alternative_names", "lastupdate");

  public SolrTaggerSlide(String title, String collection, List<String> texts) {
    super(title);
    this.collection = collection;
    this.texts = texts;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);

    tagAll();

    if (!p.theme.brand_layout) {
      // The logo's dark lettering only reads on a light background
      solr_logo = p.loadImage(ProcessCene.getFilePathFromResources("Solr_Logo_on_white.png"));
      solr_logo.resize(0, 100);
    }
  }

  // ---------- response helpers ----------

  /** Tag every text. Solr's answers (or errors) replace the previous ones. */
  private void tagAll() {
    SolrTagger tagger = new SolrTagger(collection);
    List<JSONObject> responses = new ArrayList<>();
    for (String text : texts) responses.add(tagger.tag(text));
    tagger_responses.clear();
    tagger_responses.addAll(responses);
  }

  private boolean anyFailed() {
    return tagger_responses.stream().anyMatch(r -> r.get("error") != null);
  }

  /** r tags again, e.g. once Solr has been started live. */
  @Override
  public void keyTyped(KeyEvent event) {
    if (event.getKey() == 'r') {
      tagAll();
      setStep(0);
    }
  }

  private JSONObject response() {
    if (tagger_responses.isEmpty()) return new JSONObject();  // no texts
    return tagger_responses.get(getCurrentVariationIndex());
  }

  private JSONArray tags(JSONObject response) {
    JSONArray tags = (JSONArray) response.get("tags");
    return (tags == null) ? new JSONArray() : tags;
  }

  private Map<String, JSONObject> entities(JSONObject response) {
    Map<String, JSONObject> entities = new HashMap<>();
    JSONObject r = (JSONObject) response.get("response");
    if (r == null) return entities;
    JSONArray docs = (JSONArray) r.get("docs");
    if (docs == null) return entities;
    for (Object o : docs) {
      JSONObject doc = (JSONObject) o;
      entities.put(String.valueOf(doc.get("id")), doc);
    }
    return entities;
  }

  /** The documents matching one tag, most populous first (when there's a population). */
  private List<JSONObject> matches(JSONObject tag, Map<String, JSONObject> entities) {
    List<JSONObject> docs = new ArrayList<>();
    for (Object id : (JSONArray) tag.get("ids")) {
      JSONObject doc = entities.get(String.valueOf(id));
      if (doc != null) docs.add(doc);
    }
    docs.sort(Comparator.comparingLong(SolrTaggerSlide::population).reversed());
    return docs;
  }

  private static long population(JSONObject doc) {
    Object v = unwrap(doc.get("population"));
    return (v instanceof Number) ? ((Number) v).longValue() : -1;
  }

  /** Solr returns multivalued fields as arrays; show single values bare. */
  private static Object unwrap(Object value) {
    if (value instanceof JSONArray && ((JSONArray) value).size() == 1) return ((JSONArray) value).get(0);
    return value;
  }

  private static String display(Object value) {
    value = unwrap(value);
    if (value instanceof JSONArray) {
      List<String> parts = new ArrayList<>();
      for (Object o : (JSONArray) value) parts.add(String.valueOf(o));
      return String.join(", ", parts);
    }
    if (value instanceof Long && (Long) value >= 10000) return String.format("%,d", (Long) value);
    return String.valueOf(value);
  }

  private static String docName(JSONObject doc) {
    Object name = doc.get("name");
    return (name == null) ? String.valueOf(doc.get("id")) : display(name);
  }

  private int typeColor(ProcessCene p, JSONObject doc) {
    String type = (String) unwrap(doc.get("type"));
    if ("genre".equals(type)) return p.theme.color_by_name("purple");
    if ("cast".equals(type)) return p.theme.color_by_name("amber");
    if ("city".equals(type)) return p.theme.color_by_name("blue");
    return p.theme.color_by_name("accent");
  }

  private static String fit(ProcessCene p, String s, float width) {
    if (p.textWidth(s) <= width) return s;
    while (s.length() > 1 && p.textWidth(s + "…") > width) s = s.substring(0, s.length() - 1);
    return s + "…";
  }

  // ---------- drawing ----------

  @Override
  public void draw(ProcessCene p, int step) {
    // Tagged at startup; if Solr wasn't answering then (say it's started live during the talk), try again on
    // coming back to the slide. A local Solr that's down refuses the connection at once, so this is quick.
    if (p.frameCount - last_frame > 2 && anyFailed()) tagAll();
    last_frame = p.frameCount;

    JSONObject response = response();
    JSONArray tags = tags(response);
    Map<String, JSONObject> entities = entities(response);
    String error = (String) response.get("error");

    float margin = Math.max(p.theme.margin, 30);
    float bottom = p.height - 80;  // clear of the footer
    float top;

    String kicker = "Solr Tagger  ·  " + collection
        + (error == null ? "  ·  " + tags.size() + (tags.size() == 1 ? " tag" : " tags")
        + "  ·  " + entities.size() + (entities.size() == 1 ? " matching doc" : " matching docs") : "");
    if (p.theme.brand_layout) {
      top = p.theme.header(p, kicker, getTitle());
    } else {
      p.image(solr_logo, margin, 10);
      p.fill(p.theme.foreground);
      p.textSize(30);
      p.text(getTitle(), margin + solr_logo.width + 30, 55);
      p.textSize(16);
      p.text(kicker, margin + solr_logo.width + 30, 85);
      top = 130;
    }

    if (texts.isEmpty()) {
      p.fill(p.theme.color_by_name("muted"));
      p.theme.bodyFont(p, 22);
      p.text("No text to tag: pass strings on the command line.", margin, top + 50);
      super.draw(p, step);
      return;
    }

    String text = texts.get(getCurrentVariationIndex());

    if (error != null) {
      drawSentence(p, text, new JSONArray(), -1, margin, top + 50);
      p.fill(p.theme.error_color);
      p.theme.monoFont(p, 18);
      p.text("Tagging failed: " + error, margin, top + 110, p.width - 2 * margin, 80);
      p.fill(p.theme.color_by_name("muted"));
      p.text("Is Solr running with the \"" + collection + "\" collection?  See bin/install solr.tagger.  r: try again",
          margin, top + 200);
      super.draw(p, step);
      return;
    }

    int focus = step - 1;  // -1: overview
    float sentence_bottom = drawSentence(p, text, tags, focus, margin, top + 50);
    float content_top = sentence_bottom + 40;

    if (tags.isEmpty()) {
      p.fill(p.theme.color_by_name("muted"));
      p.theme.bodyFont(p, 22);
      p.text("No tags: nothing in this text matches a name in \"" + collection + "\".", margin, content_top + 20);
    } else if (focus < 0) {
      drawSummary(p, text, tags, entities, margin, content_top, bottom);
    } else {
      drawCards(p, text, (JSONObject) tags.get(focus), entities, margin, content_top, bottom);
    }

    super.draw(p, step);
  }

  /**
   * The text, wrapped by word, with each tag highlighted. Returns the y below the last line.
   * The focused tag (if any) is filled with the accent; the rest are outlined.
   */
  private float drawSentence(ProcessCene p, String text, JSONArray tags, int focus, float x0, float baseline) {
    p.theme.bodyFont(p, 46);
    float line_h = (p.textAscent() + p.textDescent()) * 1.35f;
    float max_x = p.width - x0;

    // Lay out each character's position so tag spans can be boxed even across wrapped lines
    int n = text.length();
    float[] xs = new float[n + 1];
    float[] ys = new float[n + 1];
    float x = x0, y = baseline;
    int i = 0;
    while (i < n) {
      int word_end = i;
      while (word_end < n && !Character.isWhitespace(text.charAt(word_end))) word_end++;
      while (word_end < n && Character.isWhitespace(text.charAt(word_end))) word_end++;
      String word = text.substring(i, word_end);
      if (x > x0 && x + p.textWidth(word.stripTrailing()) > max_x) {
        x = x0;
        y += line_h;
      }
      for (int c = i; c < word_end; c++) {
        xs[c] = x;
        ys[c] = y;
        x += p.textWidth(text.charAt(c));
      }
      i = word_end;
    }
    xs[n] = x;
    ys[n] = y;

    boolean[] in_focus = new boolean[n];
    boolean[] tagged = new boolean[n];
    float pad = 6;
    float asc = p.textAscent(), desc = p.textDescent();

    p.push();
    for (int t = 0; t < tags.size(); t++) {
      JSONObject tag = (JSONObject) tags.get(t);
      int start = (int) (long) (Long) tag.get("startOffset");
      int end = Math.min(n, (int) (long) (Long) tag.get("endOffset"));
      boolean focused = (t == focus);
      for (int c = start; c < end; c++) {
        tagged[c] = true;
        if (focused) in_focus[c] = true;
      }
      // One box per line the tag spans
      int seg = start;
      while (seg < end) {
        int seg_end = seg;
        while (seg_end < end && ys[seg_end] == ys[seg]) seg_end++;
        float right = (seg_end < n && ys[seg_end] == ys[seg]) ? xs[seg_end] : xs[seg_end - 1] + p.textWidth(text.charAt(seg_end - 1));
        if (focused) {
          p.noStroke();
          p.fill(p.theme.color_by_name("accent"));
        } else {
          p.stroke(p.theme.color_by_name("accent"), focus < 0 ? 255 : 90);
          p.strokeWeight(2);
          p.fill(p.theme.color_by_name("token_fill"), focus < 0 ? 255 : 120);
        }
        p.rect(xs[seg] - pad, ys[seg] - asc - pad / 2, right - xs[seg] + 2 * pad, asc + desc + pad, 8);
        seg = seg_end;
      }
    }
    p.pop();

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    for (int c = 0; c < n; c++) {
      int color;
      if (in_focus[c]) color = p.theme.background;
      else if (tagged[c]) color = (focus < 0) ? p.theme.color_by_name("token_text") : p.theme.foreground;
      else color = (focus < 0) ? p.theme.foreground : p.theme.color_by_name("muted");
      p.fill(color);
      p.text(text.charAt(c), xs[c], ys[c]);
    }
    return y + desc;
  }

  /** Overview: one row per tag, with how many documents it matched and the most notable ones. */
  private void drawSummary(ProcessCene p, String text, JSONArray tags, Map<String, JSONObject> entities,
                           float x0, float y0, float bottom) {
    float col_tag = x0, col_count = x0 + 260, col_names = x0 + 420;
    float row_h = 40;

    p.theme.monoFont(p, 14);
    p.fill(p.theme.color_by_name("muted"));
    p.text("TAG", col_tag, y0);
    p.text("MATCHES", col_count, y0);
    p.text("TOP MATCHES", col_names, y0);
    p.stroke(p.theme.color_by_name("axis"));
    p.line(x0, y0 + 12, p.width - x0, y0 + 12);
    p.noStroke();

    float y = y0 + 12 + row_h;
    for (int t = 0; t < tags.size(); t++) {
      if (y > bottom) {
        p.theme.monoFont(p, 14);
        p.fill(p.theme.color_by_name("muted"));
        p.text("+ " + (tags.size() - t) + " more tags", col_tag, y - row_h / 2);
        break;
      }
      JSONObject tag = (JSONObject) tags.get(t);
      List<JSONObject> docs = matches(tag, entities);
      String tagged = text.substring((int) (long) (Long) tag.get("startOffset"),
          Math.min(text.length(), (int) (long) (Long) tag.get("endOffset")));

      p.theme.bodyFont(p, 24);
      p.fill(p.theme.color_by_name("accent"));
      p.text(fit(p, tagged, col_count - col_tag - 20), col_tag, y);

      p.fill(p.theme.foreground);
      p.text(String.valueOf(docs.size()), col_count, y);

      p.theme.bodyFont(p, 20);
      StringBuilder names = new StringBuilder();
      for (JSONObject doc : docs) {
        if (names.length() > 0) names.append("   ·   ");
        names.append(docName(doc));
        Object cc = doc.get("countrycode");
        if (cc != null) names.append(" (").append(display(cc)).append(")");
      }
      p.fill(p.theme.foreground);
      p.text(fit(p, names.toString(), p.width - x0 - col_names), col_names, y);

      y += row_h;
    }
  }

  /** One tag in focus: a card per matching document, in a grid. */
  private void drawCards(ProcessCene p, String text, JSONObject tag, Map<String, JSONObject> entities,
                         float x0, float y0, float bottom) {
    List<JSONObject> docs = matches(tag, entities);
    String tagged = text.substring((int) (long) (Long) tag.get("startOffset"),
        Math.min(text.length(), (int) (long) (Long) tag.get("endOffset")));

    p.theme.monoFont(p, 14);
    p.fill(p.theme.color_by_name("muted"));
    p.text(("\"" + tagged + "\"  matched " + docs.size() + (docs.size() == 1 ? " document" : " documents")
        + "  ·  offsets " + tag.get("startOffset") + "–" + tag.get("endOffset")).toUpperCase(), x0, y0);

    float gap = 20;
    float area_w = p.width - 2 * x0;
    int cols = Math.max(1, Math.min(docs.size(), (int) ((area_w + gap) / (330 + gap))));
    float card_w = (area_w - (cols - 1) * gap) / cols;
    float card_h = 200;
    float line_h = 22;
    float grid_top = y0 + 24;
    int rows = Math.max(1, (int) ((bottom - grid_top + gap) / (card_h + gap)));
    int capacity = cols * rows;
    int shown = docs.size() <= capacity ? docs.size() : capacity - 1;  // leave a slot for "+N more"

    for (int i = 0; i < shown; i++) {
      JSONObject doc = docs.get(i);
      float cx = x0 + (i % cols) * (card_w + gap);
      float cy = grid_top + (i / cols) * (card_h + gap);
      int type_color = typeColor(p, doc);

      p.noStroke();
      p.fill(p.theme.color_by_name("token_fill"));
      p.rect(cx, cy, card_w, card_h, 10);
      p.fill(type_color);
      p.rect(cx, cy, 6, card_h, 10, 0, 0, 10);

      float tx = cx + 22, tw = card_w - 40;
      p.theme.bodyFont(p, 26);
      p.fill(p.theme.color_by_name("token_text"));
      p.text(fit(p, docName(doc), tw), tx, cy + 38);

      p.theme.monoFont(p, 13);
      p.fill(type_color);
      Object type = unwrap(doc.get("type"));
      p.text(fit(p, "id " + doc.get("id") + (type != null ? "  ·  " + type : ""), tw), tx, cy + 62);

      // Preferred fields first, then the rest, as many as fit
      Set<String> fields = new LinkedHashSet<>();
      for (String f : PREFERRED_FIELDS) if (doc.containsKey(f)) fields.add(f);
      for (Object f : doc.keySet()) if (!HIDDEN_FIELDS.contains(f)) fields.add((String) f);

      float ly = cy + 92;
      p.theme.monoFont(p, 14);
      for (String f : fields) {
        if (ly > cy + card_h - 12) break;
        p.fill(p.theme.color_by_name("muted"));
        p.text(f, tx, ly);
        p.fill(p.theme.color_by_name("token_text"));
        p.text(fit(p, display(doc.get(f)), tw - 120), tx + 120, ly);
        ly += line_h;
      }
    }

    if (shown < docs.size()) {
      float cx = x0 + (shown % cols) * (card_w + gap);
      float cy = grid_top + (shown / cols) * (card_h + gap);
      p.stroke(p.theme.color_by_name("axis"));
      p.noFill();
      p.rect(cx, cy, card_w, card_h, 10);
      p.noStroke();
      p.theme.bodyFont(p, 26);
      p.fill(p.theme.color_by_name("muted"));
      p.textAlign(PApplet.CENTER, PApplet.CENTER);
      p.text("+ " + (docs.size() - shown) + " more", cx + card_w / 2, cy + card_h / 2);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    }
  }

  @Override
  public int getNumberOfSteps() {
    // Before init() runs there are no responses yet
    if (tagger_responses.isEmpty()) return 0;
    return tags(response()).size();
  }

  @Override
  public int getNumberOfVariations() {
    return texts.size();
  }
}
