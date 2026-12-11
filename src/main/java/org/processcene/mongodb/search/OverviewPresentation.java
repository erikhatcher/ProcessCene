package org.processcene.mongodb.search;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.types.ObjectId;
import org.bson.json.JsonWriterSettings;
import org.processcene.core.BulletPointsSlide;
import org.processcene.core.ConsoleOutputSlideBase;
import org.processcene.core.ProcessCene;
import processing.core.PFont;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * A diagnostic overview of one collection and one of its search indexes, run against a live
 * cluster: connectivity, collection info, counts, stats, regular indexes, then the search
 * index's status and its definition.
 * <p>
 * Usage: {@code OverviewPresentation <uri> <database> <collection> [index]}
 * <p>
 * With no index, a bullet slide lists every search index on the collection, and the
 * console slide shows the status and definition of each.
 * <pre>
 * ./gradlew run -PmainClass=org.processcene.mongodb.search.OverviewPresentation \
 *     --args="$ATLAS_URI sample_mflix movies default"
 * </pre>
 */
public class OverviewPresentation extends ProcessCene {
  private final String database_name;
  private final String collection_name;
  /** null means "all search indexes on the collection" */
  private final String index_name;
  /** The indexes the console slide walks through: just index_name, or every one listed */
  private final List<String> index_names = new ArrayList<>();
  private MongoDBSearchAdapter adapter;
  private String connection_error;

  public OverviewPresentation(String uri, String database_name, String collection_name, String index_name) {
    super();

    this.database_name = database_name;
    this.collection_name = collection_name;
    this.index_name = index_name;

    setTheme(new MongoTheme());

    // A bad URI or unreachable cluster should show on the slide, not crash the deck
    try {
      adapter = new MongoDBSearchAdapter(uri, database_name, collection_name);
    } catch (Exception e) {
      connection_error = e.toString();
      System.err.println("OverviewPresentation: " + connection_error);
    }

    if (index_name != null) {
      index_names.add(index_name);
    } else {
      add(new BulletPointsSlide("Search indexes on " + database_name + "." + collection_name, listSearchIndexNames()));
    }

    add(new OverviewSlide());
  }

  /** Names of every search index on the collection, or a single message line if there are none. */
  private String[] listSearchIndexNames() {
    if (adapter == null) return new String[]{"Could not connect: " + connection_error};
    try {
      for (Document index : adapter.collection.listSearchIndexes()) {
        index_names.add(index.getString("name"));
      }
    } catch (Exception e) {
      return new String[]{"listSearchIndexes failed: " + e.getMessage()};
    }
    return index_names.isEmpty() ? new String[]{"(no search indexes)"} : index_names.toArray(new String[0]);
  }

  /**
   * Each step runs one command; the command (in mongosh form) is the description and its
   * formatted result is the output.
   */
  class OverviewSlide extends ConsoleOutputSlideBase {
    private record Command(String description, Callable<Object> action) {}

    private static final int MAX_STRING_LENGTH = 100;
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
    private PFont mono;

    OverviewSlide() {
      super("Overview: " + database_name + "." + collection_name + (index_name != null ? " / " + index_name : ""));
    }

    @Override
    public void init(ProcessCene p) {
      super.init(p);
      mono = p.createFont("Monospaced", 16);

      if (adapter == null) {
        descriptions.add("MongoClients.create(<uri>)");
        outputs.add("Could not connect:\n" + connection_error);
        return;
      }

      MongoDatabase db = adapter.database;
      MongoCollection<Document> coll = adapter.collection;
      String c = "db." + collection_name;

      List<Command> commands = new ArrayList<>(List.of(
          new Command("db.runCommand({ ping: 1 })",
              () -> withoutClusterGossip(db.runCommand(new Document("ping", 1)))),

          new Command("db.version()",
              () -> db.runCommand(new Document("buildInfo", 1)).getString("version")),

          new Command("db.getCollectionInfos({ name: \"" + collection_name + "\" })",
              () -> {
                List<Document> infos = db.listCollections()
                    .filter(new Document("name", collection_name))
                    .into(new ArrayList<>());
                return infos.isEmpty() ? "Collection not found: " + database_name + "." + collection_name : infos;
              }),

          new Command(c + ".countDocuments({})",
              () -> coll.countDocuments()),

          new Command(c + ".aggregate([{ $collStats: { storageStats: {} } }])   // key fields",
              () -> {
                Document stats = coll.aggregate(List.of(
                    new Document("$collStats", new Document("storageStats", new Document()))
                )).first();
                if (stats == null) return "No $collStats output";
                Document storage = stats.get("storageStats", Document.class);
                Document summary = new Document("ns", stats.get("ns"));
                for (String f : List.of("count", "size", "avgObjSize", "storageSize", "nindexes", "totalIndexSize")) {
                  summary.append(f, storage.get(f));
                }
                return summary;
              }),

          new Command(c + ".findOne()   // long strings and arrays abbreviated",
              () -> {
                Document doc = coll.find().first();
                if (doc == null) return "Collection is empty";
                // One field per line, so a whole document fits on the slide
                List<String> lines = new ArrayList<>();
                ((Document) abbreviate(doc)).forEach((k, v) -> lines.add("  " + k + ": " + compact(v)));
                return "{\n" + String.join(",\n", lines) + "\n}";
              }),

          new Command(c + ".getIndexes()",
              () -> {
                List<String> lines = new ArrayList<>();
                for (Document index : coll.listIndexes()) lines.add("  " + compact(index));
                return "[\n" + String.join(",\n", lines) + "\n]";
              })
      ));

      if (index_name == null) {
        commands.add(new Command(c + ".aggregate([{ $listSearchIndexes: {} }])   // key fields",
            () -> {
              List<String> lines = new ArrayList<>();
              for (Document index : coll.listSearchIndexes()) {
                lines.add("  " + compact(new Document("name", index.get("name"))
                    .append("type", index.get("type"))
                    .append("status", index.get("status"))
                    .append("queryable", index.get("queryable"))));
              }
              return lines.isEmpty() ? "No search indexes" : "[\n" + String.join(",\n", lines) + "\n]";
            }));
      }
      for (String name : index_names) {
        commands.addAll(searchIndexCommands(coll, c, name));
      }

      for (Command command : commands) {
        descriptions.add(command.description());
        String output;
        try {
          output = format(command.action().call());
        } catch (Exception e) {
          output = "ERROR: " + e.getMessage();
        }
        outputs.add(output);
        System.out.println("OverviewPresentation: > " + command.description() + "\n" + output);
      }
    }

    /** Status, then definition, of one search index. */
    private List<Command> searchIndexCommands(MongoCollection<Document> coll, String c, String name) {
      // Filled by the $listSearchIndexes step, shown by the definition step
      Document[] search_index = new Document[1];

      return List.of(
          new Command(c + ".aggregate([{ $listSearchIndexes: { name: \"" + name + "\" } }])",
              () -> {
                Document index = coll.listSearchIndexes().name(name).first();
                if (index == null) return "No search index named \"" + name + "\"";
                search_index[0] = index;
                Document status = new Document(index);
                if (status.containsKey("latestDefinition")) {
                  status.put("latestDefinition", "{ ... }  (next step)");
                }
                // statusDetail repeats the whole definition per host; keep each host's status
                List<Document> details = index.getList("statusDetail", Document.class);
                if (details != null) {
                  List<Document> summary = new ArrayList<>();
                  for (Document d : details) {
                    summary.add(new Document("hostname", d.get("hostname"))
                        .append("status", d.get("status"))
                        .append("queryable", d.get("queryable")));
                  }
                  status.put("statusDetail", summary);
                }
                return status;
              }),

          new Command(c + ".getSearchIndexes(\"" + name + "\")[0].latestDefinition",
              () -> {
                if (search_index[0] == null) return "No search index named \"" + name + "\"";
                Object definition = search_index[0].get("latestDefinition");
                return definition == null ? "Index has no latestDefinition" : definition;
              })
      );
    }

    @Override
    public int getNumberOfSteps() {
      return descriptions.size() - 1;  // steps are 0-based and inclusive of this number
    }

    @Override
    public void draw(ProcessCene p, int step) {
      p.textFont(mono);
      p.translate(20, 20);
      super.draw(p, step);
    }

    @Override
    protected String getDescription(int step) {
      return "> " + descriptions.get(step);
    }

    @Override
    protected String getOutput(int step) {
      return "\n" + outputs.get(step);
    }

    /** Drop the cluster-time fields every command reply carries; mongosh hides them too. */
    private Document withoutClusterGossip(Document reply) {
      Document copy = new Document(reply);
      copy.remove("$clusterTime");
      copy.remove("operationTime");
      return copy;
    }

    private String format(Object result) {
      if (result instanceof String already_formatted) return already_formatted;
      Object value = abbreviate(result);
      if (value instanceof Document d) return d.toJson(JSON);
      if (value instanceof List<?> list) {
        List<String> items = new ArrayList<>();
        for (Object item : list) items.add(format(item).indent(2).stripTrailing());
        return "[\n" + String.join(",\n", items) + "\n]";
      }
      return String.valueOf(value);
    }

    /** Single-line JSON-ish rendering of a value. */
    private String compact(Object value) {
      if (value instanceof Document d) return d.toJson(COMPACT_JSON);
      if (value instanceof List<?> list) {
        List<String> items = new ArrayList<>();
        for (Object item : list) items.add(compact(item));
        return "[" + String.join(", ", items) + "]";
      }
      if (value instanceof String str) return "\"" + str + "\"";
      if (value instanceof ObjectId id) return "ObjectId(\"" + id.toHexString() + "\")";
      if (value instanceof Date date) return "ISODate(\"" + date.toInstant() + "\")";
      return String.valueOf(value);
    }

    /** Copy of a result with long strings and arrays shortened, so it fits on a slide. */
    private Object abbreviate(Object value) {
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
      if (value instanceof String s && s.length() > MAX_STRING_LENGTH) {
        return s.substring(0, MAX_STRING_LENGTH) + "...";
      }
      return value;
    }
  }

  public static void main(String[] args) {
    if (args.length < 3 || args.length > 4) {
      System.err.println("Usage: OverviewPresentation <uri> <database> <collection> [index]");
      System.exit(1);
    }
    String index = (args.length == 4) ? args[3] : null;  // no index: overview every search index
    ProcessCene.run(new OverviewPresentation(args[0], args[1], args[2], index));
  }
}
