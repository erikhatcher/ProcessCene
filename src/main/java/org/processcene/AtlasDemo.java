package org.processcene;

import org.processcene.core.ProcessCene;
import org.processcene.core.SearchRequest;
import org.processcene.mongodb.search.AtlasTitleSlide;
import org.processcene.mongodb.search.AtlasTopDocsSlide;
import org.processcene.mongodb.search.MongoDBSearchAdapter;
import org.processcene.mongodb.search.MongoDarkTheme;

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

    add(new AtlasTitleSlide("Search, Visualized", atlas, collection).setShowOnTOC(false));

    Map<String, List<SearchRequest>> redmonk = load_search_request_sets("redmonk.json");
    add(new AtlasTopDocsSlide("Top Docs: red monk", atlas, redmonk.get("red monk"), "red monk", collection));

    Map<String, List<SearchRequest>> relevancy = load_search_request_sets("relevancy_evolution.json");
    add(new AtlasTopDocsSlide("Top Docs: purple rain", atlas, relevancy.get("purple rain"), "purple rain", collection));
    add(new AtlasTopDocsSlide("Top Docs: the purple rain", atlas, relevancy.get("the purple rain"), "the purple rain", collection));

    super.setup();
    frameRate(60); // smooth animation; ProcessCene.setup() defaults to 20fps
  }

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
