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
 * A diagnostic overview of a collection and its search indexes, run against a live cluster.
 * Three slides:
 * <ol>
 *   <li>A console slide with general collection info: connectivity, server version,
 *       collection info, count, storage stats, a sample document and the regular indexes.</li>
 *   <li>A bullet slide naming the search indexes covered.</li>
 *   <li>A console slide with each of those search indexes' status and definition.</li>
 * </ol>
 * Then how index mappings shape a document: a slide per typeSet playground of mdb.link/typeset and a
 * summary (see IndexOptionsPresentation; static, the same for any collection).
 * Usage: {@code OverviewPresentation <uri> <database> <collection> [index]}
 * <p>
 * With an index name, the last two slides cover just that index. Without one, they cover every
 * search index on the collection, and the last slide opens with a {@code $listSearchIndexes}
 * summary.
 * <pre>
 * bin/processcene mdb "$MONGODB_URI" sample_mflix movies default   # one index
 * bin/processcene mdb "$MONGODB_URI" sample_mflix movies           # every search index
 *
 * ./gradlew run -PmainClass=org.processcene.mongodb.search.OverviewPresentation \
 *     --args="$MONGODB_URI sample_mflix movies"
 * </pre>
 */
public class OverviewPresentation extends ProcessCene {
  private final String database_name;
  private final String collection_name;
  /** null means "all search indexes on the collection" */
  private final String index_name;
  /** The search indexes covered: just index_name, or every one on the collection */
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

    String[] bullets;
    if (index_name != null) {
      index_names.add(index_name);
      bullets = new String[]{index_name};
    } else {
      bullets = listSearchIndexNames();
    }

    add(new CollectionSlide());
    add(new BulletPointsSlide("Search indexes on " + database_name + "." + collection_name, bullets));
    add(new SearchIndexSlide());

    // How index mappings shape a document: the typeSet playgrounds of mdb.link/typeset, a slide each and a
    // summary. Static definitions and sample document (typeset_playgrounds.json, see IndexOptionsPresentation).
    IndexOptionsPresentation.addSlides(this, new IndexOptions(IndexOptionsPresentation.RESOURCE, List.of()));
  }

  /**
   * Fills index_names with every search index on the collection and returns them as bullets.
   * If there are none, or the listing fails, returns a single line saying so instead.
   */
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

  private record Command(String description, Callable<Object> action) {}

  /**
   * Runs a list of commands once, in init. Each step shows one command (in mongosh form) as
   * the description and its formatted result as the output.
   */
  abstract class CommandSlide extends ConsoleOutputSlideBase {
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

    CommandSlide(String title) {
      super(title);
    }

    /** The commands to run; only called when connected. */
    protected abstract List<Command> commands(MongoDatabase db, MongoCollection<Document> coll, String c);

    @Override
    public void init(ProcessCene p) {
      super.init(p);

      if (adapter == null) {
        descriptions.add("MongoClients.create(<uri>)");
        outputs.add("Could not connect:\n" + connection_error);
        return;
      }

      for (Command command : commands(adapter.database, adapter.collection, "db." + collection_name)) {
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

    /** Drop the cluster-time fields every command reply carries; mongosh hides them too. */
    protected Document withoutClusterGossip(Document reply) {
      Document copy = new Document(reply);
      copy.remove("$clusterTime");
      copy.remove("operationTime");
      return copy;
    }

    protected String format(Object result) {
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
    protected String compact(Object value) {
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
      if (value instanceof String s && s.length() > MAX_STRING_LENGTH) {
        return s.substring(0, MAX_STRING_LENGTH) + "...";
      }
      return value;
    }
  }

  /** General, non-search-index info about the collection. */
  class CollectionSlide extends CommandSlide {
    CollectionSlide() {
      super("Overview: " + database_name + "." + collection_name);
    }

    @Override
    protected List<Command> commands(MongoDatabase db, MongoCollection<Document> coll, String c) {
      return List.of(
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
      );
    }
  }

  /** Status and definition of each search index covered. */
  class SearchIndexSlide extends CommandSlide {
    SearchIndexSlide() {
      super("Search index details: " + database_name + "." + collection_name
          + (index_name != null ? " / " + index_name : ""));
    }

    @Override
    protected List<Command> commands(MongoDatabase db, MongoCollection<Document> coll, String c) {
      List<Command> commands = new ArrayList<>();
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

      return commands;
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
