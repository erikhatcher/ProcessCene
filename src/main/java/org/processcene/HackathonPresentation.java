package org.processcene;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.processcene.core.*;
import org.processcene.lucene.FieldStorageSlide;
import org.processcene.lucene.LuceneAnalyzer;
import org.processcene.mongodb.search.FacetsSlide;
import org.processcene.mongodb.search.MongoDBSearchAdapter;
import org.processcene.mongodb.search.MongoTheme;
import org.processcene.solr.SolrTaggerSlide;
import processing.core.PImage;

import java.util.Arrays;
import java.util.List;

/**
 * An uber collection of all cool slides to present at the end
 */
public class HackathonPresentation extends ProcessCene {

  public HackathonPresentation(String[] texts_to_analyze) {
    super();

//    setTheme(new MongoTheme());

    MongoDBSearchAdapter movies_adapter = new MongoDBSearchAdapter("sample_mflix", "movies");
    List<Bson> facet_query = Arrays.asList(new Document("$search",
              new Document("index", "movies_index")
              .append("facet",
                  new Document("operator",
                      new Document("phrase",
                          new Document("path", "cast")
                              .append("query", "keanu reeves")))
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
        add(new AllyzersSlide("Analysis: " + s, lucene_analyzers, s));
        add(new FieldStorageSlide("Keyword", s, lucene_analyzers, "lucene.keyword"));
        add(new FieldStorageSlide("Standard", s, lucene_analyzers, "lucene.standard"));
        add(new FieldStorageSlide("StandardNGram", s, lucene_analyzers, "StandardNGram"));
      }
    }

    add(new SimilaritySlide("Similarity"));
  }

  public static void main(String[] args) {
    // Each command-line argument is a string to analyze; see bin/processcene
    ProcessCene.run(new HackathonPresentation(args));
  }
}
