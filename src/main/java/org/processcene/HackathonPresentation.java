package org.processcene;

import org.processcene.core.*;
import org.processcene.lucene.FieldStorageSlide;
import org.processcene.lucene.LuceneAnalyzer;
import org.processcene.mongodb.search.MongoTheme;
import processing.core.PImage;

/**
 * An uber collection of all cool slides to present at the end
 */
public class HackathonPresentation extends ProcessCene {

  public HackathonPresentation(String[] texts_to_analyze) {
    super();

    setTheme(new MongoTheme());

    add(new BulletPointsSlide("Strings to analyze", texts_to_analyze));
    for (String s : texts_to_analyze) {
      add(new AllyzersSlide("Analysis: " + s, new LuceneAnalyzer(), s));

      add(new FieldStorageSlide("Keyword", s, new LuceneAnalyzer().getAnalyzer("lucene.keyword")));
      add(new FieldStorageSlide("Standard", s, new LuceneAnalyzer().getAnalyzer("lucene.standard")));
      add(new FieldStorageSlide("StandardNGram", s, new LuceneAnalyzer().getAnalyzer("StandardNGram")));
    }

  }

  public static void main(String[] args) {
    // Each command-line argument is a string to analyze; see bin/processcene
    ProcessCene.run(new HackathonPresentation(args));
  }
}
