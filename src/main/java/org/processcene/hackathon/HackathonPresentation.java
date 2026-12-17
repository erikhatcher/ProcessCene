package org.processcene.hackathon;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.jspecify.annotations.NonNull;
import org.processcene.AllAnalyzersSlide;
import org.processcene.QueryRunnerSlide;
import org.processcene.SetupDeck;
import org.processcene.SimilaritySlide;
import org.processcene.TopDocsSlide;
import org.processcene.core.*;
import org.processcene.example.MySlide;
import org.processcene.lucene.FieldStorageSlide;
import org.processcene.lucene.InvertedIndexSlide;
import org.processcene.lucene.LuceneAnalyzer;
import org.processcene.lucene.VectorSearchSlide;
import org.processcene.mongodb.search.*;
import org.processcene.mongodb.search.SectionSplashSlide.Style;
import org.processcene.solr.SolrTaggerSlide;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The team's hackathon demo (a ten minute slot): a splash, the agenda, then five sections, each opening
 * with its own animated SectionSplashSlide. Each section is its own method, so everyone edits only theirs:
 * intro() and outro() are Erik's; pavel(), diego() and afi() are each presenter's own. Each gets the
 * command-line texts (bin/processcene hackathon "text"...) to analyze. Keys jump to each section's first
 * slide: i intro, p Pavel, d Diego, a Afi, o outro.
 */
public class HackathonPresentation extends ProcessCene {

  public HackathonPresentation(String[] texts_to_analyze) {
    super();

    setTheme(new MongoDarkTheme());

    add(new GalaxyTitleSlide("Hackathon Presentation", "MONGODB E&L HACKATHON  ·  DECEMBER 2026  ·  TEAM SEARCHVIZ",
        "ProcessCene", "",
        "Search, visualized: Lucene, MongoDB Search and Solr, running live.",
        "Erik Hatcher  ·  Pavel Duchovny  ·  Diego Freniche  ·  Afi Gbadago", 1600));
    add(new BulletPointsSlide("Agenda", new String[]{
        "Introduction: ProcessCene, the team, and our mission",
        "Pavel's Preso",
        "Diego's Demo",
        "Afi's Finesse",
        "Outro"
    }));

    // Each section's first slide gets a key: i, p, d, a, o
    section('i', () -> intro(texts_to_analyze));
    section('p', () -> pavel(texts_to_analyze));
    section('d', () -> diego(texts_to_analyze));
    section('a', () -> afi(texts_to_analyze));
    section('o', () -> outro(texts_to_analyze));
  }

  /** Adds a section's slides, and binds key to jump to its first slide. */
  private void section(char key, Runnable add_slides) {
    int first = slides.size();
    add_slides.run();
    if (slides.size() > first) jumpKey(key, slides.get(first));
  }

  /** Erik: ProcessCene, the team, the mission, and a few razzle dazzle slides. */
  private void intro(String[] texts_to_analyze) {
    String text = (texts_to_analyze == null || texts_to_analyze.length == 0) ? "purple rain" : texts_to_analyze[0];

    add(new SectionSplashSlide("Introduction", 1, "SECTION 01  ·  ERIK HATCHER",
        "Introducing\nProcessCene...", "Presentations that run the search engine, live.", Style.WARP));

    add(new LoveLuceneSlide());

    // Retro: three OG slides as they looked before Hackathon week, wrapped in RetroSlide (the original theme).
    // Top Docs needs MONGODB_URI; it gets its own movies adapter, so its falling avatars are its own.
    if (MongoDBSearchAdapter.uriFromEnv() != null) {
      add(new RetroSlide(new TopDocsSlide("Top Docs: purple rain", new MongoDBSearchAdapter("sample_mflix", "movies"),
          load_search_request_sets("relevancy_evolution.json").get("purple rain"))));
    }
    // "Analysis Overview": every Lucene analyzer, one row each
    add(new RetroSlide(new AllAnalyzersSlide("Analysis Overview", new LuceneAnalyzer(), text)));
    add(new RetroSlide(vectorSearch("Vectors")));

    add(new AboutProcessCeneSlide("About ProcessCene"));

    // What a deck is: the code of the smallest one (example/HelloPresentation and MySlide), then MySlide, live
    add(new ShowMeTheCodeSlide("Show me the code"));
    add(new BulletPointsSlide("Hello, ProcessCene", new String[] {text}));
    add(new MySlide(text));

    add(new TeamSlide("The team", "TEAM SEARCHVIZ  ·  TM-106", List.of(
        new TeamSlide.Member("Erik Hatcher", "ProcessCene", "Lucene, Solr and MongoDB Search, visualized since the Lucene in Action days."),
        new TeamSlide.Member("Pavel Duchovny", "Pavel's Preso", "The Galaxy theme on every deck, the $search query panel, and Export to HTML."),
        new TeamSlide.Member("Diego Freniche", "Diego's Demo", "The team's shared context/, and the whole stack in one docker compose up."),
        new TeamSlide.Member("Afi Gbadago", "Afi's Finesse", "Fullscreen on any screen, and an Esc menu to rebind keys, saved per presenter.")
    )));
    add(new BulletPointsSlide("Our mission", new String[]{
        "Dust off ProcessCene, and vastly improve it",
        "Show how search works: analysis, the inverted index, relevancy",
        "Live against Lucene, MongoDB Search (even mongot in the JVM), and Solr",
        "Point it at your own MongoDB, and see your data searched"
    }));

    // Down into the Lucene internals: analysis, then the inverted index it builds
    LuceneAnalyzer analyzers = new LuceneAnalyzer();
    add(new AllAnalyzersSlide("Analysis: " + text, analyzers, text));

    add(new InvertedIndexSlide("Inverted index: movie titles", movieTitles(
        "Searching High and Low", "Searched and Found", "The Search Continues", "Searches the Index"), "lucene.standard").stepPerDocument(false));
    add(new InvertedIndexSlide("Inverted index: movie titles", movieTitles(
        "Searching High and Low", "Searched and Found", "The Search Continues", "Searches the Index"), "lucene.english").stepPerDocument(false));

    add(new FieldStorageSlide("Field Storage", text, analyzers, "lucene.standard"));

    // The retro Vectors slide again, now in the dark theme
    add(vectorSearch("Vector search"));

    add(new SimilaritySlide("Similarity"));

    if (MongoDBSearchAdapter.uriFromEnv() != null) {
      // As you type, over the "entities" collection that bin/processcene setup entities builds
      MongoDBSearchAdapter entities = new MongoDBSearchAdapter("sample_mflix", "entities",
          List.of(new Document("$limit", 1)));
      String query = "keanu";
      if (texts_to_analyze.length > 0) query = texts_to_analyze[0];
      // Facets need the movies collection (its movies_index); the slide only queries, so load just one doc
      MongoDBSearchAdapter movies = new MongoDBSearchAdapter("sample_mflix", "movies",
          List.of(new Document("$limit", 1)));
      add(new FacetsSlide("Movie Facets: q=" + query, movies, getFacetQuery(query)));

      add(new AsYouTypeSlide("compound vs. autocomplete", entities, "compound", entities, "autocomplete", query));
    }
  }

  /**
   * The query (45°) is nearest doc 2 by Euclidean distance (0.39 vs 0.57), but nearest doc 1 by angle,
   * so by cosine (13° vs 40°): long doc 1 points almost the same way, short doc 2 sits close by.
   * k = 1, so only the winner lights up: doc 2 for Euclidean, doc 1 for Cosine.
   * finalOnly: each similarity is one press, its finished picture, with no build-up.
   * A new slide with its own vectors on every call, so the retro and dark slides share nothing.
   */
  private static VectorSearchSlide vectorSearch(String title) {
    return new VectorSearchSlide(title,
        List.of(new float[]{0.53f, 0.85f}, new float[]{0.6f, 0.05f}), new float[]{0.32f, 0.32f}).k(1).finalOnly();
  }

  private static List<DocumentAvatar> movieTitles(String... titles) {
    List<DocumentAvatar> docs = new java.util.ArrayList<>();
    for (int i = 0; i < titles.length; i++) {
      Map<String, Object> doc = new java.util.HashMap<>();
      doc.put("id", i + 1);
      doc.put("title", titles[i]);
      doc.put("type", "doc");
      docs.add(new DocumentAvatar(doc));
    }
    return docs;
  }

  /** Pavel's section. */
  private void pavel(String[] texts_to_analyze) {
    add(new SectionSplashSlide("Pavel's Preso", 2, "SECTION 02  ·  PAVEL DUCHOVNY",
        "PAVEL'S\nPRESO.", null, Style.RAIN));

    // (only with MONGODB_URI set, so the deck still runs without MongoDB)
    // sample_mflix.movies, live: 21,349 movies as a galaxy, then $search lighting them up
    if (MongoDBSearchAdapter.uriFromEnv() != null) {
      MongoDBSearchAdapter movies = new MongoDBSearchAdapter("sample_mflix", "movies");
      movies.fetch_explain = false;  // these slides use per-doc scoreDetails, not explain()
      add(new AtlasTitleSlide("Search, Visualized", movies, "sample_mflix.movies"));
      Map<String, List<SearchRequest>> relevancy = load_search_request_sets("relevancy_evolution.json");
      add(new AtlasTopDocsSlide("Top Docs: purple rain", movies, relevancy.get("purple rain"), "purple rain",
          "sample_mflix.movies"));
    }

    add(new PavelSlide(PavelSlide.Kind.GALAXY));
    add(new PavelSlide(PavelSlide.Kind.QUERY));
    add(new PavelSlide(PavelSlide.Kind.EXPORT));
    add(new PavelSlide(PavelSlide.Kind.CONTEXT));
  }

  /** Diego's section. */
  private void diego(String[] texts_to_analyze) {
    add(new SectionSplashSlide("Diego's Demo", 3, "SECTION 03  ·  DIEGO FRENICHE",
        "DIEGO'S\nDEMO.", null, Style.CONSTELLATION));
    add(new DiegoSlide(DiegoSlide.Kind.DOCKER));
  }

  /** Afi's section. */
  private void afi(String[] texts_to_analyze) {
    add(new SectionSplashSlide("Afi's Finesse", 4, "SECTION 04  ·  AFI GBADAGO",
        "AFI'S\nFINESSE.", null, Style.WAVES));
    add(new FinesseSlide(FinesseSlide.Kind.BEFORE_AFTER));
    add(new FinesseSlide(FinesseSlide.Kind.FULLSCREEN));
    add(new FinesseSlide(FinesseSlide.Kind.KEYS));
    add(new FinesseSlide(FinesseSlide.Kind.FULL_LIST));
    add(new FinesseSlide(FinesseSlide.Kind.ONE_CANVAS));
    add(new FinesseSlide(FinesseSlide.Kind.CUE_CARD));
  }

  /** Erik: what we built, and goodbye. */
  private void outro(String[] texts_to_analyze) {
    add(new SectionSplashSlide("Outro", 5, "SECTION 05  ·  ERIK HATCHER",
        "THAT'S A\nWRAP.", "What a week.", Style.GALAXY));

    // bin/processcene setup, driving it all: the live status of every service and data set
    add(SetupDeck.overviewSlide());

    // Solr, started live (stop it before the talk with: docker stop solr; a stopped container keeps its
    // collections), then the Solr Tagger over its geonames collection. The tagger slide tags again on entry
    // if Solr wasn't up at startup, and r re-tags.
    add(SetupDeck.taskSlide("solr"));
    add(new SolrTaggerSlide("Solr Tagger on geonames", "geonames", List.of("Hello, from Charlottesville!")));
    
    // MongoDB Search index options, side by side (static, from typeset_playgrounds.json; no server needed):
    // the most expensive mapping, a tuned one and the leanest, then a summary of just those three
    IndexOptionsPresentation.addSlides(this,
        "dynamic: true explicit typeSet", "static, dynamic, and typeSet tuned config", "typeSet: leaner strings");

    add(whatWeBuilt());

    add(new BranchStatsSlide("One week on the Hackathon branch", "LIVE FROM GIT", "main..HEAD",
        Map.of("AfiMaameDufie", "Afi Gbadago")).colors(PERSON_COLORS));
    add(andSoMuchMore());

    add(new DiegoSlide(DiegoSlide.Kind.LEARNINGS));

    add(new GalaxyTitleSlide("Thank you", "TEAM SEARCHVIZ  ·  TM-106", "THANK", "YOU.",
        "github.com/erikhatcher/ProcessCene (Hackathon branch)", "Questions?", 1600));
  }

  /** Each person's theme color, the same on What we built and the branch stats. */
  private static final Map<String, String> PERSON_COLORS = Map.of(
      "Erik Hatcher", "accent", "Pavel Duchovny", "blue", "Diego Freniche", "amber", "Afi Gbadago", "purple");

  /** Initials to name, in legend order. */
  private static Map<String, String> people() {
    Map<String, String> people = new LinkedHashMap<>();
    people.put("EH", "Erik Hatcher");
    people.put("PD", "Pavel Duchovny");
    people.put("DF", "Diego Freniche");
    people.put("AG", "Afi Gbadago");
    return people;
  }

  /** Initials to theme color name, from PERSON_COLORS. */
  private static Map<String, String> initialsColors() {
    Map<String, String> colors = new LinkedHashMap<>();
    people().forEach((initials, name) -> colors.put(initials, PERSON_COLORS.get(name)));
    return colors;
  }

  /**
   * Everything else on the branch (main..Hackathon) that the deck doesn't show: a word cloud of short blurbs, sized
   * by how much they matter (1-3), colored by who built them.
   */
  private static FeatureCloudSlide andSoMuchMore() {
    return new FeatureCloudSlide("And so much more", "all on the Hackathon branch", List.of(
        new FeatureCloudSlide.Item("Five old decks, one Demo", 3, "EH"),
        new FeatureCloudSlide.Item("mdb <uri>: your collection, your indexes", 3, "EH"),
        new FeatureCloudSlide.Item("PROCESSCENE_THEME: dark or light", 3, "PD"),
        new FeatureCloudSlide.Item("Hover a clause to focus it", 2, "PD"),
        new FeatureCloudSlide.Item("Hover a term: its span in the text", 2, "EH"),
        new FeatureCloudSlide.Item("Hover a hit: its explain", 2, "EH"),
        new FeatureCloudSlide.Item("Real match counts, every engine", 2, "EH"),
        new FeatureCloudSlide.Item("Retro at 18 fps, not 3.5", 2, "EH"),
        new FeatureCloudSlide.Item("3-4 s faster start", 2, "EH"),
        new FeatureCloudSlide.Item("Keys i p d a o: jump to a section", 2, "EH"),
        new FeatureCloudSlide.Item("bin/hackathon preflight", 2, "EH"),
        new FeatureCloudSlide.Item("Solr deck: server and collections", 2, "EH"),
        new FeatureCloudSlide.Item("Native folder picker for exports", 1, "PD"),
        new FeatureCloudSlide.Item("Restyled contents, similarity, parsing", 1, "PD"),
        new FeatureCloudSlide.Item("MongoDB 9.0 explain fix", 1, "PD"),
        new FeatureCloudSlide.Item("Fullscreen, tested on Ubuntu", 1, "AG"),
        new FeatureCloudSlide.Item("Readable punctuation keys", 1, "AG"),
        new FeatureCloudSlide.Item("Key list read live from the key map", 1, "AG"),
        new FeatureCloudSlide.Item("A slide error can't skew the next slide", 1, "AG"),
        new FeatureCloudSlide.Item("SetupDeck follows SOLR_URL", 1, "DF"),
        new FeatureCloudSlide.Item("Light theme bug found and fixed", 1, "DF", "EH"),
        new FeatureCloudSlide.Item("NGram tokenizer", 1, "EH"),
        new FeatureCloudSlide.Item("Query parsing, per string", 1, "EH"),
        new FeatureCloudSlide.Item("String or ObjectId _ids", 1, "EH"),
        new FeatureCloudSlide.Item("Bullets flow into columns", 1, "EH"),
        new FeatureCloudSlide.Item("Number keys reach every slide", 1, "EH"),
        new FeatureCloudSlide.Item("tlsCAFile for local MongoDB", 1, "EH"),
        new FeatureCloudSlide.Item("Sharp on Retina", 1, "EH"),
        new FeatureCloudSlide.Item("Source Code Pro, brighter labels", 1, "EH"),
        new FeatureCloudSlide.Item("mongot.jar only where it's needed", 1, "EH"),
        new FeatureCloudSlide.Item("Setup slides in any deck", 1, "EH"),
        new FeatureCloudSlide.Item("Solr Tagger re-tags when Solr wakes", 1, "EH"),
        new FeatureCloudSlide.Item("Export: why each step ended", 1, "EH"),
        new FeatureCloudSlide.Item("Pulses don't hold up the export", 1, "EH"),
        new FeatureCloudSlide.Item("Any class name is a deck", 1, "EH"),
        new FeatureCloudSlide.Item("Connect and load, timed apart", 1, "EH")),
        people(), initialsColors());
  }

  /** The week on the Hackathon branch, four cards dealt in one per step; initials say who built what. */
  private static WhatWeBuiltSlide whatWeBuilt() {
    Map<String, String> people = people(), colors = initialsColors();
    return new WhatWeBuiltSlide("What we built", "HACKATHON WEEK  ·  MAIN..HACKATHON", List.of(
        new WhatWeBuiltSlide.Card("SETUP", "Run it anywhere", List.of(
            new WhatWeBuiltSlide.Item("One docker compose up: the whole stack", "DF"),
            new WhatWeBuiltSlide.Item("bin/install: local MongoDB, Search, Solr", "EH"),
            new WhatWeBuiltSlide.Item("Setup as a deck, with live status", "EH"),
            new WhatWeBuiltSlide.Item("bin/processcene: any deck, any MongoDB", "EH"),
            new WhatWeBuiltSlide.Item("mongot in the JVM", "EH"),
            new WhatWeBuiltSlide.Item("MONGODB_URI and SOLR_URL everywhere", "EH", "DF"))),
        new WhatWeBuiltSlide.Card("ON STAGE", "Present it", List.of(
            new WhatWeBuiltSlide.Item("The Galaxy theme, on every deck", "PD"),
            new WhatWeBuiltSlide.Item("Fullscreen on any screen, one canvas", "AG"),
            new WhatWeBuiltSlide.Item("Rebind any key: the Esc menu", "AG"),
            new WhatWeBuiltSlide.Item("One bad slide can't sink the deck", "AG"),
            new WhatWeBuiltSlide.Item("Presentation timer", "EH"),
            new WhatWeBuiltSlide.Item("Retro slides, as they were", "EH"))),
        new WhatWeBuiltSlide.Card("AFTER THE TALK", "Share it", List.of(
            new WhatWeBuiltSlide.Item("Export to HTML: an offline player and a ZIP", "PD"),
            new WhatWeBuiltSlide.Item("The export as an mp4", "EH"),
            new WhatWeBuiltSlide.Item("context/: shared notes for people and agents", "DF", "PD"),
            new WhatWeBuiltSlide.Item("HOWTO-RUN.md and a README HOWTO", "DF", "EH"))),
        new WhatWeBuiltSlide.Card("NEW SLIDES", "See search", List.of(
            new WhatWeBuiltSlide.Item("The $search query panel, color-coded", "PD"),
            new WhatWeBuiltSlide.Item("As you type: compound vs. autocomplete", "EH"),
            new WhatWeBuiltSlide.Item("Index options, side by side", "EH"),
            new WhatWeBuiltSlide.Item("Field storage, byte by byte", "EH"),
            new WhatWeBuiltSlide.Item("Vectors: Euclidean vs. cosine", "EH"),
            new WhatWeBuiltSlide.Item("Facets and the Solr Tagger, live", "EH")))),
        people, colors);
  }

  private static @NonNull List<Bson> getFacetQuery(String query) {
    return Arrays.asList(new Document("$search",
            new Document("index", "movies_index")
                .append("facet",
                    new Document("operator",
                        new Document("text",
                            new Document("path", Arrays.asList("cast", "title", "plot"))
                                .append("query", query)))
                        .append("facets",
                            new Document("year_facet",
                                new Document("type", "number")
                                    .append("path", "year")
                                    .append("boundaries", Arrays.asList(1920L, 1930L, 1940L, 1950L, 1960L, 1970L, 1980L, 1990L, 2000L, 2010L, 2020L, 2030L))
                                    .append("default", "other"))
                                .append("genre_facet",
                                    new Document("type", "string")
                                        .append("path", "genres"))))),
        new Document("$facet",
            new Document("docs", Arrays.asList(new Document("$limit", 10L),
                new Document("$project",
                    new Document("title", 1L)
                        .append("released", 1L))))
                .append("meta", Arrays.asList(new Document("$replaceWith", "$$SEARCH_META"),
                    new Document("$limit", 1L)))),
        new Document("$set",
            new Document("meta",
                new Document("$arrayElemAt", Arrays.asList("$meta", 0L)))));
  }

  public static void main(String[] args) {
    // Each command-line argument is a string to analyze; see bin/processcene
    ProcessCene.run(new HackathonPresentation(args));
  }
}
