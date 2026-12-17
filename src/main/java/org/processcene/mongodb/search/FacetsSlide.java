package org.processcene.mongodb.search;

import com.mongodb.client.AggregateIterable;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.util.List;

// TODO: make FacetsSlide generic.
//  - Adapter: take a SearchEngineAdapter (MongoDB, Solr, Lucene) instead of MongoDBSearchAdapter and a raw
//    aggregation pipeline; facets would come back in SearchResponse in an engine-neutral shape.
//  - Facet fields/types: draw whatever facets the response holds (string/terms, number and date ranges),
//    instead of the hard-coded "year_facet" and "genre_facet" names and the movie-specific "MOVIES" count chip.
public class FacetsSlide extends BaseSlide {
  private final List<Bson> facet_aggregation;
  private final MongoDBSearchAdapter mdb;
  private Document response = null;
  private long query_time = -1;
  private String error = "no response";

  public FacetsSlide(String title, MongoDBSearchAdapter mdb, List<Bson> facet_aggregation) {
    super(title);

    this.facet_aggregation = facet_aggregation;
    this.mdb = mdb;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    try {
      long start = System.currentTimeMillis();
      AggregateIterable<Document> aggregate = mdb.collection.aggregate(facet_aggregation);
      response = aggregate.iterator().next();
      query_time = System.currentTimeMillis() - start;
    } catch (RuntimeException e) {
      // e.g. "Cannot facet on field ... not indexed as a token field": show it instead of crashing every frame
      error = (e instanceof com.mongodb.MongoCommandException)
          ? ((com.mongodb.MongoCommandException) e).getErrorMessage()
          : String.valueOf(e.getMessage());
      System.err.println(title + ": facet query failed: " + error);
    }
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (response == null) {
      float top = p.theme.brand_layout ? p.theme.header(p, "search facets", title) : 60;
      p.fill(p.theme.error_color);
      p.theme.monoFont(p, 18);
      p.text("Facet query failed: " + error, p.theme.margin, top + 20,
          p.width - 2 * p.theme.margin, p.height - top - 120);
      super.draw(p, step);
      return;
    }

    Document meta = (Document) response.get("meta");
    if (meta == null) {
      // $facet + $$SEARCH_META has no meta when nothing matched, and a $search naming an index the collection
      // doesn't have matches nothing, quietly
      float top = p.theme.brand_layout ? p.theme.header(p, "search facets", title) : 60;
      p.fill(p.theme.color_by_name("muted"));
      p.theme.monoFont(p, 18);
      p.text("No facets: the query matched no documents in " + mdb.collection.getNamespace().getFullName()
              + ". (A $search on an index this collection doesn't have matches nothing, too.)",
          p.theme.margin, top + 20, p.width - 2 * p.theme.margin, p.height - top - 120);
      super.draw(p, step);
      return;
    }
    Long count = ((Document) meta.get("count")).getLong("lowerBound");
    Document facets = (Document) meta.get("facet");
    List<Document> year_facets = (List<Document>) ((Document) facets.get("year_facet")).get("buckets");
    List<Document> genre_facets = (List<Document>) ((Document) facets.get("genre_facet")).get("buckets");

//    {
//      "docs": [
//      {
//        "_id": {
//        "$oid": "573a1390f29313caabcd42e8"
//      },...
//  ],
//      "meta": {
//      "count": {
//        "lowerBound": {
//          "$numberLong": "21349"
//        }
//      },
//      "facet": {
//        "year_facet": {
//          "buckets": [
//          {
//            "_id": 1950,
//              "count": {
//            "$numberLong": "617"
//          }
//          },...
//        ]
//        }
//      }
//    }
//    }

    if (p.theme.brand_layout) {
      drawBranded(p, count, year_facets, genre_facets);
      super.draw(p, step);
      return;
    }

    int x = 10;
    int y = 20;

    p.text("Count: " + count, x, y);
    y += 40;

    for (Document year_facet : year_facets) {
      Object year_bucket = year_facet.get("_id");
      Long num_per_year = year_facet.getLong("count");

      p.text(year_bucket + " (" + num_per_year + ")", x, y);
      p.rect(x, y, PApplet.map(num_per_year, 0, count, x, 900), 20);
      y += 40;
    }

    x = 900;
    y = 60;
    for (Document genre_facet : genre_facets) {
      Object genre_bucket = genre_facet.get("_id");
      Long num_per_genre = genre_facet.getLong("count");

      p.text(genre_bucket + " (" + num_per_genre + ")", x, y);
      p.rect(x, y, PApplet.map(num_per_genre, 0, count, 0, 900), 20);
      y += 40;
    }


    super.draw(p, step);
  }

  /** Branded: header with total + query time, then two bar charts (year buckets, genre buckets). */
  private void drawBranded(ProcessCene p, Long count, List<Document> year_facets, List<Document> genre_facets) {
    MongoDarkTheme t = (p.theme instanceof MongoDarkTheme) ? (MongoDarkTheme) p.theme : null;
    float top = p.theme.header(p, "search facets  ·  " + mdb.collection.getNamespace().getFullName(), title);
    if (t != null) {
      float x = t.chip(p, query_time + " ms", p.width - p.theme.margin, 60, MongoDarkTheme.LIME);
      t.chip(p, String.format("%,d MOVIES", count), x - 10, 60, MongoDarkTheme.GREEN);
    }
    float mid = p.width / 2f;
    drawBars(p, "YEAR", year_facets, p.theme.margin, top, mid - 40 - p.theme.margin);
    drawBars(p, "GENRE", genre_facets, mid + 40, top, mid - 40 - p.theme.margin);
  }

  private void drawBars(ProcessCene p, String label, List<Document> buckets, float x, float y, float w) {
    p.theme.monoFont(p, 14);
    p.fill(p.theme.color_by_name("muted"));
    p.text(label, x, y);
    y += 16;
    long max = 1;
    for (Document b : buckets) max = Math.max(max, b.getLong("count"));
    float label_w = 150;
    float row_h = 34;
    float bottom = p.height - 80;
    int shown = 0;
    for (Document b : buckets) {
      if (y + row_h > bottom) break;
      long n = b.getLong("count");
      float bw = PApplet.map(n, 0, max, 0, w - label_w - 90);
      p.theme.monoFont(p, 16);
      p.fill(p.theme.foreground);
      p.text(MongoDarkTheme.fit(p, String.valueOf(b.get("_id")), label_w - 12), x, y + 22);
      p.noStroke();
      p.fill(shown == 0 ? p.theme.color_by_name("accent") : p.theme.color_by_name("green_d"));
      p.rect(x + label_w, y + 6, Math.max(bw, 2), row_h - 12, 4);
      p.fill(p.theme.color_by_name("muted"));
      p.text(String.format("%,d", n), x + label_w + bw + 10, y + 22);
      y += row_h;
      shown++;
    }
    if (shown < buckets.size()) {
      p.fill(p.theme.color_by_name("amber"));
      p.text((buckets.size() - shown) + " more buckets not shown", x, y + 22);
    }
  }
}
