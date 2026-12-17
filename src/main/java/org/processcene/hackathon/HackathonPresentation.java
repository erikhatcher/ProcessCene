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
 * intro() and outro() are Erik's, pavel(), diego() and afi() start as placeholders. Each gets the
 * command-line texts (bin/processcene hackathon "text"...) to analyze. Keys jump to each section's first
 * slide: i intro, p Pavel, d Diego, a Afi, o outro. The deck's earlier slides are parked in oldSlides(),
 * after the talk, to pull from (or move to Demo).
 */
public class HackathonPresentation extends ProcessCene {

  public HackathonPresentation(String[] texts_to_analyze) {
    super();

    setTheme(new MongoDarkTheme());

    add(new GalaxyTitleSlide("Hackathon Presentation", "MONGODB E&L HACKATHON  ·  DECEMBER 2026  ·  TEAM SEARCHVIZ",
        "ProcessCene", "",
        "Search, visualized: Lucene, MongoDB Search etc, running live.",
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

    //oldSlides(texts_to_analyze);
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
        "Introducing...\nProcessCene.", "Presentations that run the search engine, live.", Style.WARP));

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

    add(new TeamSlide("The team", "TEAM SEARCHVIZ  ·  TM-106", List.of(
        new TeamSlide.Member("Erik Hatcher", "ProcessCene", "Lucene, Solr and MongoDB Search, visualized since the Lucene in Action days."),
        new TeamSlide.Member("Pavel Duchovny", "Pavel's Preso", "The Galaxy theme across every deck, the $search query panel, HTML export."),
        new TeamSlide.Member("Diego Freniche", "Diego's Demo", "Set up the team's shared context and a demo of his choosing."),
        new TeamSlide.Member("Afi Gbadago", "Afi's Finesse", "Fullscreen on any screen, and an Esc menu with key bindings saved per presenter.")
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
   * A new slide with its own vectors on every call, so the retro and dark slides share nothing.
   */
  private static VectorSearchSlide vectorSearch(String title) {
    return new VectorSearchSlide(title,
        List.of(new float[]{0.53f, 0.85f}, new float[]{0.6f, 0.05f}), new float[]{0.32f, 0.32f}).k(1);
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
    add(new PavelSlide(PavelSlide.Kind.GALAXY));
    add(new PavelSlide(PavelSlide.Kind.QUERY));
    add(new PavelSlide(PavelSlide.Kind.EXPORT));
    add(new PavelSlide(PavelSlide.Kind.CONTEXT));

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
    add(new DiegoSlide(DiegoSlide.Kind.LEARNINGS));

    add(new BranchStatsSlide("One week on the Hackathon branch", "LIVE FROM GIT", "main..HEAD",
        Map.of("AfiMaameDufie", "Afi Gbadago")));

    add(new GalaxyTitleSlide("Thank you", "TEAM SEARCHVIZ  ·  TM-106", "THANK", "YOU.",
        "github.com/erikhatcher/ProcessCene", "Questions?", 1600));
  }

  /** The week on the Hackathon branch, four cards dealt in one per step; initials say who built what. */
  private static WhatWeBuiltSlide whatWeBuilt() {
    Map<String, String> people = new LinkedHashMap<>();
    people.put("EH", "Erik Hatcher");
    people.put("PD", "Pavel Duchovny");
    people.put("DF", "Diego Freniche");
    people.put("AG", "Afi Gbadago");
    Map<String, String> colors = Map.of("EH", "accent", "PD", "blue", "DF", "amber", "AG", "purple");
    return new WhatWeBuiltSlide("What we built", "HACKATHON WEEK  ·  MAIN..HACKATHON", List.of(
        new WhatWeBuiltSlide.Card("SETUP", "Run it anywhere", List.of(
            new WhatWeBuiltSlide.Item("Devcontainer: MongoDB Search, Solr, data", "DF"),
            new WhatWeBuiltSlide.Item("bin/install: local MongoDB + Search, Solr", "EH"),
            new WhatWeBuiltSlide.Item("Setup as a deck, with live status", "EH"),
            new WhatWeBuiltSlide.Item("mongot in the JVM", "EH"),
            new WhatWeBuiltSlide.Item("MONGODB_URI and SOLR_URL everywhere", "EH", "DF"))),
        new WhatWeBuiltSlide.Card("ON STAGE", "Present it", List.of(
            new WhatWeBuiltSlide.Item("The Galaxy theme, on every deck", "PD"),
            new WhatWeBuiltSlide.Item("Fullscreen, any screen, one canvas", "AG"),
            new WhatWeBuiltSlide.Item("Key bindings menu", "AG"),
            new WhatWeBuiltSlide.Item("One bad slide can't sink the deck", "AG"),
            new WhatWeBuiltSlide.Item("Presentation timer", "EH"),
            new WhatWeBuiltSlide.Item("Retro slides, as they were", "EH"))),
        new WhatWeBuiltSlide.Card("AFTER THE TALK", "Share it", List.of(
            new WhatWeBuiltSlide.Item("Export to HTML: an offline player + ZIP", "PD"),
            new WhatWeBuiltSlide.Item("The export, stitched into an mp4", "EH"),
            new WhatWeBuiltSlide.Item("context/: shared notes for people and agents", "DF", "PD"),
            new WhatWeBuiltSlide.Item("HOWTO-RUN and a README HOWTO", "DF", "EH"))),
        new WhatWeBuiltSlide.Card("NEW SLIDES", "See search", List.of(
            new WhatWeBuiltSlide.Item("The $search query panel, colour-coded", "PD"),
            new WhatWeBuiltSlide.Item("As you type: compound vs. autocomplete", "EH"),
            new WhatWeBuiltSlide.Item("Index options, side by side", "EH"),
            new WhatWeBuiltSlide.Item("Field storage, byte by byte", "EH"),
            new WhatWeBuiltSlide.Item("Facets with real match counts", "EH"),
            new WhatWeBuiltSlide.Item("Solr Tagger over GeoNames", "EH")))),
        people, colors);
  }

  /** The deck's earlier slides, parked: pull the best into the sections above, or move them to Demo. */
  private void oldSlides(String[] texts_to_analyze) {
    MongoDBSearchAdapter movies_adapter = new MongoDBSearchAdapter("sample_mflix", "movies");
    List<Bson> facet_query = getFacetQuery("keanu reeves");

    add(new FacetsSlide("Movie Facets: q=\"keanu reeves\"", movies_adapter, facet_query));

    slides.add(new QueryRunnerSlide("Query Runner", movies_adapter, new String[] {
        "purple rain", "keanu reeves", "prince", "bruce lee", "Jacky Chan", "martial arts movies"
    }));

    LuceneAnalyzer lucene_analyzers = new LuceneAnalyzer();

    add(new BulletPointsSlide("Strings", texts_to_analyze));

    // Needs the geonames collection in a local Solr; see bin/install solr.tagger
    add(new SolrTaggerSlide("Solr Tagger on geonames", "geonames", List.of(texts_to_analyze)));

    if (texts_to_analyze.length > 0) {
      for (String s : texts_to_analyze) {
        if (texts_to_analyze.length > 1) {
          add(new BulletPointsSlide(s, new String[]{}));
        }
        add(new AllAnalyzersSlide("Analysis: " + s, lucene_analyzers, s));
        add(new FieldStorageSlide("Keyword", s, lucene_analyzers, "lucene.keyword"));
        add(new FieldStorageSlide("Standard", s, lucene_analyzers, "lucene.standard"));
        add(new FieldStorageSlide("StandardNGram", s, lucene_analyzers, "StandardNGram"));
      }
    }

    add(new SimilaritySlide("Similarity"));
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
