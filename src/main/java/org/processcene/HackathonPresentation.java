package org.processcene;

import org.processcene.core.*;
import org.processcene.lucene.FieldStorageSlide;
import org.processcene.lucene.LuceneAnalyzer;
import org.processcene.mongodb.search.MongoTheme;
import org.processcene.solr.SolrTaggerSlide;
import processing.core.PImage;

import java.util.List;

/**
 * An uber collection of all cool slides to present at the end
 */
public class HackathonPresentation extends ProcessCene {

  public HackathonPresentation(String[] texts_to_analyze) {
    super();

    setTheme(new MongoTheme());

    LuceneAnalyzer lucene_analyzers = new LuceneAnalyzer();

    add(new BulletPointsSlide("Strings", texts_to_analyze));

    // Needs the geonames collection in a local Solr; see bin/install solr.tagger
    add(new SolrTaggerSlide("Solr Tagger on geonames", "geonames", List.of(texts_to_analyze)));

    for (String s : texts_to_analyze) {
      if (texts_to_analyze.length > 1) {
        add(new BulletPointsSlide(s, new String[]{}));
      }
      add(new AllyzersSlide("Analysis: " + s, lucene_analyzers, s));
      add(new FieldStorageSlide("Keyword", s, lucene_analyzers, "lucene.keyword"));
      add(new FieldStorageSlide("Standard", s, lucene_analyzers, "lucene.standard"));
      add(new FieldStorageSlide("StandardNGram", s, lucene_analyzers, "StandardNGram"));
    }

    add(new SimilaritySlide("Similarity"));
  }

  public static void main(String[] args) {
    // Each command-line argument is a string to analyze; see bin/processcene
    ProcessCene.run(new HackathonPresentation(args));
  }
}
