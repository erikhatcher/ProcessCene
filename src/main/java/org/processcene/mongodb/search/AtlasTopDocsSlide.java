package org.processcene.mongodb.search;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.core.ResponseDocument;
import org.processcene.core.SearchEngineAdapter;
import org.processcene.core.SearchRequest;
import org.processcene.core.SearchResponse;
import processing.core.PApplet;
import processing.core.PFont;
import processing.event.KeyEvent;
import processing.event.MouseEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.processcene.mongodb.search.MongoDarkTheme.*;

/**
 * Top docs, as a galaxy: every document in the collection is a star. Each step runs one $search
 * variation; its top hits light up, fly out of the galaxy along glowing arcs and dock as ranked
 * cards whose bars show score relative to #1. The arcs stay as faint "constellation lines" back
 * to where each hit lives. Click a card (or its star) for Atlas scoreDetails.
 *
 * Searches run off the draw thread and are prefetched at startup, so stepping is instant and
 * the window never stalls on a slow query.
 */
public class AtlasTopDocsSlide extends BaseSlide {
  // layout (window is 1500x820)
  private static final float X0 = 60, CARD_Y0 = 178, CARD_W = 620, CARD_H = 50, CARD_GAP = 8;
  private static final float GX = 1110, GY = 368, GRX = 330, GRY = 205;
  private static final float QX = 708, QY = 598, QW = 742, QH = 150;
  private static final int MAX_CARDS = 10;

  // animation timing (ms after results arrive)
  private static final float LAUNCH = 350, STAGGER = 110, FLIGHT = 800;

  private final SearchEngineAdapter engine;
  private final List<SearchRequest> requests;
  private final String query_text;
  private final String collection_label;

  private final Map<Integer, SearchResponse> results = new ConcurrentHashMap<>();
  private final Set<Integer> in_flight = ConcurrentHashMap.newKeySet();

  private Galaxy galaxy;
  private int doc_count;
  private int shown_step = -1;
  private int anim_start = -1;
  private int explain_rank = -1;

  public AtlasTopDocsSlide(String title, SearchEngineAdapter engine, List<SearchRequest> requests,
                           String query_text, String collection_label) {
    super(title);
    this.engine = engine;
    this.requests = requests;
    this.query_text = query_text;
    this.collection_label = collection_label;
  }

  @Override
  public int getNumberOfSteps() {
    return requests.size();
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    doc_count = engine.getDocuments().size();
    galaxy = new Galaxy(p, doc_count, GX, GY, GRX, GRY, 42);

    Thread prefetch = new Thread(() -> {
      for (int i = 0; i < requests.size(); i++) fetch(i);
    }, "prefetch-" + title);
    prefetch.setDaemon(true);
    prefetch.start();
  }

  private void fetch(int i) {
    if (results.containsKey(i) || !in_flight.add(i)) return;
    SearchResponse r;
    try {
      r = engine.search(requests.get(i));
    } catch (Exception e) {
      r = new SearchResponse();
      r.error = e.toString();
    }
    results.put(i, r);
    in_flight.remove(i);
  }

  private void fetchAsync(int i) {
    if (results.containsKey(i) || in_flight.contains(i)) return;
    Thread t = new Thread(() -> fetch(i), "fetch-" + i);
    t.setDaemon(true);
    t.start();
  }

  // ---------------------------------------------------------------- draw

  @Override
  public boolean drawsOwnFooter() {
    return true;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    super.draw(p, step);
    MongoDarkTheme t = (MongoDarkTheme) p.theme;
    int now = p.millis();

    if (step != shown_step) {
      shown_step = step;
      anim_start = -1;
      explain_rank = -1;
    }

    SearchResponse resp = null;
    if (step > 0) {
      resp = results.get(step - 1);
      if (resp == null) fetchAsync(step - 1);
      else if (anim_start < 0) anim_start = now;
    }
    float t_ms = (anim_start < 0) ? 0 : now - anim_start;

    // the haystack
    galaxy.draw(p);
    galaxy.twinkle(p, step == 0 ? 120 : 40);
    if (step > 0) {
      galaxy.dim(p, resp == null ? 70 : 170 * easeOutCubic(t_ms / 600f));
      drawScanRing(p, resp == null ? (now % 1400) / 1400f : t_ms / 900f);
    }

    drawHeader(p, t, step, resp);

    if (step == 0) {
      drawIntro(p, t);
    } else if (resp == null) {
      drawSearching(p, now);
    } else if (resp.documents.isEmpty()) {
      if (resp.error != null) drawError(p, t, resp.error);
      else drawZeroHits(p, t);
    } else {
      drawResults(p, t, resp, t_ms);
    }

    drawQueryPanel(p, t, step, t_ms);
    drawProgress(p, t, step);
    t.footer(p);

    if (resp != null && explain_rank >= 0 && explain_rank < resp.documents.size()) {
      drawExplain(p, t, resp.documents.get(explain_rank), explain_rank);
    }

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  private void drawHeader(ProcessCene p, MongoDarkTheme t, int step, SearchResponse resp) {
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    p.textFont(t.mono, 14);
    p.fill(MUTED);
    p.text(String.format("TOP DOCS  ·  %s  ·  %,d DOCS", collection_label.toUpperCase(), doc_count), X0, 52);

    p.textFont(t.headline, 66);
    p.fill(GREEN);
    p.text("“" + query_text.toUpperCase() + "”", X0 - 4, 114);

    if (step > 0) {
      drawRichLabel(p, t, requests.get(step - 1).getLabel(), X0, 150, 1100);
    } else {
      p.textFont(t.body, 21);
      p.fill(MUTED);
      p.text(requests.size() + " ways to ask the same question. Same data, different rankings.", X0, 150);
    }

    // chips, right-aligned
    float right = 1440;
    if (step > 0) {
      if (resp == null) {
        float pulse = 0.5f + 0.5f * PApplet.sin(p.millis() / 150f);
        p.pushStyle();
        t.chip(p, "SEARCHING…", right, 36, p.lerpColor(GREEN_D, GREEN, pulse));
        p.popStyle();
      } else if (resp.error == null || !resp.documents.isEmpty()) {
        float x = t.chip(p, resp.documents.size() + " RESULTS", right, 36, GREEN);
        t.chip(p, resp.query_time + " ms", x - 10, 36, LIME);
      } else {
        t.chip(p, "ERROR", right, 36, RED);
      }
    }
  }

  /** Label text with `backticked` operator names rendered as green code. */
  private void drawRichLabel(PApplet p, MongoDarkTheme t, String label, float x, float y, float max_w) {
    if (label == null) return;
    String[] parts = label.split("`", -1);
    float limit = x + max_w;
    for (int i = 0; i < parts.length && x < limit; i++) {
      String s = parts[i];
      if (s.isEmpty()) continue;
      boolean code = (i % 2 == 1);
      if (code) {
        p.textFont(t.mono, 20);
        p.fill(GREEN);
      } else {
        p.textFont(t.body, 21);
        p.fill(WHITE);
      }
      String fitted = fit(p, s, limit - x);
      p.text(fitted, x, y);
      x += p.textWidth(fitted);
    }
  }

  private void drawScanRing(PApplet p, float u) {
    if (u <= 0 || u >= 1) return;
    float e = easeOutCubic(u);
    float rx = 2 * GRX * 1.08f * e, ry = 2 * GRY * 1.08f * e;
    p.noFill();
    p.stroke(GREEN, 200 * (1 - u));
    p.strokeWeight(2);
    p.ellipse(GX, GY, rx, ry);
    p.stroke(GREEN, 70 * (1 - u));
    p.strokeWeight(8);
    p.ellipse(GX, GY, rx, ry);
    p.noStroke();
  }

  private float cardY(int i) {
    return CARD_Y0 + i * (CARD_H + CARD_GAP);
  }

  private int cardAt(float mx, float my, int n) {
    if (mx < X0 || mx > X0 + CARD_W || my < CARD_Y0) return -1;
    int i = (int) ((my - CARD_Y0) / (CARD_H + CARD_GAP));
    if (i >= n || i >= MAX_CARDS) return -1;
    return (my - cardY(i) <= CARD_H) ? i : -1;
  }

  private void drawIntro(ProcessCene p, MongoDarkTheme t) {
    int n = Math.min(requests.size(), MAX_CARDS);
    for (int i = 0; i < n; i++) {
      float y = cardY(i);
      p.noFill();
      p.stroke(LINE);
      p.strokeWeight(1.5f);
      p.rect(X0, y, CARD_W, CARD_H, 8);
      p.noStroke();

      p.textFont(t.headline, 30);
      p.fill(GREEN_D);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.text(String.valueOf(i + 1), X0 + 18, y + 36);

      drawRichLabel(p, t, requests.get(i).getLabel(), X0 + 58, y + 32, CARD_W - 76);
    }
    if (requests.size() > MAX_CARDS) {
      p.textFont(t.body, 18);
      p.fill(MUTED);
      p.text("+ " + (requests.size() - MAX_CARDS) + " more", X0, cardY(MAX_CARDS) + 20);
    }
  }

  private void drawSearching(ProcessCene p, int now) {
    for (int i = 0; i < MAX_CARDS; i++) {
      float phase = ((now / 900f) - i * 0.08f) % 1f;
      float a = 25 + 35 * (0.5f + 0.5f * PApplet.sin(phase * PApplet.TWO_PI));
      p.noStroke();
      p.fill(PANEL2, 255);
      p.rect(X0, cardY(i), CARD_W, CARD_H, 8);
      p.fill(LINE2, a * 2);
      p.rect(X0 + 58, cardY(i) + 16, 220 + (i * 37) % 160, 10, 5);
    }
  }

  private void drawZeroHits(ProcessCene p, MongoDarkTheme t) {
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.textFont(t.headline, 170);
    p.fill(AMBER);
    p.text("0 HITS", X0 - 6, 370);
    p.textFont(t.body, 26);
    p.fill(WHITE);
    p.text("Not one movie matched this operator.", X0, 430);
    p.textFont(t.body, 20);
    p.fill(MUTED);
    p.text("The galaxy stays dark. Press space for the next variation.", X0, 468);
  }

  private void drawError(ProcessCene p, MongoDarkTheme t, String error) {
    p.noFill();
    p.stroke(RED);
    p.strokeWeight(2);
    p.rect(X0, CARD_Y0, CARD_W, 240, 10);
    p.noStroke();
    p.textFont(t.mono, 14);
    p.fill(RED);
    p.text("ERROR", X0 + 20, CARD_Y0 + 32);
    p.fill(WHITE);
    p.text(error, X0 + 20, CARD_Y0 + 50, CARD_W - 40, 180);
  }

  private void drawResults(ProcessCene p, MongoDarkTheme t, SearchResponse resp, float t_ms) {
    List<ResponseDocument> hits = resp.documents;
    int n = Math.min(hits.size(), MAX_CARDS);
    float max = resp.max_score > 0 ? resp.max_score : 1f;
    int hovered = cardAt(p.mouseX, p.mouseY, n);
    p.cursor(hovered >= 0 ? PApplet.HAND : PApplet.ARROW);

    for (int i = 0; i < n; i++) {
      ResponseDocument rd = hits.get(i);
      int star = rd.id - 1;
      if (star < 0 || star >= galaxy.size()) continue;

      float sx = galaxy.x(star), sy = galaxy.y(star);
      float tx = X0 + CARD_W + 4, ty = cardY(i) + CARD_H / 2f;
      float c1x = sx - 40, c1y = sy - 170;
      float c2x = tx + 200, c2y = ty;

      float start = LAUNCH + i * STAGGER;
      float u = clamp((t_ms - start) / FLIGHT);
      float e = easeInOutCubic(u);
      boolean focus = (i == hovered || i == explain_rank);

      // the hit's home star, lit
      if (t_ms > start - 250) {
        float glow = clamp((t_ms - start + 250) / 250f);
        p.noStroke();
        p.fill(GREEN, 40 * glow);
        p.ellipse(sx, sy, 22, 22);
        p.fill(i == 0 ? LIME : GREEN, 255 * glow);
        p.ellipse(sx, sy, 6, 6);
        if (focus) {
          p.noFill();
          p.stroke(LIME);
          p.strokeWeight(1.5f);
          p.ellipse(sx, sy, 26, 26);
          p.noStroke();
        }
      }

      if (u > 0 && u < 1) {
        // comet tail
        float e0 = Math.max(0, e - 0.35f);
        int segs = 26;
        p.strokeWeight(2.2f);
        for (int k = 0; k < segs; k++) {
          float a = e0 + (e - e0) * k / segs;
          float b = e0 + (e - e0) * (k + 1) / segs;
          p.stroke(GREEN, 255f * (k + 1) / segs);
          p.line(p.bezierPoint(sx, c1x, c2x, tx, a), p.bezierPoint(sy, c1y, c2y, ty, a),
              p.bezierPoint(sx, c1x, c2x, tx, b), p.bezierPoint(sy, c1y, c2y, ty, b));
        }
        p.noStroke();
        float hx = p.bezierPoint(sx, c1x, c2x, tx, e), hy = p.bezierPoint(sy, c1y, c2y, ty, e);
        p.fill(GREEN, 40);
        p.ellipse(hx, hy, 26, 26);
        p.fill(GREEN, 110);
        p.ellipse(hx, hy, 12, 12);
        p.fill(WHITE);
        p.ellipse(hx, hy, 5, 5);
      } else if (u >= 1) {
        // constellation line back to where the hit lives
        p.noFill();
        p.stroke(focus ? LIME : GREEN, focus ? 200 : 34);
        p.strokeWeight(focus ? 1.8f : 1.1f);
        p.bezier(sx, sy, c1x, c1y, c2x, c2y, tx, ty);
        p.noStroke();
      }

      float arrive = start + FLIGHT;
      float ca = clamp((t_ms - arrive + 120) / 280f);
      if (ca > 0) drawCard(p, t, i, rd, max, ca, t_ms - arrive, focus);
    }
  }

  private void drawCard(ProcessCene p, MongoDarkTheme t, int i, ResponseDocument rd, float max,
                        float appear, float since, boolean focus) {
    float x = X0 + 30 * (1 - easeOutCubic(appear));
    float y = cardY(i);
    float a = 255 * appear;

    p.fill(focus ? PANEL2 : PANEL, a);
    p.stroke(i == 0 ? GREEN : (focus ? LIME : LINE), a);
    p.strokeWeight(i == 0 || focus ? 2 : 1.5f);
    p.rect(x, y, CARD_W, CARD_H, 8);
    p.noStroke();

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.textFont(t.headline, i == 0 ? 36 : 32);
    p.fill(i == 0 ? GREEN : GREEN_D, a);
    p.text(String.valueOf(i + 1), x + 18, y + 37);

    Object title_obj = rd.fields.get("title");
    String title = title_obj == null ? ("#" + rd.id) : title_obj.toString();
    p.textFont(t.body, 19);
    p.fill(WHITE, a);
    p.text(fit(p, title, CARD_W - 190), x + 58, y + 23);

    // score bar, relative to #1
    float bar_x = x + 58, bar_y = y + 32, bar_w = CARD_W - 190;
    float grow = easeOutCubic(since / 650f);
    p.fill(LINE, a);
    p.rect(bar_x, bar_y, bar_w, 7, 4);
    p.fill(i == 0 ? GREEN : GREEN_D, a);
    p.rect(bar_x, bar_y, Math.max(4, bar_w * (rd.score / max) * grow), 7, 4);

    p.textFont(t.mono, 17);
    p.fill(i == 0 ? LIME : WHITE, a);
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    p.text(String.format("%.3f", rd.score * grow), x + CARD_W - 18, y + 32);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  // ---------------------------------------------------------------- $search panel

  // $search operators (and compound clauses), coloured apart from their options
  private static final Set<String> OPERATORS = Set.of(
      "autocomplete", "compound", "embeddedDocument", "equals", "exists", "geoShape", "geoWithin",
      "hasAncestor", "hasRoot", "in", "knnBeta", "moreLikeThis", "near", "phrase", "queryString",
      "range", "regex", "span", "text", "vectorSearch", "wildcard",
      "must", "mustNot", "should", "filter");

  private static final int OP = GREEN, KEY = BLUE, STR = LIME, NUM = AMBER, LIT = PURPLE, PUNCT = MUTED;

  // inside a string: field prefixes (title:), boosts (^3.0) and quoted phrases
  private static final java.util.regex.Pattern IN_STRING =
      java.util.regex.Pattern.compile("([A-Za-z_][\\w.]*):|(\\^[\\d.]+)|(\")");

  // the code shrinks (largest size first) until the query fits the panel's max height
  private static final float CODE_MIN_SIZE = 10, PANEL_HEAD = 46, PANEL_PAD = 14;
  private static final float PANEL_BOTTOM = QY + QH;
  // resting panel vs. focused (hovered, clicked or 'q'): bigger, bolder, glowing, slide dimmed behind
  private static final float REST_MAX_SIZE = 14, REST_MAX_H = 224;
  private static final float FOCUS_X = 560, FOCUS_W = 890, FOCUS_MAX_SIZE = 20, FOCUS_MAX_H = 540;
  private static final boolean HOVER_ENABLED = System.getenv("PROCESSCENE_TOUR") == null;

  private PFont code_font;          // bold Source Code Pro, used while the panel is focused
  private float focus = 0;          // 0 = resting, 1 = focused; eased toward the target each frame
  private boolean focus_pinned = false;
  private final float[] panel_rect = {QX, QY, QW, QH};

  private PFont codeFont(MongoDarkTheme t) {
    if (code_font == null) {
      try {
        java.awt.Font base = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT,
            new java.io.File(ProcessCene.getFilePathFromResources("fonts/SourceCodePro.ttf")));
        code_font = new PFont(base.deriveFont(java.awt.Font.BOLD, 28f), true);
      } catch (Exception e) {
        code_font = t.mono;
      }
    }
    return code_font;
  }

  private boolean overPanel(float x, float y) {
    return x >= panel_rect[0] && x <= panel_rect[0] + panel_rect[2]
        && y >= panel_rect[1] && y <= panel_rect[1] + panel_rect[3];
  }

  @Override
  public void keyTyped(KeyEvent event) {
    if (event.getKey() == 'q') focus_pinned = !focus_pinned;
  }

  /** One coloured run of code. */
  private static final class Span {
    final String text; final int color;
    Span(String text, int color) { this.text = text; this.color = color; }
  }

  private static int width(List<Span> spans) {
    int n = 0;
    for (Span s : spans) n += s.text.length();
    return n;
  }

  /** The request pretty-printed mongosh-style, wrapped to `cols`, cached per step and width. */
  private final Map<String, List<List<Span>>> code_cache = new ConcurrentHashMap<>();

  private List<List<Span>> code_for(SearchRequest r, int step, int cols) {
    return code_cache.computeIfAbsent(step + "/" + cols, k -> {
      List<List<Span>> lines = new ArrayList<>();
      if (r instanceof MongoDBSearchRequest) {
        // the operator's own { } are left out: the panel header already reads { $search: … }
        List<Map.Entry<String, Object>> entries =
            new ArrayList<>(((MongoDBSearchRequest) r).search_operator.entrySet());
        for (int i = 0; i < entries.size(); i++) {
          emit(entries.get(i).getValue(), 0, keySpans(entries.get(i).getKey()),
              i < entries.size() - 1 ? "," : "", cols, lines);
        }
      } else {
        List<Span> one = new ArrayList<>();
        one.add(new Span(r.toString().replaceAll("\\s+", " "), WHITE));
        wrap(one, 0, cols, lines);
      }
      return lines;
    });
  }

  /** Emit `prefix value suffix` at `indent`: on one line if it fits, else one entry per line. */
  private void emit(Object value, int indent, List<Span> prefix, String suffix, int cols, List<List<Span>> out) {
    List<Span> line = new ArrayList<>(prefix);
    line.addAll(inline(value));
    if (!suffix.isEmpty()) line.add(new Span(suffix, PUNCT));
    if (indent * 2 + width(line) <= cols || !(value instanceof Map || value instanceof List)) {
      wrap(line, indent, cols, out);
      return;
    }

    if (value instanceof Map && ((Map<?, ?>) value).size() == 1) {
      // { phrase: { ... } } -> "{ phrase: {" ... "} }": one level of nesting, not two lines of braces
      Map.Entry<?, ?> only = ((Map<?, ?>) value).entrySet().iterator().next();
      if (only.getValue() instanceof Map || only.getValue() instanceof List) {
        List<Span> p2 = new ArrayList<>(prefix);
        p2.add(new Span("{ ", PUNCT));
        p2.addAll(keySpans(String.valueOf(only.getKey())));
        emit(only.getValue(), indent, p2, " }" + suffix, cols, out);
        return;
      }
    }

    boolean is_map = value instanceof Map;
    List<Span> open = new ArrayList<>(prefix);
    open.add(new Span(is_map ? "{" : "[", PUNCT));
    out.add(indented(indent, open));

    if (is_map) {
      List<? extends Map.Entry<?, ?>> entries = new ArrayList<>(((Map<?, ?>) value).entrySet());
      for (int i = 0; i < entries.size(); i++) {
        List<Span> key = keySpans(String.valueOf(entries.get(i).getKey()));
        emit(entries.get(i).getValue(), indent + 1, key, i < entries.size() - 1 ? "," : "", cols, out);
      }
    } else {
      List<?> items = (List<?>) value;
      for (int i = 0; i < items.size(); i++) {
        emit(items.get(i), indent + 1, new ArrayList<>(), i < items.size() - 1 ? "," : "", cols, out);
      }
    }

    List<Span> close = new ArrayList<>();
    close.add(new Span((is_map ? "}" : "]") + suffix, PUNCT));
    out.add(indented(indent, close));
  }

  private List<Span> keySpans(String key) {
    List<Span> spans = new ArrayList<>();
    boolean plain = key.matches("[A-Za-z_$][\\w$]*");
    spans.add(new Span(plain ? key : "'" + key + "'", OPERATORS.contains(key) ? OP : KEY));
    spans.add(new Span(": ", PUNCT));
    return spans;
  }

  /** A value on one line, mongosh-style: unquoted keys, single-quoted strings. */
  private List<Span> inline(Object v) {
    List<Span> spans = new ArrayList<>();
    if (v instanceof Map) {
      Map<?, ?> m = (Map<?, ?>) v;
      if (m.isEmpty()) { spans.add(new Span("{}", PUNCT)); return spans; }
      spans.add(new Span("{ ", PUNCT));
      int i = 0;
      for (Map.Entry<?, ?> e : m.entrySet()) {
        if (i++ > 0) spans.add(new Span(", ", PUNCT));
        spans.addAll(keySpans(String.valueOf(e.getKey())));
        spans.addAll(inline(e.getValue()));
      }
      spans.add(new Span(" }", PUNCT));
    } else if (v instanceof List) {
      spans.add(new Span("[", PUNCT));
      int i = 0;
      for (Object o : (List<?>) v) {
        if (i++ > 0) spans.add(new Span(", ", PUNCT));
        spans.addAll(inline(o));
      }
      spans.add(new Span("]", PUNCT));
    } else if (v instanceof String) {
      spans.addAll(stringSpans((String) v));
    } else if (v instanceof Number) {
      String n = v.toString();
      if (n.endsWith(".0")) n = n.substring(0, n.length() - 2);  // 3.0 -> 3, as mongosh shows it
      spans.add(new Span(n, NUM));
    } else if (v instanceof Boolean || v == null) {
      spans.add(new Span(String.valueOf(v), LIT));
    } else if (v instanceof org.bson.types.ObjectId) {
      spans.add(new Span("ObjectId(", LIT));
      spans.add(new Span("'" + v + "'", STR));
      spans.add(new Span(")", LIT));
    } else {
      spans.add(new Span(String.valueOf(v), WHITE));
    }
    return spans;
  }

  /** 'string', with query syntax inside it (field:, ^boost, "phrase" quotes) picked out. */
  private List<Span> stringSpans(String s) {
    List<Span> spans = new ArrayList<>();
    spans.add(new Span("'", STR));
    s = s.replace("\\", "\\\\").replace("'", "\\'");
    java.util.regex.Matcher m = IN_STRING.matcher(s);
    int at = 0;
    while (m.find()) {
      if (m.start() > at) spans.add(new Span(s.substring(at, m.start()), STR));
      if (m.group(1) != null) {
        spans.add(new Span(m.group(1), KEY));
        spans.add(new Span(":", PUNCT));
      } else if (m.group(2) != null) {
        spans.add(new Span(m.group(2), NUM));
      } else {
        spans.add(new Span("\"", PUNCT));
      }
      at = m.end();
    }
    if (at < s.length()) spans.add(new Span(s.substring(at), STR));
    spans.add(new Span("'", STR));
    return spans;
  }

  private List<Span> indented(int indent, List<Span> spans) {
    List<Span> line = new ArrayList<>();
    if (indent > 0) line.add(new Span("  ".repeat(indent), PUNCT));
    line.addAll(spans);
    return line;
  }

  /** Word-wrap one logical line; continuation lines get one extra level of indent. */
  private void wrap(List<Span> spans, int indent, int cols, List<List<Span>> out) {
    List<Span> line = new ArrayList<>();
    int used = indent * 2;
    int cont_indent = indent + 1;
    for (Span s : spans) {
      String rest = s.text;
      while (!rest.isEmpty()) {
        int room = cols - used;
        if (rest.length() <= room) {
          line.add(new Span(rest, s.color));
          used += rest.length();
          break;
        }
        // break at the last space that fits; mid-word only if a word is longer than a whole line
        int cut = rest.lastIndexOf(' ', room);
        if (cut <= 0) {
          if (used > cont_indent * 2) cut = 0; else cut = Math.max(1, room);
        } else {
          cut++;  // keep the space at the end of this line
        }
        if (cut > 0) line.add(new Span(rest.substring(0, cut), s.color));
        rest = rest.substring(cut);
        out.add(indented(indent, line));
        indent = cont_indent;
        line = new ArrayList<>();
        used = indent * 2;
      }
    }
    if (!line.isEmpty()) out.add(indented(indent, line));
  }

  private void drawQueryPanel(ProcessCene p, MongoDarkTheme t, int step, float t_ms) {
    boolean hover = HOVER_ENABLED && step > 0 && overPanel(p.mouseX, p.mouseY);
    float target = (focus_pinned || hover) ? 1 : 0;
    focus += (target - focus) * 0.28f;
    if (Math.abs(target - focus) < 0.01f) focus = target;
    float e = easeOutCubic(focus);

    float px = PApplet.lerp(QX, FOCUS_X, e), pw = PApplet.lerp(QW, FOCUS_W, e);
    float max_size = PApplet.lerp(REST_MAX_SIZE, FOCUS_MAX_SIZE, e);
    float max_h = PApplet.lerp(REST_MAX_H, FOCUS_MAX_H, e);
    PFont font = e > 0.5f ? codeFont(t) : t.mono;   // bold only while focused

    // the largest code size (in half points) at which the whole query fits
    float size = max_size, lh = 0, cw = 0;
    int max_lines = 0;
    List<List<Span>> lines = null;
    for (float sz = Math.round(max_size * 2) / 2f; sz >= CODE_MIN_SIZE; sz -= 0.5f) {
      size = sz;
      lh = Math.round(sz * 1.36f);
      p.textFont(font, sz);
      cw = p.textWidth("M");
      max_lines = (int) ((max_h - PANEL_HEAD - PANEL_PAD) / lh);
      if (step == 0) break;
      int cols = Math.max(20, (int) ((pw - 36) / cw));
      lines = code_for(requests.get(step - 1), step, cols);
      if (lines.size() <= max_lines) break;
    }

    int n_lines = lines == null ? 2 : Math.max(2, Math.min(max_lines, lines.size()));
    float h = Math.max(QH, PANEL_HEAD + n_lines * lh + PANEL_PAD);
    float top = PANEL_BOTTOM - h;
    panel_rect[0] = px; panel_rect[1] = top; panel_rect[2] = pw; panel_rect[3] = h;

    // focused: dim everything behind the panel, then a Spring Green glow around it
    if (e > 0) {
      p.noStroke();
      p.fill(BG, 175 * e);
      p.rect(0, 0, p.width, p.height);
      p.noFill();
      for (int k = 4; k >= 1; k--) {
        p.stroke(GREEN, 22 * e);
        p.strokeWeight(k * 5);
        p.rect(px, top, pw, h, 12);
      }
    }
    p.fill(PANEL, 245);
    p.stroke(p.lerpColor(LINE2, GREEN, 0.35f + 0.65f * e));
    p.strokeWeight(1.5f + e);
    p.rect(px, top, pw, h, 10);
    p.noStroke();

    // header: { $search: …, scoreDetails: true }            then $limit: 10
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.textFont(font, 13 + 2 * e);
    float hx = px + 18;
    for (Span sp : new Span[]{new Span("{ ", PUNCT), new Span("$search", OP), new Span(": …, ", PUNCT),
        new Span("scoreDetails", KEY), new Span(": ", PUNCT), new Span("true", LIT), new Span(" }", PUNCT)}) {
      p.fill(sp.color);
      p.text(sp.text, hx, top + 24);
      hx += p.textWidth(sp.text);
    }
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    p.fill(MUTED);
    p.text(e > 0.5f ? "q / click to unpin" : "then $limit: 10", px + pw - 18, top + 24);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.fill(LINE2);
    p.rect(px + 18, top + 34, pw - 36, 1);

    if (step == 0) {
      p.textFont(t.mono, 15);
      p.fill(MUTED);
      p.text("press space to run variation 1  →", px + 18, top + PANEL_HEAD + 30);
      return;
    }

    int total = 0;
    for (List<Span> l : lines) total += width(l);
    int reveal = (int) Math.min(total, t_ms * 0.45f);
    if (results.get(step - 1) == null) reveal = 0;
    drawCode(p, font, lines, reveal, px + 18, top + PANEL_HEAD + 10, size, cw, lh, max_lines);
  }

  /** Coloured code lines, typed out up to `reveal` chars, with a caret while typing. */
  private void drawCode(PApplet p, PFont font, List<List<Span>> lines, int reveal,
                        float x, float y, float size, float cw, float lh, int max_lines) {
    p.textFont(font, size);
    int shown = Math.min(lines.size(), max_lines);
    int left = reveal;
    for (int li = 0; li < shown; li++) {
      float ly = y + li * lh;
      int col = 0;
      for (Span s : lines.get(li)) {
        if (left <= 0) break;
        String txt = s.text.length() > left ? s.text.substring(0, left) : s.text;
        left -= txt.length();
        p.fill(s.color);
        p.text(txt, x + col * cw, ly);
        col += txt.length();
      }
      if (left <= 0) {
        // still typing: caret where the text stops (unless everything is out)
        boolean done = li == lines.size() - 1 && col == width(lines.get(li));
        if (!done && (p.millis() / 300) % 2 == 0) {
          p.fill(GREEN);
          p.rect(x + col * cw, ly - size + 1, cw, size + 2);
        }
        return;
      }
    }
    if (lines.size() > shown) {
      p.fill(MUTED);
      p.text("  …", x + width(lines.get(shown - 1)) * cw, y + (shown - 1) * lh);
    }
  }

  // ---------------------------------------------------------------- progress + explain

  private void drawProgress(ProcessCene p, MongoDarkTheme t, int step) {
    int n = requests.size();
    float right = 1440, y = p.height - 30;
    for (int k = n; k >= 1; k--) {
      float x = right - (n - k) * 18;
      if (k == step) {
        p.noStroke();
        p.fill(GREEN);
        p.ellipse(x, y, 11, 11);
      } else if (k < step) {
        p.noStroke();
        p.fill(GREEN_D);
        p.ellipse(x, y, 7, 7);
      } else {
        p.noFill();
        p.stroke(LINE2);
        p.strokeWeight(1.5f);
        p.ellipse(x, y, 7, 7);
        p.noStroke();
      }
    }
    p.textFont(t.mono, 12);
    p.fill(MUTED);
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    String label = step == 0 ? "INTRO" : ("VARIATION " + step + " / " + n);
    p.text(label, right - (n - 1) * 18 - 16, y + 4);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  private void drawExplain(ProcessCene p, MongoDarkTheme t, ResponseDocument rd, int rank) {
    float x = 740, y = 160, w = 710, h = 425;
    p.fill(PANEL2, 248);
    p.stroke(GREEN);
    p.strokeWeight(2);
    p.rect(x, y, w, h, 12);
    p.noStroke();

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.textFont(t.mono, 13);
    p.fill(GREEN);
    p.text("SCORE DETAILS", x + 22, y + 30);
    p.fill(MUTED);
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    p.text("click anywhere to close", x + w - 22, y + 30);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    Object title_obj = rd.fields.get("title");
    p.textFont(t.headline, 38);
    p.fill(WHITE);
    p.text(fit(p, "#" + (rank + 1) + "  " + (title_obj == null ? "" : title_obj.toString().toUpperCase()), w - 200), x + 22, y + 72);
    p.textFont(t.mono, 18);
    p.fill(LIME);
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    p.text(String.format("%.4f", rd.score), x + w - 22, y + 72);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    List<String> lines = new ArrayList<>();
    if (rd.explain != null) for (String l : rd.explain.split("\n")) if (!l.isBlank()) lines.add(l);
    if (lines.isEmpty()) lines.add("(no scoreDetails returned)");

    p.textFont(t.mono, 13);
    float lh = 18, ly = y + 106;
    int max_lines = (int) ((h - 124) / lh);
    for (int i = 0; i < lines.size() && i < max_lines; i++) {
      String l = lines.get(i);
      int indent = l.length() - l.stripLeading().length();
      String s = l.strip();
      float lx = x + 22 + indent * 7;
      int comma = s.indexOf(", ");
      if (comma > 0) {
        String value = s.substring(0, comma);
        p.fill(AMBER);
        p.text(value, lx, ly);
        float vx = lx + p.textWidth(value + "  ");
        p.fill(i == 0 ? WHITE : MUTED);
        p.text(fit(p, s.substring(comma + 2), x + w - 22 - vx), vx, ly);
      } else {
        p.fill(WHITE);
        p.text(fit(p, s, x + w - 22 - lx), lx, ly);
      }
      ly += lh;
    }
    if (lines.size() > max_lines) {
      p.fill(MUTED);
      p.text("… " + (lines.size() - max_lines) + " more lines", x + 22, ly);
    }
  }

  @Override
  public void mouseClicked(MouseEvent event) {
    if (shown_step > 0 && overPanel(event.getX(), event.getY())) {
      focus_pinned = !focus_pinned;   // click the query to keep it big; click again (or q) to let go
      return;
    }
    SearchResponse resp = (shown_step > 0) ? results.get(shown_step - 1) : null;
    if (resp == null) {
      explain_rank = -1;
      return;
    }
    int n = Math.min(resp.documents.size(), MAX_CARDS);
    int hit = cardAt(event.getX(), event.getY(), n);

    if (hit < 0) {
      // clicking a lit star works too
      for (int i = 0; i < n; i++) {
        int star = resp.documents.get(i).id - 1;
        if (star < 0 || star >= galaxy.size()) continue;
        if (Math.abs(event.getX() - galaxy.x(star)) < 12 && Math.abs(event.getY() - galaxy.y(star)) < 12) {
          hit = i;
          break;
        }
      }
    }
    explain_rank = (hit >= 0 && hit != explain_rank) ? hit : -1;
  }
}
