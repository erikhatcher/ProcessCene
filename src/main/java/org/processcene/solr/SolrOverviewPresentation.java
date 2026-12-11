package org.processcene.solr;

import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;
import org.processcene.core.ConsoleOutputSlideBase;
import org.processcene.core.ProcessCene;
import org.processcene.mongodb.search.MongoTheme;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A diagnostic overview of a Solr server and one of its collections, run against a live Solr.
 * Two console slides, each step one HTTP GET and its (trimmed) JSON response:
 * <ol>
 *   <li>The server: version/JVM/mode, health, collections, and (in SolrCloud) the collection's
 *       shards and replicas and the configsets.</li>
 *   <li>The collection: ping, document count, a sample document, the fields actually in the
 *       index (Luke), the request handlers, Lucene segments, and the top values of a string
 *       field.</li>
 * </ol>
 * Usage: {@code SolrOverviewPresentation <solr url> <collection> [facet field]}
 * <p>
 * Without a facet field, the string field (single- or multi-valued) in the most documents is used.
 * <pre>
 * bin/processcene solr http://localhost:8983/solr movies
 * bin/processcene solr http://localhost:8983/solr movies genres_ss
 * </pre>
 */
public class SolrOverviewPresentation extends ProcessCene {
  private static final Duration TIMEOUT = Duration.ofSeconds(10);

  private final String solr_url;
  private final String collection;
  /** The field the last step facets on; null means pick one from Luke's field list */
  private String facet_field;
  /** The URL's path ("/solr"), to show each GET the way it appears in Solr's docs */
  private final String base_path;
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

  public SolrOverviewPresentation(String solr_url, String collection, String facet_field) {
    super();

    this.facet_field = facet_field;

    this.solr_url = solr_url.replaceAll("/+$", "");
    this.collection = collection;
    String path = URI.create(this.solr_url).getPath();
    this.base_path = (path == null) ? "" : path;

    setTheme(new MongoTheme());

    add(new ServerSlide());
    add(new CollectionSlide());
  }

  /** GET solr_url + path_and_query, parsed as a JSON object. Solr errors come back as exceptions. */
  private Document get(String path_and_query) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create(solr_url + path_and_query))
        .timeout(TIMEOUT)
        .header("Accept", "application/json")
        .GET()
        .build();
    HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
    String body = response.body();
    Document json;
    try {
      json = Document.parse(body);
    } catch (Exception e) {
      throw new Exception("HTTP " + response.statusCode() + ", not JSON: " + abbreviateString(body.strip()));
    }
    if (response.statusCode() >= 400) {
      Document error = json.get("error", Document.class);
      String message = (error != null) ? error.getString("msg") : json.toJson();
      throw new Exception("HTTP " + response.statusCode() + ": " + message);
    }
    return json;
  }

  private static String encode(String s) {
    return URLEncoder.encode(s, StandardCharsets.UTF_8);
  }

  private static String abbreviateString(String s) {
    return s.length() > 100 ? s.substring(0, 100) + "..." : s;
  }

  /**
   * One step: the GET (path and query, after the base URL) and what to make of its response.
   * The path is a Supplier so a step can depend on what an earlier step found.
   */
  private record Command(Supplier<String> path_and_query, String note, ResponseFormatter formatter) {
    Command(String path_and_query, String note, ResponseFormatter formatter) {
      this(() -> path_and_query, note, formatter);
    }
  }

  @FunctionalInterface
  private interface ResponseFormatter {
    Object format(Document response) throws Exception;
  }

  /**
   * Runs a list of GETs once, in init. Each step shows one request as the description and its
   * formatted response as the output.
   */
  abstract class RequestSlide extends ConsoleOutputSlideBase {
    private static final int MAX_ARRAY_ITEMS = 5;
    private static final JsonWriterSettings JSON = JsonWriterSettings.builder()
        .indent(true)
        .outputMode(JsonMode.RELAXED)
        .build();
    private static final JsonWriterSettings COMPACT_JSON = JsonWriterSettings.builder()
        .outputMode(JsonMode.RELAXED)
        .build();

    private final List<String> descriptions = new ArrayList<>();
    private final List<String> outputs = new ArrayList<>();

    RequestSlide(String title) {
      super(title);
    }

    protected abstract List<Command> commands();

    @Override
    public void init(ProcessCene p) {
      super.init(p);

      for (Command command : commands()) {
        String path_and_query = command.path_and_query().get();
        if (path_and_query == null) continue;  // a step with nothing to ask
        String description = "GET " + base_path + path_and_query
            + (command.note() != null ? "   // " + command.note() : "");
        String output;
        try {
          output = format(command.formatter().format(get(path_and_query)));
        } catch (Exception e) {
          // Connection failures (e.g. java.net.ConnectException) often have no message
          output = "ERROR: " + (e.getMessage() != null ? e.getMessage() : e.toString());
        }
        descriptions.add(description);
        outputs.add(output);
        System.out.println("SolrOverviewPresentation: > " + description + "\n" + output);
      }
    }

    @Override
    public int getNumberOfSteps() {
      return descriptions.size() - 1;  // steps are 0-based and inclusive of this number
    }

    @Override
    protected String getDescription(int step) {
      return "> " + descriptions.get(step);
    }

    @Override
    protected String getOutput(int step) {
      return "\n" + outputs.get(step);
    }

    protected String format(Object result) {
      if (result instanceof String already_formatted) return already_formatted;
      Object value = abbreviate(result);
      if (value instanceof Document d) return d.toJson(JSON);
      return String.valueOf(value);
    }

    /** Single-line JSON-ish rendering of a value. */
    protected String compact(Object value) {
      if (value instanceof Document d) return d.toJson(COMPACT_JSON);
      if (value instanceof List<?> list) {
        List<String> items = new ArrayList<>();
        for (Object item : list) items.add(compact(item));
        return "[" + String.join(", ", items) + "]";
      }
      if (value instanceof String str) return "\"" + str + "\"";
      return String.valueOf(value);
    }

    /** Copy of a response with long strings and arrays shortened, so it fits on a slide. */
    protected Object abbreviate(Object value) {
      if (value instanceof Map<?, ?> map) {
        Document copy = new Document();
        map.forEach((k, v) -> copy.append(String.valueOf(k), abbreviate(v)));
        return copy;
      }
      if (value instanceof List<?> list) {
        List<Object> copy = new ArrayList<>();
        for (int i = 0; i < Math.min(list.size(), MAX_ARRAY_ITEMS); i++) copy.add(abbreviate(list.get(i)));
        if (list.size() > MAX_ARRAY_ITEMS) copy.add("... " + (list.size() - MAX_ARRAY_ITEMS) + " more");
        return copy;
      }
      if (value instanceof String s) return abbreviateString(s);
      return value;
    }

    /** "{\n  k: v,\n ...}" with one compact entry per line. */
    protected String lines(List<String> entries) {
      return "{\n" + String.join(",\n", entries.stream().map(e -> "  " + e).toList()) + "\n}";
    }
  }

  /** Server-wide info. */
  class ServerSlide extends RequestSlide {
    ServerSlide() {
      super("Solr: " + solr_url);
    }

    @Override
    protected List<Command> commands() {
      List<Command> commands = new ArrayList<>(List.of(
          new Command("/admin/info/system", "key fields",
              r -> {
                Document lucene = r.get("lucene", Document.class);
                Document jvm = r.get("jvm", Document.class);
                Document system = r.get("system", Document.class);
                Document summary = new Document()
                    .append("solr-spec-version", lucene.get("solr-spec-version"))
                    .append("lucene-spec-version", lucene.get("lucene-spec-version"))
                    .append("mode", r.get("mode"));
                if (r.containsKey("zkHost")) summary.append("zkHost", r.get("zkHost"));
                if (jvm != null) {
                  summary.append("jvm", jvm.get("name") + " " + jvm.get("version"));
                  Document memory = jvm.get("memory", Document.class);
                  if (memory != null) summary.append("jvm.memory", memory.get("used") + " used of " + memory.get("max"));
                  Document jmx = jvm.get("jmx", Document.class);
                  if (jmx != null && jmx.get("upTimeMS") instanceof Number up) {
                    summary.append("uptime", Duration.ofMillis(up.longValue()).toString().substring(2).toLowerCase());
                  }
                }
                if (system != null) {
                  summary.append("os", system.get("name") + " " + system.get("version") + " (" + system.get("arch") + ")")
                      .append("availableProcessors", system.get("availableProcessors"));
                }
                return summary;
              }),

          new Command("/admin/info/health", null,
              r -> new Document("status", r.get("status"))),

          new Command("/admin/collections?action=LIST", null,
              r -> new Document("collections", r.get("collections")))
      ));

      // Shards/replicas and configsets only exist in SolrCloud; a standalone Solr shows the error.
      commands.add(new Command("/admin/collections?action=CLUSTERSTATUS&collection=" + encode(collection),
          "shards and replicas",
          r -> {
            Document cluster = r.get("cluster", Document.class);
            Document collections = (cluster != null) ? cluster.get("collections", Document.class) : null;
            Document c = (collections != null) ? collections.get(collection, Document.class) : null;
            if (c == null) return "Collection not found: " + collection;
            List<String> entries = new ArrayList<>();
            entries.add("configName: " + compact(c.get("configName")));
            entries.add("health: " + compact(c.get("health")));
            Document shards = c.get("shards", Document.class);
            if (shards != null) {
              shards.forEach((shard_name, shard) -> {
                Document s = (Document) shard;
                entries.add(shard_name + ": " + compact(new Document("state", s.get("state"))
                    .append("range", s.get("range"))));
                Document replicas = s.get("replicas", Document.class);
                if (replicas != null) {
                  replicas.forEach((replica_name, replica) -> {
                    Document rd = (Document) replica;
                    // e.g. core_node2: movies_shard1_replica_n1 @ 172.17.0.2:8983_solr, NRT, active, leader
                    entries.add("  " + replica_name + ": " + rd.get("core") + " @ " + rd.get("node_name")
                        + ", " + rd.get("type") + ", " + rd.get("state")
                        + ("true".equals(String.valueOf(rd.get("leader"))) ? ", leader" : ""));
                  });
                }
              });
            }
            return lines(entries);
          }));

      commands.add(new Command("/admin/configs?action=LIST", null,
          r -> new Document("configSets", r.get("configSets"))));

      return commands;
    }
  }

  /** Collection-level info. */
  class CollectionSlide extends RequestSlide {
    CollectionSlide() {
      super("Collection: " + collection);
    }

    @Override
    protected List<Command> commands() {
      String c = "/" + encode(collection);
      return List.of(
          new Command(c + "/admin/ping", null,
              r -> new Document("status", r.get("status"))
                  .append("QTime", r.get("responseHeader", Document.class).get("QTime"))),

          new Command(c + "/select?q=*:*&rows=0", "numFound",
              r -> new Document("numFound", r.get("response", Document.class).get("numFound"))),

          new Command(c + "/select?q=*:*&rows=1", "a sample document, abbreviated",
              r -> {
                List<Document> docs = r.get("response", Document.class).getList("docs", Document.class);
                if (docs == null || docs.isEmpty()) return "Collection is empty";
                List<String> entries = new ArrayList<>();
                ((Document) abbreviate(docs.get(0))).forEach((k, v) -> entries.add(k + ": " + compact(v)));
                return lines(entries);
              }),

          new Command(c + "/admin/luke?numTerms=0", "fields in the index: type (docs)",
              r -> {
                Document fields = r.get("fields", Document.class);
                if (fields == null || fields.isEmpty()) return "No fields in the index";
                List<String> entries = new ArrayList<>();
                boolean pick_facet_field = (facet_field == null);
                int most_docs = -1;
                for (Map.Entry<String, Object> e : fields.entrySet()) {
                  Document f = (Document) e.getValue();
                  String name = e.getKey();
                  // Luke can't count documents for points fields (ints, floats...) and reports 0
                  boolean counted = f.get("docs") instanceof Number n && n.intValue() > 0;
                  int docs = counted ? ((Number) f.get("docs")).intValue() : 0;
                  entries.add(name + ": " + f.get("type") + (counted ? " (" + docs + ")" : ""));
                  boolean string_field = "string".equals(f.get("type")) || "strings".equals(f.get("type"));
                  if (pick_facet_field && string_field && docs > most_docs
                      && !name.equals("id") && !name.startsWith("_")) {
                    most_docs = docs;
                    facet_field = name;
                  }
                }
                return lines(entries);
              }),

          new Command(c + "/config/requestHandler", "request handler paths",
              r -> {
                Document config = r.get("config", Document.class);
                Document handlers = (config != null) ? config.get("requestHandler", Document.class) : null;
                if (handlers == null) return "No requestHandler config";
                List<String> entries = new ArrayList<>();
                handlers.forEach((name, h) -> entries.add(name + ": "
                    + compact(((Document) h).get("class"))));
                return lines(entries);
              }),

          new Command(c + "/admin/segments", "Lucene segments",
              r -> {
                Document segments = r.get("segments", Document.class);
                if (segments == null) return "No segment info";
                List<String> entries = new ArrayList<>();
                entries.add("segments: " + segments.size());
                segments.forEach((name, s) -> {
                  Document sd = (Document) s;
                  entries.add(name + ": " + compact(new Document("size", sd.get("size"))
                      .append("delCount", sd.get("delCount"))
                      .append("sizeInBytes", sd.get("sizeInBytes"))
                      .append("source", sd.get("source"))));
                });
                return lines(entries);
              }),

          // The facet field is picked by the Luke step above; skipped if it found none
          new Command(() -> facet_field == null ? null
                  : c + "/select?q=*:*&rows=0&facet=true&facet.limit=10&facet.field=" + encode(facet_field),
              "top values",
              r -> {
                Document counts = r.get("facet_counts", Document.class);
                Document fields = (counts != null) ? counts.get("facet_fields", Document.class) : null;
                List<?> pairs = (fields != null) ? fields.getList(facet_field, Object.class) : null;
                if (pairs == null) return "No facet counts";
                // Solr's default facet format is a flat [value, count, value, count, ...] list
                List<String> entries = new ArrayList<>();
                for (int i = 0; i + 1 < pairs.size(); i += 2) {
                  entries.add(compact(pairs.get(i)) + ": " + pairs.get(i + 1));
                }
                return lines(entries);
              })
      );
    }
  }

  public static void main(String[] args) {
    if (args.length < 2 || args.length > 3) {
      System.err.println("Usage: SolrOverviewPresentation <solr url> <collection> [facet field]");
      System.exit(1);
    }
    String facet_field = (args.length == 3) ? args[2] : null;  // null: pick one from the index's fields
    ProcessCene.run(new SolrOverviewPresentation(args[0], args[1], facet_field));
  }
}
