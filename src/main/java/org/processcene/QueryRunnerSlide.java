package org.processcene;

import org.bson.Document;
import org.processcene.mongodb.search.MongoDBSearchRequest;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.core.SearchEngineAdapter;
import org.processcene.core.SearchResponse;
import org.processcene.mongodb.search.MongoDarkTheme;

public class QueryRunnerSlide extends BaseSlide {
  private final SearchEngineAdapter engine;
  private final String[] queries;

  public QueryRunnerSlide(String title, SearchEngineAdapter engine, String[] queries) {
    super(title);
    this.engine = engine;
    this.queries = queries;
  }

  // Branded mode: one query every CYCLE_MS (not every frame), with the last result per query remembered
  private static final int CYCLE_MS = 1500;
  private final java.util.Map<Integer, SearchResponse> last = new java.util.HashMap<>();
  private int shown_query = -1;

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p);
      super.draw(p, step);
      return;
    }
    int query_index = p.frameCount % queries.length;

    String query_string = queries[query_index];
    Document operator = new Document("text",
        new Document("query", query_string)
            .append("path", new Document("wildcard", "*")));
    MongoDBSearchRequest asr = new MongoDBSearchRequest(operator.toJson(), query_string, operator);
    SearchResponse response = engine.search(asr);

    p.text(query_string, 50, 50);
    p.text(response.documents.size() + " found in " + response.query_time + "ms", 50, 100);

    super.draw(p, step);
  }

  private SearchResponse run(String query_string) {
    Document operator = new Document("text",
        new Document("query", query_string)
            .append("path", new Document("wildcard", "*")));
    return engine.search(new MongoDBSearchRequest(operator.toJson(), query_string, operator));
  }

  /** Branded: the current query as a headline with result/latency chips, plus every query's last run below. */
  private void drawBranded(ProcessCene p) {
    int q = (p.millis() / CYCLE_MS) % queries.length;
    if (q != shown_query) {
      shown_query = q;
      last.put(q, run(queries[q]));
    }
    float left = p.theme.margin;
    float y = p.theme.header(p, "Live $search  ·  text over * (wildcard path)", title);

    SearchResponse r = last.get(q);
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("muted"));
    p.text("QUERY", left, y + 10);
    p.theme.bodyFont(p, 48);
    p.fill(p.theme.foreground);
    p.text("\u201c" + queries[q] + "\u201d", left, y + 74);
    if (p.theme instanceof MongoDarkTheme) {
      MongoDarkTheme t = (MongoDarkTheme) p.theme;
      if (r.error != null) {
        t.chip(p, "ERROR", left + 600, y + 96, MongoDarkTheme.RED);
      } else {
        float x = t.chip(p, r.query_time + " ms", left + 600, y + 96, MongoDarkTheme.LIME);
        t.chip(p, r.documents.size() + " RESULTS", x - 10, y + 96, MongoDarkTheme.GREEN);
      }
    }

    y += 190;
    p.theme.monoFont(p, 14);
    p.fill(p.theme.color_by_name("muted"));
    p.text("ALL QUERIES  ·  NEXT EVERY " + (CYCLE_MS / 1000f) + "s", left, y);
    y += 36;
    for (int i = 0; i < queries.length; i++) {
      SearchResponse ri = last.get(i);
      boolean current = (i == q);
      p.theme.monoFont(p, 20);
      p.fill(current ? p.theme.color_by_name("accent") : p.theme.foreground);
      p.text((current ? "\u25b8 " : "  ") + queries[i], left, y);
      p.fill(p.theme.color_by_name("muted"));
      String stats = (ri == null) ? "\u2014" : (ri.error != null ? "error" : ri.documents.size() + " results  ·  " + ri.query_time + " ms");
      p.text(stats, left + 520, y);
      y += 38;
    }
  }
}
