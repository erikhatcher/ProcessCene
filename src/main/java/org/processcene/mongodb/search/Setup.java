package org.processcene.mongodb.search;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Creates the data and search indexes that some slides need, from sample data that's already loaded.
 * <pre>
 *   bin/processcene setup entities [uri] [--force]
 * </pre>
 * <b>entities</b>: the as-you-type suggestions setup of examples/movies in
 * https://github.com/mongodb-developer/mongodb-search-as-you-type-suggest (Erik Hatcher), done the way
 * its setup.js does it. Three aggregations over sample_mflix.movies (cast, genres, titles, each with a
 * weight) are $merge'd into sample_mflix.entities, then the "entities_index" search index is created from
 * the repo's entities_index_config.json, and Setup waits until it's queryable. Used by AsYouTypeSlide.
 * <p>
 * The pipelines and index definition are resources (entities_pipelines.json, entities_index_config.json).
 * Whatever already exists is left alone: an existing collection isn't reloaded, an existing index isn't
 * recreated. --force drops the entities collection first (with any search indexes on it) and rebuilds
 * both. The URI defaults to $MONGODB_URI.
 */
// TODO: consider deck-ifying Setup, folding in bin/install's steps too (MongoDB Community + Search, Solr,
//  the Solr tagger), so every setup step can run through a deck with pretty status and output.
public class Setup {
  public static final String DATABASE = "sample_mflix";
  public static final String ENTITIES = "entities";
  public static final String ENTITIES_INDEX = "entities_index";

  private static final long INDEX_TIMEOUT_MS = 10 * 60 * 1000;
  private static final long POLL_MS = 3000;

  public static void main(String[] args) throws Exception {
    List<String> rest = new ArrayList<>(Arrays.asList(args));
    boolean force = rest.remove("--force");
    if (rest.isEmpty() || !rest.get(0).equals(ENTITIES)) {
      System.err.println("""
          usage: processcene setup <target> [uri] [--force]

          targets:
            entities   as-you-type suggestions (AsYouTypeSlide): build sample_mflix.entities from
                       sample_mflix.movies (cast, genres and titles, each with a weight), then its
                       "entities_index" search index, and wait until it's queryable

          uri defaults to $MONGODB_URI. Whatever already exists is left alone; --force drops the
          collection (and its search indexes) and rebuilds it.""");
      System.exit(1);
    }
    String uri = rest.size() > 1 ? rest.get(1) : MongoDBSearchAdapter.uriFromEnv();
    if (uri == null) {
      System.err.println("setup: no URI given and MONGODB_URI is not set");
      System.exit(1);
    }

    try (MongoClient client = MongoDBSearchAdapter.createClient(uri)) {
      entities(client.getDatabase(DATABASE), force);
    }
  }

  static void entities(MongoDatabase db, boolean force) throws IOException, InterruptedException {
    MongoCollection<Document> movies = db.getCollection("movies");
    MongoCollection<Document> entities = db.getCollection(ENTITIES);
    String ns = entities.getNamespace().getFullName();

    if (movies.estimatedDocumentCount() == 0) {
      throw new IllegalStateException(db.getName() + ".movies is empty: load the sample data first");
    }
    if (force) {
      entities.drop();
      System.out.println("Dropped " + ns + " (and its search indexes)");
    }

    long count = entities.estimatedDocumentCount();
    if (count > 0) {
      System.out.println(ns + " already has " + count + " entities; leaving them (--force to reload)");
    } else {
      Document pipelines = resource("entities_pipelines.json").get("pipelines", Document.class);
      for (String name : pipelines.keySet()) {
        long start = System.currentTimeMillis();
        List<Document> pipeline = new ArrayList<>(pipelines.getList(name, Document.class));
        pipeline.add(new Document("$merge", new Document("into", ENTITIES)));
        movies.aggregate(pipeline).toCollection();
        System.out.println(" * " + name + " merged into " + ns + ": " + (System.currentTimeMillis() - start) + "ms");
      }
      System.out.println(ns + ": " + entities.countDocuments() + " entities");
    }

    if (searchIndex(entities, ENTITIES_INDEX) != null) {
      System.out.println("Search index \"" + ENTITIES_INDEX + "\" already exists on " + ns);
    } else {
      entities.createSearchIndex(ENTITIES_INDEX, resource("entities_index_config.json"));
      System.out.println("Created search index \"" + ENTITIES_INDEX + "\" on " + ns);
    }
    awaitQueryable(entities, ENTITIES_INDEX);
  }

  /** Polls until the index is queryable, printing each status change. */
  private static void awaitQueryable(MongoCollection<Document> coll, String name) throws InterruptedException {
    long deadline = System.currentTimeMillis() + INDEX_TIMEOUT_MS;
    String last = null;
    while (true) {
      Document index = searchIndex(coll, name);
      String status = (index == null) ? "MISSING" : index.getString("status");
      if (!status.equals(last)) System.out.println("  \"" + name + "\" status: " + status);
      last = status;
      if (index != null && Boolean.TRUE.equals(index.getBoolean("queryable"))) {
        System.out.println("\"" + name + "\" is ready");
        return;
      }
      if ("FAILED".equals(status)) throw new IllegalStateException("Search index \"" + name + "\" failed: " + index.toJson());
      if (System.currentTimeMillis() > deadline) {
        throw new IllegalStateException("Search index \"" + name + "\" still not queryable after "
            + INDEX_TIMEOUT_MS / 60000 + " minutes (status " + status + ")");
      }
      Thread.sleep(POLL_MS);
    }
  }

  private static Document searchIndex(MongoCollection<Document> coll, String name) {
    return coll.aggregate(List.of(new Document("$listSearchIndexes", new Document("name", name)))).first();
  }

  private static Document resource(String name) throws IOException {
    try (InputStream in = Setup.class.getClassLoader().getResourceAsStream(name)) {
      if (in == null) throw new IOException("resource not found: " + name);
      return Document.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }
  }
}
