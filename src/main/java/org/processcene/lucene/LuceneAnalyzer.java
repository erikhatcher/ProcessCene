package org.processcene.lucene;

import com.ibm.icu.text.Transliterator;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.CharArraySet;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.TokenFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.Tokenizer;
import org.apache.lucene.analysis.cjk.CJKAnalyzer;
import org.apache.lucene.analysis.core.KeywordAnalyzer;
import org.apache.lucene.analysis.core.KeywordTokenizer;
import org.apache.lucene.analysis.core.SimpleAnalyzer;
import org.apache.lucene.analysis.core.WhitespaceAnalyzer;
import org.apache.lucene.analysis.core.WhitespaceTokenizer;
import org.apache.lucene.analysis.email.UAX29URLEmailAnalyzer;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.icu.ICUTransformFilter;
import org.apache.lucene.analysis.ja.JapaneseAnalyzer;
import org.apache.lucene.analysis.ja.JapaneseCompletionFilter;
import org.apache.lucene.analysis.ja.JapaneseReadingFormFilter;
import org.apache.lucene.analysis.ja.JapaneseTokenizer;
import org.apache.lucene.analysis.ko.KoreanAnalyzer;
import org.apache.lucene.analysis.miscellaneous.WordDelimiterGraphFilter;
import org.apache.lucene.analysis.ngram.EdgeNGramTokenFilter;
import org.apache.lucene.analysis.ngram.NGramTokenFilter;
import org.apache.lucene.analysis.ngram.NGramTokenizer;
import org.apache.lucene.analysis.pattern.PatternReplaceFilter;
import org.apache.lucene.analysis.pattern.PatternTokenizer;
import org.apache.lucene.analysis.phonetic.DaitchMokotoffSoundexFilter;
import org.apache.lucene.analysis.shingle.ShingleFilter;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.analysis.standard.StandardTokenizer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.analysis.tokenattributes.OffsetAttribute;
import org.apache.lucene.analysis.tokenattributes.PositionIncrementAttribute;
import org.apache.lucene.analysis.tokenattributes.PositionLengthAttribute;
import org.apache.lucene.analysis.tokenattributes.TermFrequencyAttribute;
import org.apache.lucene.analysis.tokenattributes.TermToBytesRefAttribute;
import org.apache.lucene.analysis.tokenattributes.TypeAttribute;
import org.processcene.TextAnalyzer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.apache.lucene.analysis.miscellaneous.WordDelimiterGraphFilter.GENERATE_NUMBER_PARTS;
import static org.apache.lucene.analysis.miscellaneous.WordDelimiterGraphFilter.GENERATE_WORD_PARTS;
import static org.apache.lucene.analysis.miscellaneous.WordDelimiterGraphFilter.SPLIT_ON_CASE_CHANGE;
import static org.apache.lucene.analysis.miscellaneous.WordDelimiterGraphFilter.SPLIT_ON_NUMERICS;

public class LuceneAnalyzer extends TextAnalyzer {

  // lol, this calls for a NamedList instead :)
  private List<String> analyzer_names = new ArrayList<String>();
  private List<Analyzer> analyzers = new ArrayList<Analyzer>();

  public LuceneAnalyzer() {
    analyzer_names.add("lucene.keyword");
    analyzers.add(new KeywordAnalyzer());

    analyzer_names.add("lucene.standard");
    analyzers.add(new StandardAnalyzer());

//    analyzer_names.add("lucene.kuromoji");
//    analyzers.add(new JapaneseAnalyzer());
//
//    analyzer_names.add("custom.japanese.to_katakana");
//    analyzers.add(
//        new Analyzer() {
//          @Override
//          protected TokenStreamComponents createComponents(String fieldName) {
//            Tokenizer tokenizer =
//                new JapaneseTokenizer(null, true, JapaneseTokenizer.Mode.SEARCH);
//
//            TokenFilter filter = new ICUTransformFilter(tokenizer, Transliterator.getInstance("Hiragana-Katakana"));
//
//            return new TokenStreamComponents(
//                tokenizer, new JapaneseReadingFormFilter(filter, false));
//          }
//        }
////        new JapaneseAnalyzer(null, JapaneseTokenizer.Mode.EXTENDED, new CharArraySet(0,true), new HashSet<String>())
//    );
//
//    analyzer_names.add("custom.japanese.to_romaji");
//    analyzers.add(
//        new Analyzer() {
//          @Override
//          protected TokenStreamComponents createComponents(String fieldName) {
//            Tokenizer tokenizer =
//                new JapaneseTokenizer(null, true, JapaneseTokenizer.Mode.SEARCH);
//            TokenFilter filter = new ICUTransformFilter(tokenizer, Transliterator.getInstance("Hiragana-Katakana"));
//            return new TokenStreamComponents(
//                tokenizer, new JapaneseReadingFormFilter(filter, true));
//          }
//        }
//    );


//    analyzer_names.add("UAX29URLEmail");
//    analyzers.add(new UAX29URLEmailAnalyzer());

//    analyzer_names.add("lucene.korean");
//    analyzers.add(new CJKAnalyzer());
//
//    analyzer_names.add("lucene.nori");
//    analyzers.add(new KoreanAnalyzer());

    // CJKAnalyzer
    // KoreanAnalyzer


//    analyzer_names.add("Simple");
//    analyzers.add(new SimpleAnalyzer());
//
//    analyzer_names.add("Whitespace");
//    analyzers.add(new WhitespaceAnalyzer());
//
//    analyzer_names.add("lucene.english");
//    analyzers.add(new EnglishAnalyzer());
//
//    analyzer_names.add("date_pattern");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String fieldName) {
//        Tokenizer tokenizer = new PatternTokenizer(Pattern.compile("(\\d{8})"), 1);
//        return new Analyzer.TokenStreamComponents(tokenizer);
//      }
//    });



//    analyzer_names.add("CJK");
//    analyzers.add(new CJKAnalyzer());
//
//    analyzer_names.add("UAX29URLEmail");
//    analyzers.add(new UAX29URLEmailAnalyzer());

//    analyzer_names.add("WordDelimiter");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String s) {
//        Tokenizer tokenizer = new StandardTokenizer();
//        int flags =
//            GENERATE_WORD_PARTS | GENERATE_NUMBER_PARTS | SPLIT_ON_CASE_CHANGE | SPLIT_ON_NUMERICS;
//        return new Analyzer.TokenStreamComponents(tokenizer, new WordDelimiterGraphFilter(tokenizer, flags, null));
//      }
//    });

//    analyzer_names.add("standard+daitchMokotoffSoundex");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String fieldName) {
//        Tokenizer tokenizer = new StandardTokenizer();
//        return new Analyzer.TokenStreamComponents(tokenizer, new DaitchMokotoffSoundexFilter(tokenizer, true));
//      }
//    });

//    analyzer_names.add("Phonetic");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String fieldName) {
//        Tokenizer tokenizer = new StandardTokenizer();
//        return new Analyzer.TokenStreamComponents(tokenizer, new PhoneticFilter(tokenizer, new DoubleMetaphone(), false));
//      }
//    });

//    analyzer_names.add("StandardEdgeNGram");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String s) {
//        Tokenizer tokenizer = new StandardTokenizer();
//        return new Analyzer.TokenStreamComponents(tokenizer, new EdgeNGramTokenFilter(tokenizer, 2, 15, true));
//      }
//    });

//    analyzer_names.add("standard_shingled");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String s) {
//        Tokenizer tokenizer = new StandardTokenizer();
//        ShingleFilter sf = new ShingleFilter(tokenizer, 3);
//        sf.setTokenSeparator(" ");
//        return new Analyzer.TokenStreamComponents(tokenizer, sf);
//      }
//    });

    //
//    analyzer_names.add("WhitespaceIsolator");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String s) {
//        Tokenizer tokenizer = new KeywordTokenizer();
//        return new Analyzer.TokenStreamComponents(tokenizer, new PatternReplaceFilter(tokenizer, Pattern.compile("^.*(\\W).*$"),"WHITESPACE_TOKEN",true));
//      }
//    });
//
    // The tokenizer-based counterpart of StandardNGram below: same 2-15 grams, lowercased, but each gram
    // gets its own offsets (NGramTokenFilter gives every gram its word's offsets). Grams stay within
    // runs of letters/digits, so they don't span spaces or punctuation.
    analyzer_names.add("NGramTokenizer");
    analyzers.add(new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        NGramTokenizer tokenizer = new NGramTokenizer(2, 15) {
          @Override
          protected boolean isTokenChar(int chr) {
            return Character.isLetterOrDigit(chr);
          }
        };
        return new Analyzer.TokenStreamComponents(tokenizer, new LowerCaseFilter(tokenizer));
      }
    });

    analyzer_names.add("StandardNGram");
    analyzers.add(new Analyzer() {
      @Override
      protected TokenStreamComponents createComponents(String s) {
        StandardTokenizer tokenizer = new StandardTokenizer();
        tokenizer.setMaxTokenLength(StandardTokenizer.MAX_TOKEN_LENGTH_LIMIT);

        LowerCaseFilter lcf = new LowerCaseFilter(tokenizer);
        return new Analyzer.TokenStreamComponents(tokenizer, new NGramTokenFilter(lcf, 2, 15, true));
      }
    });

    /*
       This emulates the default `autocomplete` index analysis
     */
//    analyzer_names.add("autocomplete");
//    analyzers.add(new Analyzer() {
//      @Override
//      protected TokenStreamComponents createComponents(String s) {
//        StandardTokenizer tokenizer = new StandardTokenizer();
//        ShingleFilter sf = new ShingleFilter(tokenizer, 2,3);
//        sf.setOutputUnigramsIfNoShingles(true);
//        LowerCaseFilter lcf = new LowerCaseFilter(sf);
//        EdgeNGramTokenFilter edges = new EdgeNGramTokenFilter(lcf, 2, 5, true);
//        return new Analyzer.TokenStreamComponents(tokenizer, edges);
//      }
//    });
  }

  @Override
  public List<Map<String, Object>> analyzeString(String analyzer_name, String text) {
    if (!analyzer_names.contains(analyzer_name)) {
      throw new RuntimeException("Unknown analyzer: " + analyzer_name);
    }
    Analyzer analyzer = analyzers.get(analyzer_names.indexOf(analyzer_name));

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
        // Use AttributeSource.reflectAsString(boolean)
        // for token stream debugging.
        // println("token: " + ts.reflectAsString(true));
        // token: org.apache.lucene.analysis.tokenattributes.CharTermAttribute#term=goes
        //        org.apache.lucene.analysis.tokenattributes.TermToBytesRefAttribute#bytes=[67 6f 65 73]
        //        org.apache.lucene.analysis.tokenattributes.OffsetAttribute#startOffset=10
        //        org.apache.lucene.analysis.tokenattributes.OffsetAttribute#endOffset=14
        //        org.apache.lucene.analysis.tokenattributes.PositionIncrementAttribute#positionIncrement=1
        //        org.apache.lucene.analysis.tokenattributes.PositionLengthAttribute#positionLength=1
        //        org.apache.lucene.analysis.tokenattributes.TypeAttribute#type=<ALPHANUM>
        //        org.apache.lucene.analysis.tokenattributes.TermFrequencyAttribute#termFrequency=1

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

  public Analyzer getAnalyzer(String name) {
    // TODO: make analyzers a HashMap<name,Analyzer> instead of parallel Lists
    int index = analyzer_names.indexOf(name);
    if (index >= 0) return analyzers.get(index);

    // Available by name, but not listed in getAnalyzerNames() (so AllyzersSlide doesn't grow a row).
    // "Standard" and "English" are the names older decks still pass.
    switch (name) {
      case "Standard":
        return getAnalyzer("lucene.standard");
      case "lucene.english":
      case "English":
        return new EnglishAnalyzer();
    }

    throw new IllegalArgumentException("Unknown analyzer: " + name + " (known: " + analyzer_names + ", lucene.english)");
  }

  @Override
  public List<String> getAnalyzerNames() {
    return analyzer_names;
  }


}
