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
import org.processcene.mongodb.search.GalaxyTitleSlide;
import org.processcene.mongodb.search.MongoDarkTheme;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.ProcessCene;
import org.processcene.lucene.VectorSearchSlide;
import processing.core.PFont;

import java.io.IOException;
import java.io.Reader;
import java.util.*;
import java.util.regex.Pattern;

/**
 * @deprecated Its slides now live in {@link Demo}, which is the no-services smoke-test deck.
 */
// TODO: remove FundamentalsCene when Hackathon is merged back to main
@Deprecated
public class FundamentalsCene extends ProcessCene {
  private List<DocumentAvatar> documents = new ArrayList<>();

  private DocumentAvatar doc(int i, String title) {
    Map<String, Object> doc = new HashMap<>();
    doc.put("id", i);
    doc.put("title", title);
    doc.put("type", "doc");
    return new DocumentAvatar(doc);
  }

  public FundamentalsCene() {
    super();

    MongoDarkTheme dark = new MongoDarkTheme();
    dark.backdrop_galaxy = true;
    setTheme(dark);
    window_title_prefix = "Search Fundamentals";

    add(new GalaxyTitleSlide("Search Fundamentals", "PROCESSCENE  ×  APACHE LUCENE",
        "SEARCH", "FUNDAMENTALS.",
        "How text becomes tokens, and vectors become neighbors.",
        "analyzers  ·  tokens  ·  vector similarity", 1400).setShowOnTOC(false));

    List<float[]> vectors = new ArrayList<>();
    vectors.add(new float[]{0.57f, 0.2f});
    vectors.add(new float[]{0.49f, 0.87f});
    vectors.add(new float[]{0.23f, 0.17f});
    vectors.add(new float[]{-0.77f, 0.11f});
    vectors.add(new float[]{0.24f, 0.66f});

    // Chosen so the two nearest to the query differ completely by similarity function:
    // Euclidean (distance) picks d5, d1; cosine (angle) picks d3, d2.
    add(new VectorSearchSlide("Vectors", vectors, new float[]{0.5f, 0.5f}));

//    add(new SolrTaggerSlide("Tagging Demo", "geonames", List.of("Im on my way to San Jose")));

    String[] fonts = PFont.list();
    System.out.println("Fonts: " + String.join(",", fonts));

    documents.add(doc(1, "Jose JOSE"));
//    documents.add(doc(1, "434-555-1212"));
//    documents.add(doc(2, "520-347-2345"));
//    documents.add(doc(3, "650-555-1212"));

//    setTheme(new MongoTheme());  // classic light look

//    add(new QueryParsingSlide("QPs"));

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
    add(new AllyzersSlide("custom.ngramtokenizer", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.4-10", autocomplete_default);
    add(new AllyzersSlide("autocomplete.default", new LuceneTextAnalyzers(a_config), "la amante me agarro de niñera"));


    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.default", autocomplete_default);
    add(new AllyzersSlide("autocomplete.default", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.default", autocomplete_default);
    add(new AllyzersSlide("autocomplete.default", new LuceneTextAnalyzers(a_config), "hayneedlehay"));


    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("autocomplete.standardngrams", autocomplete_standardngrams);
    add(new AllyzersSlide("autocomplete.standardngrams", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom_standardngrams", custom_standardngrams);
    add(new AllyzersSlide("custom.standardngrams", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("opensearch.wildcard", opensearch_wildcard);
    add(new AllyzersSlide("opensearch.wildcard", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.magnet", new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String fieldName) {
        Tokenizer tokenizer = new PatternTokenizer(Pattern.compile("(needle)"), 1);
        return new Analyzer.TokenStreamComponents(tokenizer);
      }
    });
    add(new AllyzersSlide("custom.magnet", new LuceneTextAnalyzers(a_config), "hayneedlehay"));

    a_config = new LinkedHashMap<>(basic_analyzers);
    a_config.put("custom.keyword_ngrams", new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        Tokenizer tokenizer = new KeywordTokenizer();
        return new Analyzer.TokenStreamComponents(tokenizer, new NGramTokenFilter(tokenizer, 1, 7, true));
      }

      @Override
      protected Reader initReader(String fieldName, Reader reader) {
        return new PatternReplaceCharFilter(Pattern.compile("(-)"),"", reader);
      }
    });
    add(new AllyzersSlide("custom.right_edges", new LuceneTextAnalyzers(a_config), "PDQ-3655"));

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
        return new PatternReplaceCharFilter(Pattern.compile("(-)"),"", reader);
      }
    });
    add(new AllyzersSlide("custom.right_edges", new LuceneTextAnalyzers(a_config), "PDQ-3655"));


//    {
//      "name": "clean_rev_edge",
//        "charFilters": [
//      {
//        "mappings": {
//        "-": "",
//            " ": ""
//      },
//        "type": "mapping"
//      }
//      ],
//      "tokenizer": {
//      "type": "keyword"
//    },
//      "tokenFilters": [
//      {
//        "type": "reverse"
//      },
//      {
//        "type": "edgeGram",
//          "minGram": 1,
//          "maxGram": 7
//      },
//      {
//        "type": "reverse"
//      }
//      ]
//    },

    //    LuceneAnalyzer analyzer = new LuceneAnalyzer();
//  add(new AnalysisSlide("Analysis", analyzer, "Foo Bar"));
//  for (String analyzerName : analyzer.getAnalyzerNames()) {
//    add(new InvertedIndexSlide("Inverted Index: " + analyzerName, documents, analyzerName));
//  }

//    add(new DocumentsSlide("Documents", new LuceneAdapter(documents)));
//    add(new AllyzersSlide("Allyzers", analyzer, "좋은 아침이에요"/*documents.get(0).title*/));


    // 友達と公園にアイスクリムを食べに行きます
    //And then: 友だちと公園にアイスクリムを食べに行きます

//    add(new AllyzersSlide("Allyzers", analyzer, "友達と公園にアイスクリムを食べに行きます"));
//    add(new AllyzersSlide("Allyzers", analyzer, "友だちと公園にアイスクリムを食べに行きます"));
//    add(new AllyzersSlide("Allyzers", analyzer, "寿司とお水を食べたい"));
//    add(new AllyzersSlide("Allyzers", analyzer, "bob@examplecorp.com"));
//    add(new AllyzersSlide("Allyzers", analyzer, "電車の中ではあの知らない人はカーネルおじさんみたいです"));
//    add(new AllyzersSlide("Allyzers", analyzer, "牛乳"));
//    add(new AllyzersSlide("Allyzers", analyzer, "ぎゅうにゅう"));
//    add(new AllyzersSlide("Allyzers", analyzer, "寿司と水"));

//    add(new AllyzersSlide("all", new LuceneAnalyzer(), "hay hay hay hay needle hay hay hay hay"));

//    add(new AllyzersSlide("Allyzers", analyzer, "Nike Air Jordans"));
//    add(new AllyzersSlide("Allyzers", analyzer, "/search-fundamentals-nyclocal-20250917-new-york"));
//    add (new InvertedIndexSlide("Index: lucene.keyword", documents, "Keyword"));
//    add (new InvertedIndexSlide("Index: lucene.standard", documents, "Standard"));
//    add (new InvertedIndexSlide("Index: custom.last_four", documents, "last_four"));
//
//    add(new LoveLuceneSlide());
//    add(new AboutProcessCene("About"));

  }

  public static void main(String[] args) {
    ProcessCene.run(FundamentalsCene.class.getName());
  }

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

      //System.out.println("Analyzing: " + text);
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
          // println(token);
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
