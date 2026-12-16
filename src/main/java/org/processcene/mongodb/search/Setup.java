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
 * SetupDeck ({@code bin/processcene setup}) runs it with a progress bar and live status; this class is
 * also the headless, command-line way:
 * <pre>
 *   bin/processcene org.processcene.mongodb.search.Setup entities [uri] [--force]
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
public class Setup {
  /** Where a setup reports what it's doing: steps for a progress bar, and lines of detail. */
  public interface Progress {
    void step(int n, int total, String what);

    void log(String line);

    /** Prints to stdout, for the command line. */
    Progress CONSOLE = new Progress() {
      public void step(int n, int total, String what) { System.out.println("[" + n + "/" + total + "] " + what); }
      public void log(String line) { System.out.println("  " + line); }
    };
  }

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
          usage: Setup <target> [uri] [--force]   (or bin/processcene setup, for the deck)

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

    entities(uri, force, Progress.CONSOLE);
  }

  /** The entities setup against this URI's cluster (see the class comment), reporting to progress. */
  public static void entities(String uri, boolean force, Progress progress) throws IOException, InterruptedException {
    int total = force ? 7 : 6;
    int n = 0;
    progress.step(++n, total, "Connecting");
    try (MongoClient client = MongoDBSearchAdapter.createClient(uri)) {
      MongoDatabase db = client.getDatabase(DATABASE);
      MongoCollection<Document> movies = db.getCollection("movies");
      MongoCollection<Document> entities = db.getCollection(ENTITIES);
      String ns = entities.getNamespace().getFullName();

      long movie_count = movies.estimatedDocumentCount();
      if (movie_count == 0) {
        throw new IllegalStateException(db.getName() + ".movies is empty: load the sample data first");
      }
      progress.log(db.getName() + ".movies: " + movie_count + " movies");
      if (force) {
        progress.step(++n, total, "Dropping " + ns + " (and its search indexes)");
        entities.drop();
      }

      long count = entities.estimatedDocumentCount();
      Document pipelines = resource("entities_pipelines.json").get("pipelines", Document.class);
      for (String name : pipelines.keySet()) {
        progress.step(++n, total, "Merging " + name + " into " + ns);
        if (count > 0) {
          progress.log(ns + " already has " + count + " entities; leaving them (force to reload)");
          continue;
        }
        long start = System.currentTimeMillis();
        List<Document> pipeline = new ArrayList<>(pipelines.getList(name, Document.class));
        pipeline.add(new Document("$merge", new Document("into", ENTITIES)));
        movies.aggregate(pipeline).toCollection();
        progress.log(name + " merged: " + (System.currentTimeMillis() - start) + "ms");
      }
      if (count == 0) progress.log(ns + ": " + entities.countDocuments() + " entities");

      progress.step(++n, total, "Creating search index \"" + ENTITIES_INDEX + "\" and waiting until it's queryable");
      if (searchIndex(entities, ENTITIES_INDEX) != null) {
        progress.log("Search index \"" + ENTITIES_INDEX + "\" already exists on " + ns);
      } else {
        entities.createSearchIndex(ENTITIES_INDEX, resource("entities_index_config.json"));
        progress.log("Created search index \"" + ENTITIES_INDEX + "\" on " + ns);
      }
      awaitQueryable(entities, ENTITIES_INDEX, progress);
    }
  }

  /** A one-line summary of the entities setup on this URI's cluster, e.g. "58405 entities, entities_index READY". */
  public static String entitiesStatus(String uri) {
    try (MongoClient client = MongoDBSearchAdapter.createClient(uri)) {
      MongoCollection<Document> entities = client.getDatabase(DATABASE).getCollection(ENTITIES);
      long count = entities.estimatedDocumentCount();
      Document index = searchIndex(entities, ENTITIES_INDEX);
      return count + " entities, " + ENTITIES_INDEX + " " + (index == null ? "missing"
          : index.getString("status") + (Boolean.TRUE.equals(index.getBoolean("queryable")) ? "" : " (not queryable)"));
    }
  }

  /** Polls until the index is queryable, reporting each status change. */
  private static void awaitQueryable(MongoCollection<Document> coll, String name, Progress progress) throws InterruptedException {
    long deadline = System.currentTimeMillis() + INDEX_TIMEOUT_MS;
    String last = null;
    while (true) {
      Document index = searchIndex(coll, name);
      String status = (index == null) ? "MISSING" : index.getString("status");
      if (!status.equals(last)) progress.log("\"" + name + "\" status: " + status);
      last = status;
      if (index != null && Boolean.TRUE.equals(index.getBoolean("queryable"))) {
        progress.log("\"" + name + "\" is ready");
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
