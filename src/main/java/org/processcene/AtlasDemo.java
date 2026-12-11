package org.processcene;

import org.bson.Document;
import org.processcene.core.BulletPointsSlide;
import org.processcene.core.ProcessCene;
import org.processcene.core.SearchRequest;
import org.processcene.mongodb.search.AtlasTitleSlide;
import org.processcene.mongodb.search.AtlasTopDocsSlide;
import org.processcene.mongodb.search.MongoDBSearchAdapter;
import org.processcene.mongodb.search.MongoDarkTheme;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Atlas-only deck in the MongoDB dark brand style: no Solr, no Lucene analyzer slides.
 * Every movie in sample_mflix.movies is a star; each step runs a live $search variation.
 *
 * Run: MONGODB_URI=... ./gradlew run -PmainClass=org.processcene.AtlasDemo
 *   or: ./gradlew run -PmainClass=org.processcene.AtlasDemo --args="[uri] [database] [collection] [index]"
 * Arguments default to MongoDBSearchAdapter.uriFromEnv(), "sample_mflix", "movies" and the
 * server's default search index ("default").
 * The query sets (redmonk.json, relevancy_evolution.json) are written for sample_mflix.movies.
 * Keys: space = next step/slide, ] = previous slide, ' = previous step, click a result for scoreDetails.
 */
public class AtlasDemo extends ProcessCene {
  private final String uri;
  private final String database_name;
  private final String collection_name;
  /** null: the server's default search index */
  private final String index_name;

  public AtlasDemo(String uri, String database_name, String collection_name) {
    this(uri, database_name, collection_name, null);
  }

  public AtlasDemo(String uri, String database_name, String collection_name, String index_name) {
    super();
    this.uri = uri;
    this.database_name = database_name;
    this.collection_name = collection_name;
    this.index_name = index_name;
  }

  @Override
  public void setup() {
    setTheme(new MongoDarkTheme());
    window_title_prefix = "Atlas Search, Visualized";
    show_footer = false; // the Atlas* slides draw their own brand footer

    String collection = database_name + "." + collection_name;
    MongoDBSearchAdapter atlas = new MongoDBSearchAdapter(uri, database_name, collection_name);
    atlas.index_name = index_name;
    atlas.fetch_explain = false; // these slides use per-doc scoreDetails, not the query explain()

    // $search against a missing index returns no results rather than an error, so check up front
    String[] index_problem = checkSearchIndex(atlas, collection);
    if (index_problem != null) {
      add(new BulletPointsSlide(index_problem[0], Arrays.copyOfRange(index_problem, 1, index_problem.length)));
    }

    add(new AtlasTitleSlide("Search, Visualized", atlas, collection).setShowOnTOC(false));

    Map<String, List<SearchRequest>> redmonk = load_search_request_sets("redmonk.json");
    add(new AtlasTopDocsSlide("Top Docs: red monk", atlas, redmonk.get("red monk"), "red monk", collection));

    Map<String, List<SearchRequest>> relevancy = load_search_request_sets("relevancy_evolution.json");
    add(new AtlasTopDocsSlide("Top Docs: purple rain", atlas, relevancy.get("purple rain"), "purple rain", collection));
    add(new AtlasTopDocsSlide("Top Docs: the purple rain", atlas, relevancy.get("the purple rain"), "the purple rain", collection));

    super.setup();
    frameRate(60); // smooth animation; ProcessCene.setup() defaults to 20fps
  }

  /**
   * Null if the search index this deck queries exists; otherwise a title plus explanatory
   * lines for a warning slide (also printed to stderr).
   */
  private String[] checkSearchIndex(MongoDBSearchAdapter atlas, String collection) {
    String wanted = (index_name != null) ? index_name : "default";
    List<String> available = new ArrayList<>();
    try {
      for (Document index : atlas.collection.listSearchIndexes()) {
        available.add(index.getString("name"));
      }
    } catch (Exception e) {
      String[] problem = {
          "Couldn't check search indexes on " + collection,
          "listSearchIndexes failed: " + e.getMessage(),
          "Searches may return no results."
      };
      System.err.println("AtlasDemo: " + String.join(" / ", problem));
      return problem;
    }
    if (available.contains(wanted)) return null;

    List<String> problem = new ArrayList<>();
    problem.add("No search index \"" + wanted + "\" on " + collection);
    problem.add("Every search on the following slides will return no results.");
    if (available.isEmpty()) {
      problem.add("This collection has no search indexes.");
    } else {
      // Bullet lines don't wrap, so spread the index names over lines of ~70 characters
      StringBuilder line = new StringBuilder("Available search indexes: ");
      for (int i = 0; i < available.size(); i++) {
        String name = available.get(i) + (i < available.size() - 1 ? "," : "");
        if (line.length() + name.length() > 70 && !line.toString().endsWith(": ")) {
          problem.add(line.toString().stripTrailing());
          line = new StringBuilder();
        }
        line.append(name).append(" ");
      }
      problem.add(line.toString().stripTrailing());
    }
    problem.add("Choose one: bin/processcene search <uri> " + database_name + " " + collection_name + " <index>");
    System.err.println("AtlasDemo: " + String.join(" / ", problem));
    return problem.toArray(new String[0]);
  }

  // TODO(Pavel): this PROCESSCENE_SHOTS facility can be removed now. The global tour mode
  // (PROCESSCENE_TOUR in ProcessCene.tour(), or PROCESSCENE_CAPTURE via bin/processcene, which
  // also makes a movie) screenshots every slide/variation/step of any deck, this one included.
  // Note shot_plan's hard-coded slide numbers are also off by one when the missing-index
  // warning slide is shown first.
  // ---- screenshot mode: PROCESSCENE_SHOTS=/some/dir walks a fixed plan, saves PNGs, then exits ----
  private final String shots_dir = System.getenv("PROCESSCENE_SHOTS");
  // {slide, step, wait ms, click card (-1 = none)}
  private final int[][] shot_plan = {
      {0, 0, 2500, -1},
      {1, 0, 1500, -1},
      {1, 1, 600, -1},    // mid-flight
      {1, 1, 3500, -1},   // landed
      {1, 3, 3000, -1},   // zero hits
      {2, 2, 3500, -1},
      {2, 2, 300, 0},     // scoreDetails for #1
      {3, 6, 3500, -1},
  };
  private int shot_index = 0;
  private int shot_due = -1;

  @Override
  public void draw() {
    super.draw();
    if (shots_dir == null) return;
    if (shot_index >= shot_plan.length) {
      exit();
      return;
    }
    int[] s = shot_plan[shot_index];
    if (shot_due < 0) {
      if (current_slide_index() != s[0]) setSlide(s[0]);
      slides.get(s[0]).setStep(s[1]);
      if (s[3] >= 0) {
        // click the middle of result card s[3]
        int x = 300, y = (int) (178 + s[3] * 58 + 25);
        slides.get(s[0]).mouseClicked(new processing.event.MouseEvent(null, 0, processing.event.MouseEvent.CLICK, 0, x, y, LEFT, 1));
      }
      shot_due = millis() + s[2];
    } else if (millis() >= shot_due) {
      saveFrame(shots_dir + String.format("/shot-%02d-slide%d-step%d.png", shot_index, s[0], s[1]));
      shot_index++;
      shot_due = -1;
    }
  }

  private int last_set_slide = -1;

  private int current_slide_index() {
    return last_set_slide;
  }

  @Override
  public void setSlide(int i) {
    last_set_slide = i;
    super.setSlide(i);
  }

  public static void main(String[] args) {
    String uri = (args.length > 0) ? args[0] : MongoDBSearchAdapter.uriFromEnv();
    String database = (args.length > 1) ? args[1] : "sample_mflix";
    String collection = (args.length > 2) ? args[2] : "movies";
    String index = (args.length > 3) ? args[3] : null;
    ProcessCene.run(new AtlasDemo(uri, database, collection, index));
  }
}
