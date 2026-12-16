package org.processcene;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.Tokenizer;
import org.apache.lucene.analysis.core.KeywordAnalyzer;
import org.apache.lucene.analysis.core.KeywordTokenizer;
import org.apache.lucene.analysis.ngram.EdgeNGramTokenFilter;
import org.apache.lucene.analysis.ngram.NGramTokenFilter;
import org.apache.lucene.analysis.ngram.NGramTokenizer;
import org.apache.lucene.analysis.pattern.PatternReplaceCharFilter;
import org.apache.lucene.analysis.pattern.PatternTokenizer;
import org.apache.lucene.analysis.reverse.ReverseStringFilter;
import org.apache.lucene.analysis.shingle.ShingleFilter;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.analysis.standard.StandardTokenizer;
import org.apache.lucene.analysis.tokenattributes.*;
import org.processcene.core.AboutProcessCeneSlide;
import org.processcene.core.BulletPointsSlide;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.DocumentsSlide;
import org.processcene.core.LoveLuceneSlide;
import org.processcene.core.LuceneAdapter;
import org.processcene.core.ProcessCene;
import org.processcene.core.Slide;
import org.processcene.core.SplashSlide;
import org.processcene.core.TableOfContentsSlide;
import org.processcene.lucene.InvertedIndexSlide;
import org.processcene.lucene.LuceneAnalyzer;
import org.processcene.lucene.QueryParsingSlide;
import org.processcene.lucene.VectorSearchSlide;
import org.processcene.mongodb.search.GalaxyTitleSlide;
import org.processcene.mongodb.search.MongoDBSearchAdapter;
import org.processcene.mongodb.search.MongoDBSearchOnSolrTagger;
import org.processcene.mongodb.search.MongoDarkTheme;
import org.processcene.solr.SolrTaggerSlide;
import processing.core.PImage;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/**
 * The default deck and the home for the keeper slides. The Lucene slides need no external services;
 * the MongoDB and Solr sections are added only when MONGODB_URI is set / Solr answers on localhost:8983.
 * Slides gathered from FundamentalsCene (title, vectors, analyzer recipes) on 2026-12-11 and from
 * ShowAndTellPresentation on 2026-12-14. "DUP-ISH" comments mark near-duplicates to de-dupe by hand.
 */
public class Demo extends ProcessCene {

  // Placed in setup(), where loadImage works: the splash after the title, the table of contents after the outline
  private Slide title_slide;
  private Slide outline_slide;

  private static DocumentAvatar doc(int i, String title) {
    Map<String, Object> doc = new HashMap<>();
    doc.put("id", i);
    doc.put("title", title);
    doc.put("type", "doc");
    return new DocumentAvatar(doc);
  }

  /** Documents d1, d2, ... with these titles. */
  private static List<DocumentAvatar> docs(String... titles) {
    List<DocumentAvatar> documents = new ArrayList<>();
    for (int i = 0; i < titles.length; i++) documents.add(doc(i + 1, titles[i]));
    return documents;
  }

  public Demo() {
    super();

    MongoDarkTheme dark = new MongoDarkTheme();
    dark.backdrop_galaxy = true;
    setTheme(dark);
//    setTheme(new MongoTheme());  // classic light look
    window_title_prefix = "ProcessCene";

    // ---- DUP-ISH: title slides (+ ShowAndTell's "Atlas Search" splash, added in setup()) ----
    add(title_slide = new GalaxyTitleSlide("Search Fundamentals", "PROCESSCENE  ×  APACHE LUCENE",
        "SEARCH", "FUNDAMENTALS.",
        "How text becomes tokens, and vectors become neighbors.",
        "analyzers  ·  tokens  ·  vector similarity", 1400).setShowOnTOC(false));
    // (+ a Table of Contents after this outline, added in setup())
    add(outline_slide = new BulletPointsSlide("Show and Tell Outline",
        new String[]{"Show", "Tell"}).setShowOnTOC(false));

    add(new LoveLuceneSlide());  // (ShowAndTell had the same slide last; one copy kept)
    add(new AboutProcessCeneSlide("About"));

    // ---- DUP-ISH: inverted index over two document sets, three analyzers ----
    List<DocumentAvatar> documents = docs("Foo Bar Baz", "Everyone was kung foo fighting", "Foo get about it");
    List<DocumentAvatar> show_and_tell_docs = docs("Show and Tell Document 1", "Show and Tell Document 2",
        "DR: Show and Tell Session", "Showing and Telling: ProcessCene");
    add(new InvertedIndexSlide("Inverted Index", documents));
    add(new InvertedIndexSlide("Inverted Index: Standard analyzer", show_and_tell_docs, "lucene.standard"));
    add(new InvertedIndexSlide("Inverted Index: English analyzer", show_and_tell_docs, "lucene.english"));

    add(new DocumentsSlide("Documents", new LuceneAdapter(documents)));

    // ---- DUP-ISH: analysis overviews ----
    LuceneAnalyzer lucene_analyzers = new LuceneAnalyzer();
    add(new AllAnalyzersSlide("Analysis", lucene_analyzers, "Here is a text string"));
    add(new AllAnalyzersSlide("Analysis Overview", lucene_analyzers, "Let's Analyze: AtlasSearch"));

    // ---- query parsing, scoring ----
    add(new QueryParsingSlide("Query Parsing"));
    add(new SimilaritySlide("Similarity"));

    // ---- vectors ----
    List<float[]> vectors = new ArrayList<>();
    vectors.add(new float[]{0.57f, 0.2f});
    vectors.add(new float[]{0.49f, 0.87f});
    vectors.add(new float[]{0.23f, 0.17f});
    vectors.add(new float[]{-0.77f, 0.11f});
    vectors.add(new float[]{0.24f, 0.66f});

    // Chosen so the two nearest to the query differ completely by similarity function:
    // Euclidean (distance) picks d5, d1; cosine (angle) picks d3, d2.
    add(new VectorSearchSlide("Vectors", vectors, new float[]{0.5f, 0.5f}));

    // ---- analyzer recipes: each next to lucene.keyword and lucene.standard ----
    LinkedHashMap<String, Analyzer> basic_analyzers = new LinkedHashMap<>();
    basic_analyzers.put("lucene.keyword", new KeywordAnalyzer());
    basic_analyzers.put("lucene.standard", new StandardAnalyzer());

    Analyzer custom_ngramtokenizer = new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        NGramTokenizer tokenizer = new NGramTokenizer(6, 6);
        return new Analyzer.TokenStreamComponents(tokenizer);
      }
    };
    Analyzer autocomplete_default = new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        StandardTokenizer tokenizer = new StandardTokenizer();
        ShingleFilter sf = new ShingleFilter(tokenizer, 2, 3);
        sf.setOutputUnigramsIfNoShingles(true);
        LowerCaseFilter lcf = new LowerCaseFilter(sf);
        EdgeNGramTokenFilter edges = new EdgeNGramTokenFilter(lcf, 2, 5, true);
        return new Analyzer.TokenStreamComponents(tokenizer, edges);
      }
    };
    Analyzer autocomplete_standardngrams = new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        StandardTokenizer tokenizer = new StandardTokenizer();
        ShingleFilter sf = new ShingleFilter(tokenizer, 2, 3);
        sf.setOutputUnigramsIfNoShingles(true);
        LowerCaseFilter lcf = new LowerCaseFilter(sf);
        NGramTokenFilter ngrams = new NGramTokenFilter(lcf, 6, 6, true);
        return new Analyzer.TokenStreamComponents(tokenizer, ngrams);
      }
    };
    Analyzer custom_standardngrams = new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        StandardTokenizer tokenizer = new StandardTokenizer();
        tokenizer.setMaxTokenLength(StandardTokenizer.MAX_TOKEN_LENGTH_LIMIT);

        LowerCaseFilter lcf = new LowerCaseFilter(tokenizer);
        return new Analyzer.TokenStreamComponents(tokenizer, new NGramTokenFilter(lcf, 6, 6, true));
      }
    };
    Analyzer opensearch_wildcard = new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        Tokenizer tokenizer = new WildcardFieldTokenizer();
        return new Analyzer.TokenStreamComponents(tokenizer);
      }
    };

    LinkedHashMap<String, Analyzer> a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.ngramtokenizer", custom_ngramtokenizer);
    add(new AllAnalyzersSlide("custom.ngramtokenizer", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.default", autocomplete_default);
    add(new AllAnalyzersSlide("autocomplete.default", new LuceneTextAnalyzers(a_config), "la amante me agarro de niñera"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.default", autocomplete_default);
    add(new AllAnalyzersSlide("autocomplete.default", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.standardngrams", autocomplete_standardngrams);
    add(new AllAnalyzersSlide("autocomplete.standardngrams", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.standardngrams", custom_standardngrams);
    add(new AllAnalyzersSlide("custom.standardngrams", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("opensearch.wildcard", opensearch_wildcard);
    add(new AllAnalyzersSlide("opensearch.wildcard", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.magnet", new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String fieldName) {
        Tokenizer tokenizer = new PatternTokenizer(Pattern.compile("(needle)"), 1);
        return new Analyzer.TokenStreamComponents(tokenizer);
      }
    });
    add(new AllAnalyzersSlide("custom.magnet", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.keyword_ngrams", new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        Tokenizer tokenizer = new KeywordTokenizer();
        return new Analyzer.TokenStreamComponents(tokenizer, new NGramTokenFilter(tokenizer, 1, 7, true));
      }

      @Override
      protected Reader initReader(String fieldName, Reader reader) {
        return new PatternReplaceCharFilter(Pattern.compile("(-)"), "", reader);
      }
    });
    add(new AllAnalyzersSlide("custom.keyword_ngrams", new LuceneTextAnalyzers(a_config), "PDQ-3655"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.right_edges", new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        Tokenizer tokenizer = new KeywordTokenizer();
        ReverseStringFilter rsf1 = new ReverseStringFilter(tokenizer);
        EdgeNGramTokenFilter edges = new EdgeNGramTokenFilter(rsf1, 1, 7, true);
        ReverseStringFilter rsf2 = new ReverseStringFilter(edges);
        return new Analyzer.TokenStreamComponents(tokenizer, rsf2);
      }

      @Override
      protected Reader initReader(String fieldName, Reader reader) {
        return new PatternReplaceCharFilter(Pattern.compile("(-)"), "", reader);
      }
    });
    add(new AllAnalyzersSlide("custom.right_edges", new LuceneTextAnalyzers(a_config), "PDQ-3655"));

    // custom.right_edges as a MongoDB Search custom analyzer definition:
//    {
//      "name": "clean_rev_edge",
//      "charFilters": [{"type": "mapping", "mappings": {"-": "", " ": ""}}],
//      "tokenizer": {"type": "keyword"},
//      "tokenFilters": [
//        {"type": "reverse"},
//        {"type": "edgeGram", "minGram": 1, "maxGram": 7},
//        {"type": "reverse"}
//      ]
//    },

    // ---- MongoDB and Solr: only when they're there, so the deck still runs with no services ----
    boolean has_mongodb = MongoDBSearchAdapter.uriFromEnv() != null;
    boolean has_solr = solrAnswers();
    MongoDBSearchAdapter movies = has_mongodb ? new MongoDBSearchAdapter("sample_mflix", "movies") : null;

    if (has_mongodb) {
      var request_sets = load_search_request_sets("relevancy_evolution.json");
      for (String q : List.of("purple rain", "the purple rain")) {
        add(new TopDocsSlide("Top Docs: " + q, movies, request_sets.get(q)));
      }
    }
    if (has_solr) {
      add(new SolrTaggerSlide("Solr Tagger on geonames", "geonames", List.of("Hello, from Charlottesville!")));
      // Needs a "tagger" collection of movie names; bin/install only sets up geonames
      add(new SolrTaggerSlide("Solr Tagger on Movies", "tagger", List.of("Drama movies with Keanu Reeves")));
    }
    if (has_mongodb && has_solr) {
      add(new MongoDBSearchOnSolrTagger("MongoDB Search on Solr Tagger", movies));
    }

    // Scratch: more strings worth running through the analyzers
//    LuceneAnalyzer analyzer = new LuceneAnalyzer();
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "좋은 아침이에요"));
//    // 友達と公園にアイスクリムを食べに行きます
//    // And then: 友だちと公園にアイスクリムを食べに行きます
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "友達と公園にアイスクリムを食べに行きます"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "友だちと公園にアイスクリムを食べに行きます"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "寿司とお水を食べたい"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "bob@examplecorp.com"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "電車の中ではあの知らない人はカーネルおじさんみたいです"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "牛乳"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "ぎゅうにゅう"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "寿司と水"));
//    add(new AllAnalyzersSlide("all", analyzer, "hay hay hay hay needle hay hay hay hay"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "Nike Air Jordans"));
//    add(new AllAnalyzersSlide("Allyzers", analyzer, "/search-fundamentals-nyclocal-20250917-new-york"));
  }

  @Override
  public void setup() {
    // These slides need loadImage, which needs the window; the ToC lists every slide, so it goes in last
    slides.add(slides.indexOf(title_slide) + 1, new SplashSlide("Atlas Search", theme.color_by_name("lavender"),
        loadImage(getFilePathFromResources("mongodb-assets/Search/Technical_ATLAS_Search10x.png"))).setShowOnTOC(false));

    PImage toc_bullet = loadImage(getFilePathFromResources("Assets/normal/General_ACTION_Favorite_Inverted10x.png"));
    toc_bullet.resize(50, 0);
    slides.add(slides.indexOf(outline_slide) + 1, new TableOfContentsSlide(slides, toc_bullet));

    super.setup();
  }

  /** Solr up on localhost:8983, or SOLR_URL (where SolrTagger looks)? A quick check, so a missing Solr costs ~1s, not a hang. */
  private static boolean solrAnswers() {
    try {
      HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
      HttpRequest request = HttpRequest.newBuilder(URI.create(org.processcene.solr.SolrConfig.baseUrl() + "/solr/admin/info/health"))
          .timeout(Duration.ofSeconds(2)).build();
      return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
    } catch (IOException | InterruptedException e) {
      return false;
    }
  }

  public static void main(String[] args) {
    ProcessCene.run(Demo.class.getName());
  }

  /** A TextAnalyzer over a named, ordered set of Lucene Analyzers. */
  private class LuceneTextAnalyzers extends TextAnalyzer {

    private final LinkedHashMap<String, Analyzer> analyzer_map;

    public LuceneTextAnalyzers(LinkedHashMap<String, Analyzer> analyzer_map) {
      this.analyzer_map = analyzer_map;
    }

    @Override
    protected List<Map<String, Object>> analyzeString(String analyzer_name, String text) {
      if (!analyzer_map.containsKey(analyzer_name)) {
        throw new RuntimeException("Unknown analyzer: " + analyzer_name);
      }
      Analyzer analyzer = analyzer_map.get(analyzer_name);

      List<Map<String, Object>> token_list = new ArrayList<>();

      try (TokenStream ts = analyzer.tokenStream("myfield", text)) {
        OffsetAttribute offsets = ts.addAttribute(OffsetAttribute.class);
        CharTermAttribute term = ts.addAttribute(CharTermAttribute.class);
        TermToBytesRefAttribute bytes = ts.addAttribute(TermToBytesRefAttribute.class);
        PositionIncrementAttribute position_increment = ts.addAttribute(PositionIncrementAttribute.class);
        PositionLengthAttribute position_length = ts.addAttribute(PositionLengthAttribute.class);
        TypeAttribute type = ts.addAttribute(TypeAttribute.class);
        TermFrequencyAttribute term_frequency = ts.addAttribute(TermFrequencyAttribute.class);

        ts.reset(); // Resets this stream to the beginning. (Required)
        while (ts.incrementToken()) {
          // TODO: Consider formalizing this into a class so all implementations can have the same `Token` class
          HashMap<String, Object> token = new HashMap<String, Object>();
          token.put("term", new String(term.buffer(), 0, term.length()));
          token.put("bytes", "[xxx]");
          token.put("start_offset", offsets.startOffset());
          token.put("end_offset", offsets.endOffset());
          token.put("position_increment", position_increment.getPositionIncrement());
          token.put("position_length", position_length.getPositionLength());
          token.put("type", type.type());
          token.put("term_frequency", term_frequency.getTermFrequency());
          token_list.add(token);
        }
        ts.end();   // Perform end-of-stream operations, e.g. set the final offset.
      } catch (Exception e) {
        System.out.println("Exception: " + e);
      }

      return token_list;
    }

    @Override
    protected List<String> getAnalyzerNames() {
      return analyzer_map.keySet().stream().toList();
    }
  }

  /** Emulates OpenSearch's wildcard field: sliding 3-character grams over the whole input. */
  static final class WildcardFieldTokenizer extends Tokenizer {
    private final CharTermAttribute charTermAttribute = addAttribute(CharTermAttribute.class);
    private int NGRAM_SIZE = 3;
    private final char[] buffer = new char[NGRAM_SIZE]; // Ring buffer for up to 3 chars
    private int offset = NGRAM_SIZE - 1; // next position in buffer to store next input char

    @Override
    public void reset() throws IOException {
      super.reset();
      for (int i = 0; i < NGRAM_SIZE - 1; i++) {
        buffer[i] = 0;
      }
    }

    @Override
    public boolean incrementToken() throws IOException {
      // Not in the copied OpenSearch code. Without it, the position increment of 0 that end() sets
      // carries into the next analysis of this reused tokenizer, and every gram looks stacked at one position.
      clearAttributes();
      charTermAttribute.setLength(NGRAM_SIZE);
      int c = input.read();
      c = c == -1 ? 0 : c;

      buffer[offset++ % NGRAM_SIZE] = (char) c;
      boolean has_next = false;
      for (int i = 0; i < NGRAM_SIZE; i++) {
        char curChar = buffer[(offset + i) % NGRAM_SIZE];
        charTermAttribute.buffer()[i] = curChar;
        has_next |= curChar != 0;
      }

      return has_next;
    }
  }
}
