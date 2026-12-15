package org.processcene.mongodb.search;

import org.bson.Document;
import org.processcene.core.ProcessCene;

import java.util.List;

/**
 * As-you-type suggestions: for each query, an AsYouTypeSlide typing it a character per step, then the same
 * query side by side, suggest.js's compound query vs. the autocomplete operator.
 * <p>
 * Runs against the "entities" collection and "entities_index" search index of
 * mongodb-search-as-you-type-suggest's examples/movies, which {@code bin/processcene setup entities}
 * builds from sample_mflix.movies. Uses $MONGODB_URI.
 * <pre>
 * ./gradlew run -PmainClass=org.processcene.mongodb.search.AsYouTypePresentation --args="matr 'the matrix'"
 * bin/processcene sayt matr "the matrix"
 * </pre>
 */
public class AsYouTypePresentation extends ProcessCene {

  public AsYouTypePresentation(String[] queries) {
    super();

    // As-you-type suggestions over the "entities" collection of mongodb-search-as-you-type-suggest's
    // examples/movies, on its "entities_index" search index (bin/processcene setup entities creates both).
    // The slide runs its own $search, so the adapter loads one entity rather than all ~58k as avatars.
    MongoDBSearchAdapter entities_adapter = new MongoDBSearchAdapter("sample_mflix", "entities",
        List.of(new Document("$limit", 1)));
    for (String s : queries) {
      add(new AsYouTypeSlide("as you type", entities_adapter, "compound", s));
      add(new AsYouTypeSlide("as you type", entities_adapter, "autocomplete", s));
      add(new AsYouTypeSlide("compound vs. autocomplete", entities_adapter, "compound", entities_adapter, "autocomplete", s));
    }
  }

  public static void main(String[] args) {
    ProcessCene.run(new AsYouTypePresentation(args));
  }
}
