package org.processcene.mongodb.search;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.core.KeywordAnalyzer;
import org.apache.lucene.analysis.core.SimpleAnalyzer;
import org.apache.lucene.analysis.core.WhitespaceAnalyzer;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.bson.BsonBinaryWriter;
import org.bson.Document;
import org.bson.codecs.DocumentCodec;
import org.bson.codecs.EncoderContext;
import org.bson.io.BasicOutputBuffer;
import org.bson.types.ObjectId;
import org.processcene.core.ProcessCene;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * How a MongoDB Search index definition maps every field of a document: the route each field takes (a static
 * mapping by name, dynamic: true, a typeSet, or none), the types it's indexed as, what that makes possible
 * (text, phrase, highlight, sort, equals, facet, stored source), and roughly what each option costs.
 * <p>
 * Static: the definitions and the sample document come from a JSON resource ({@code typeset_playgrounds.json}:
 * the six MongoDB Search Playgrounds at mdb.link/typeset, with their notes and queries), no server needed.
 * <p>
 * Sizes are a cost model for this one document, not a measurement: string terms are the real tokens of the
 * field's analyzer (Lucene), and each option adds bytes per term or token (docs 2 per term, freqs 1, positions 1
 * per token, offsets 2, norms 1, the stored copy its UTF-8 length); exact values add their terms or points and
 * sort/facet values; storedSource adds the field's BSON. Good for comparing configurations, not for capacity.
 */
public class IndexOptions {

  /** What a field can be used for, given how it's indexed. */
  public enum Capability {
    TEXT("T", "text", "Full-text search by analyzed terms: text, wildcard, regex, queryString, moreLikeThis."),
    PHRASE("P", "phrase", "phrase and span: needs term positions (indexOptions: positions or offsets)."),
    HIGHLIGHT("H", "highlight", "highlight: needs the stored copy (store: true); offsets only make it faster."),
    SORT("S", "sort", "Sort results by the field's value (token, number, date, boolean, objectId)."),
    EQUALS("E", "equals", "Exact matching: equals, in, and range (token, number, date, boolean, objectId, uuid)."),
    FACET("F", "facet", "Facet counts: stringFacet on token, numberFacet on number, dateFacet on date."),
    STORED("R", "stored", "returnStoredSource: true returns the field from mongot, with no lookup on mongod.");

    public final String letter, label, detail;

    Capability(String letter, String label, String detail) {
      this.letter = letter;
      this.label = label;
      this.detail = detail;
    }

    public boolean exact() {
      return this == SORT || this == EQUALS || this == FACET;
    }
  }

  /** A slice of a field's (or the document's) size: what an option adds. */
  public enum Section {
    TERMS("terms", true, "The distinct terms, in the terms dictionary."),
    DOCS("docs", true, "Postings: which documents each term occurs in."),
    FREQS("freqs", true, "How often each term occurs (indexOptions: freqs and up), for scoring."),
    POSITIONS("positions", true, "Each token's position (indexOptions: positions and up), for phrase and span."),
    OFFSETS("offsets", true, "Each token's character offsets (indexOptions: offsets, the default), for faster highlighting."),
    NORMS("norms", true, "The field's length, for scoring (norms: include, the default)."),
    POINTS("points", true, "Numbers, dates, booleans, objectIds and uuids, indexed for equals and range."),
    VALUES("sort values", true, "Column-stride values per document, for sort and facet."),
    STORE("store", false, "A copy of the string (store: true, the default), used by highlight."),
    STORED_SOURCE("storedSource", false, "The field's BSON in mongot's stored source, for returnStoredSource.");

    public final String label, detail;
    public final boolean indexed;

    Section(String label, boolean indexed, String detail) {
      this.label = label;
      this.indexed = indexed;
      this.detail = detail;
    }
  }

  /** One leaf field of the sample document. */
  public record Field(String path, String bson_type, Object value, int depth) {
    public String leaf() {
      return path.substring(path.lastIndexOf('.') + 1);
    }

    public List<Object> values() {
      return (value instanceof List<?> l) ? new ArrayList<>(l) : List.of(value);
    }
  }

  /** How one field is mapped by one definition. */
  public static final class FieldMapping {
    public final Field field;
    /** e.g. mappings.fields.tags, mappings.dynamic: true, mappings.dynamic.typeSet "exact_values" */
    public String route = "";
    public boolean statically;
    /** The index types that apply to this field's value, e.g. token and string */
    public final List<Document> types = new ArrayList<>();
    /** Why it isn't indexed, when types is empty */
    public String not_indexed;
    public boolean stored_source;
    public final Set<Capability> capabilities = EnumSet.noneOf(Capability.class);
    public final Map<Section, Long> bytes = new EnumMap<>(Section.class);
    /** Text to look for in the definition's lines, to point at what maps this field */
    public final List<String> definition_keys = new ArrayList<>();

    FieldMapping(Field field) {
      this.field = field;
    }

    public boolean indexed() {
      return !types.isEmpty();
    }

    public long indexedBytes() {
      return bytes.entrySet().stream().filter(e -> e.getKey().indexed).mapToLong(Map.Entry::getValue).sum();
    }

    public long storedBytes() {
      return bytes.entrySet().stream().filter(e -> !e.getKey().indexed).mapToLong(Map.Entry::getValue).sum();
    }

    public String typeNames() {
      List<String> names = new ArrayList<>();
      for (Document t : types) names.add(typeLabel(t));
      return String.join(" + ", names);
    }
  }

  /** One playground: its definition, notes and query, and how it maps each field. */
  public static final class Config {
    public final String name, title, subtitle, playground, query;
    public final List<String> notes;
    public final Document definition;
    public final List<String> definition_lines = new ArrayList<>();
    public final List<FieldMapping> fields = new ArrayList<>();

    Config(Document d) {
      name = d.getString("name");
      title = d.getString("title");
      subtitle = d.getString("subtitle");
      playground = d.getString("playground");
      query = d.getString("query");
      notes = d.getList("notes", String.class, List.of());
      definition = d.get("definition", Document.class);
      pretty(definition, "", "", definition_lines);
    }

    public long indexedBytes() {
      return fields.stream().mapToLong(FieldMapping::indexedBytes).sum();
    }

    public long storedBytes() {
      return fields.stream().mapToLong(FieldMapping::storedBytes).sum();
    }

    public long totalBytes() {
      return indexedBytes() + storedBytes();
    }

    /** The notes' "A new string field would ..." sentence(s), if there are any. */
    public String newFieldNote() {
      StringBuilder sb = null;
      for (String n : notes) {
        String t = n.trim();
        if (sb == null && t.startsWith("A new")) sb = new StringBuilder(t);
        else if (sb != null && !t.isEmpty() && !t.startsWith("*")) sb.append(' ').append(t);
        else if (sb != null) break;
      }
      return sb == null ? null : sb.toString().replace("`", "").replaceAll("\\s+", " ");
    }
  }

  public final Document document;
  public final List<Field> fields = new ArrayList<>();
  public final List<Config> configs = new ArrayList<>();

  /** @param names which playgrounds to cover, by name, in this order; empty for all of them */
  public IndexOptions(String resource, List<String> names) {
    Document spec;
    try {
      spec = Document.parse(Files.readString(Path.of(ProcessCene.getFilePathFromResources(resource))));
    } catch (IOException e) {
      throw new RuntimeException("can't read " + resource, e);
    }
    document = spec.get("document", Document.class);
    flatten(document, "", 0);
    List<Document> all = spec.getList("indexes", Document.class);
    List<Document> chosen = new ArrayList<>();
    if (names.isEmpty()) {
      chosen.addAll(all);
    } else {
      for (String n : names) {
        chosen.add(all.stream().filter(d -> n.equals(d.getString("name"))).findFirst().orElseThrow(() ->
            new IllegalArgumentException("no index \"" + n + "\" in " + resource)));
      }
    }
    for (Document d : chosen) {
      Config c = new Config(d);
      for (Field f : fields) c.fields.add(map(c.definition, f));
      configs.add(c);
    }
  }

  private void flatten(Document d, String prefix, int depth) {
    for (Map.Entry<String, Object> e : d.entrySet()) {
      String path = prefix + e.getKey();
      if (e.getValue() instanceof Document sub) flatten(sub, path + ".", depth + 1);
      else fields.add(new Field(path, bsonType(e.getValue()), e.getValue(), depth));
    }
  }

  static String bsonType(Object v) {
    if (v instanceof List<?> l) return l.isEmpty() ? "array" : bsonType(l.get(0)) + "[]";
    if (v instanceof String) return "string";
    if (v instanceof Number) return "number";
    if (v instanceof Boolean) return "boolean";
    if (v instanceof Date) return "date";
    if (v instanceof ObjectId) return "objectId";
    if (v instanceof UUID) return "uuid";
    if (v instanceof Document) return "document";
    return "other";
  }

  /** Whether an index type can hold a value of this BSON type. */
  private static boolean compatible(String bson_type, String index_type) {
    String base = bson_type.replace("[]", "");
    return switch (base) {
      case "string" -> List.of("string", "token", "autocomplete").contains(index_type);
      case "number" -> List.of("number", "numberFacet").contains(index_type);
      case "date" -> List.of("date", "dateFacet").contains(index_type);
      default -> base.equals(index_type);
    };
  }

  /** dynamic: true is a typeSet in disguise: these six types, with their defaults. */
  static final List<Document> DEFAULT_TYPES = List.of(new Document("type", "boolean"), new Document("type", "date"),
      new Document("type", "number"), new Document("type", "objectId"), new Document("type", "string"),
      new Document("type", "uuid"));

  // ---------- mapping a field ----------

  /** Explicit first, then dynamic: a field takes the first route that applies. */
  FieldMapping map(Document def, Field field) {
    FieldMapping m = new FieldMapping(field);
    Document mapping = def.get("mappings", Document.class);
    String[] parts = field.path().split("\\.");
    String route = "mappings";
    List<Document> candidates = null;
    Object dynamic = null;
    for (int i = 0; i < parts.length && mapping != null; i++) {
      Document fields = mapping.get("fields", Document.class);
      Object mapped = (fields != null) ? fields.get(parts[i]) : null;
      if (mapped != null) {
        route += ".fields." + parts[i];
        m.definition_keys.add("\"" + parts[i] + "\"");
        List<Document> ts = types(mapped);
        if (i == parts.length - 1) {
          candidates = ts;
          m.statically = true;
          break;
        }
        mapping = ts.stream().filter(t -> List.of("document", "embeddedDocuments").contains(t.getString("type")))
            .findFirst().orElse(null);
        if (mapping == null) {
          m.not_indexed = parts[i] + " is mapped, but not as a document";
          break;
        }
        continue;
      }
      // Not named: this level's dynamic mapping applies, to the field and anything nested under it
      dynamic = mapping.get("dynamic");
      if (Boolean.TRUE.equals(dynamic)) {
        route += ".dynamic: true";
        candidates = DEFAULT_TYPES;
        m.definition_keys.add("\"dynamic\": true");
      } else if (dynamic instanceof Document d && d.getString("typeSet") != null) {
        String set = d.getString("typeSet");
        route += ".dynamic.typeSet \"" + set + "\"";
        m.definition_keys.add("\"" + set + "\"");
        candidates = new ArrayList<>();
        for (Document ts : def.getList("typeSets", Document.class, List.of())) {
          if (set.equals(ts.getString("name"))) candidates.addAll(ts.getList("types", Document.class, List.of()));
        }
      } else {
        route += ".dynamic: false";
        m.not_indexed = "Not indexed (dynamic: false, and not named)";
      }
      break;
    }
    m.route = route;
    if (candidates != null) {
      for (Document t : candidates) if (compatible(field.bson_type(), t.getString("type"))) m.types.add(t);
      if (m.types.isEmpty() && m.not_indexed == null) {
        m.not_indexed = m.statically ? "Mapped, but not as a " + field.bson_type().replace("[]", "") + " type"
            : (Boolean.TRUE.equals(dynamic) ? "Not a dynamically indexed type" : "Not in this typeSet");
      }
    }
    m.stored_source = storedSourceCovers(def.get("storedSource"), field.path());

    // Capabilities and sizes, type by type
    for (Document t : m.types) {
      String type = t.getString("type");
      switch (type) {
        case "string" -> stringType(def, t, field, m);
        case "token" -> {
          m.capabilities.addAll(List.of(Capability.SORT, Capability.EQUALS, Capability.FACET));
          for (Object v : field.values()) {
            int len = utf8(String.valueOf(v));
            add(m, Section.TERMS, len + 2);
            add(m, Section.DOCS, 2);
            add(m, Section.VALUES, len + 1);
          }
        }
        case "number", "date", "objectId", "boolean", "uuid", "numberFacet", "dateFacet" -> {
          int w = switch (type) {
            case "boolean" -> 1;
            case "objectId" -> 12;
            case "uuid" -> 16;
            default -> 8;
          };
          if (!type.endsWith("Facet")) m.capabilities.add(Capability.EQUALS);
          if (!type.equals("uuid") && !type.endsWith("Facet")) m.capabilities.add(Capability.SORT);
          if (List.of("number", "date", "numberFacet", "dateFacet").contains(type)) m.capabilities.add(Capability.FACET);
          for (Object ignored : field.values()) {
            add(m, Section.POINTS, w);
            if (!type.equals("uuid")) add(m, Section.VALUES, w);
          }
        }
        case "autocomplete" -> {
          m.capabilities.add(Capability.TEXT);
          for (Object v : field.values()) add(m, Section.TERMS, 4L * utf8(String.valueOf(v)));
        }
        default -> {
        }
      }
    }
    if (m.stored_source) {
      m.capabilities.add(Capability.STORED);
      add(m, Section.STORED_SOURCE, bsonBytes(field.leaf(), field.value()));
    }
    return m;
  }

  private void stringType(Document def, Document t, Field field, FieldMapping m) {
    String index_options = t.getString("indexOptions") != null ? t.getString("indexOptions") : "offsets";
    boolean store = !Boolean.FALSE.equals(t.get("store"));
    boolean norms = !"omit".equals(t.getString("norms"));
    String analyzer = t.getString("analyzer") != null ? t.getString("analyzer")
        : def.getString("analyzer") != null ? def.getString("analyzer") : "lucene.standard";
    int level = switch (index_options) {
      case "docs" -> 0;
      case "freqs" -> 1;
      case "positions" -> 2;
      default -> 3;
    };
    m.capabilities.add(Capability.TEXT);
    if (level >= 2) m.capabilities.add(Capability.PHRASE);
    if (store) m.capabilities.add(Capability.HIGHLIGHT);
    for (Object v : field.values()) {
      String s = String.valueOf(v);
      List<String> tokens = tokens(analyzer, s);
      Set<String> unique = new LinkedHashSet<>(tokens);
      for (String u : unique) add(m, Section.TERMS, utf8(u) + 2);
      add(m, Section.DOCS, 2L * unique.size());
      if (level >= 1) add(m, Section.FREQS, unique.size());
      if (level >= 2) add(m, Section.POSITIONS, tokens.size());
      if (level >= 3) add(m, Section.OFFSETS, 2L * tokens.size());
      if (norms) add(m, Section.NORMS, 1);
      if (store) add(m, Section.STORE, utf8(s));
    }
  }

  private static void add(FieldMapping m, Section s, long b) {
    m.bytes.merge(s, b, Long::sum);
  }

  private static List<Document> types(Object mapping) {
    List<Document> out = new ArrayList<>();
    if (mapping instanceof Document d) out.add(d);
    else if (mapping instanceof List<?> l) for (Object o : l) if (o instanceof Document d) out.add(d);
    return out;
  }

  private static boolean storedSourceCovers(Object ss, String path) {
    if (Boolean.TRUE.equals(ss)) return true;
    if (ss instanceof Document d) {
      if (path.equals("_id")) return true;
      if (d.containsKey("include")) return d.getList("include", String.class).stream().anyMatch(p -> covers(p, path));
      if (d.containsKey("exclude")) return d.getList("exclude", String.class).stream().noneMatch(p -> covers(p, path));
    }
    return false;
  }

  private static boolean covers(String p, String path) {
    return path.equals(p) || path.startsWith(p + ".");
  }

  /** "string, store: false, indexOptions: positions": a type and its non-default options. */
  static String typeLabel(Document t) {
    StringBuilder sb = new StringBuilder(t.getString("type"));
    for (Map.Entry<String, Object> e : t.entrySet()) {
      if (!e.getKey().equals("type")) sb.append(", ").append(e.getKey()).append(": ").append(e.getValue());
    }
    return sb.toString();
  }

  // ---------- analysis and bytes ----------

  private static Analyzer analyzer(String name) {
    return switch (name) {
      case "lucene.english" -> new EnglishAnalyzer();
      case "lucene.simple" -> new SimpleAnalyzer();
      case "lucene.whitespace" -> new WhitespaceAnalyzer();
      case "lucene.keyword" -> new KeywordAnalyzer();
      default -> new StandardAnalyzer();
    };
  }

  static List<String> tokens(String analyzer_name, String text) {
    List<String> out = new ArrayList<>();
    try (Analyzer a = analyzer(analyzer_name); TokenStream ts = a.tokenStream("f", text)) {
      CharTermAttribute term = ts.addAttribute(CharTermAttribute.class);
      ts.reset();
      while (ts.incrementToken()) out.add(term.toString());
      ts.end();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
    return out;
  }

  private static int utf8(String s) {
    return s.getBytes(StandardCharsets.UTF_8).length;
  }

  private static long bsonBytes(String name, Object value) {
    BasicOutputBuffer buf = new BasicOutputBuffer();
    new DocumentCodec().encode(new BsonBinaryWriter(buf), new Document(name, value), EncoderContext.builder().build());
    return buf.toByteArray().length - 5;  // less the enclosing document's length and terminator
  }

  public long maxFieldBytes() {
    long max = 1;
    for (Config c : configs) {
      for (FieldMapping m : c.fields) max = Math.max(max, Math.max(m.indexedBytes(), m.storedBytes()));
    }
    return max;
  }

  public long maxTotalBytes() {
    return Math.max(1, configs.stream().mapToLong(Config::totalBytes).max().orElse(1));
  }

  // ---------- pretty JSON for the definition panel ----------

  /** Compact pretty-printing: anything that fits in 46 characters stays on one line. */
  static void pretty(Object v, String indent, String prefix, List<String> out) {
    String inline = inline(v);
    if (inline.length() + indent.length() + prefix.length() <= 46 || !(v instanceof Document || v instanceof List)) {
      out.add(indent + prefix + inline);
      return;
    }
    boolean doc = v instanceof Document;
    out.add(indent + prefix + (doc ? "{" : "["));
    List<?> items = doc ? new ArrayList<>(((Document) v).entrySet()) : (List<?>) v;
    for (int i = 0; i < items.size(); i++) {
      String comma = (i < items.size() - 1) ? "," : "";
      Object item = items.get(i);
      if (item instanceof Map.Entry<?, ?> e) pretty(e.getValue(), indent + "  ", "\"" + e.getKey() + "\": ", out);
      else pretty(item, indent + "  ", "", out);
      out.set(out.size() - 1, out.get(out.size() - 1) + comma);
    }
    out.add(indent + (doc ? "}" : "]"));
  }

  static String inline(Object v) {
    if (v instanceof Document d) {
      List<String> parts = new ArrayList<>();
      for (Map.Entry<String, Object> e : d.entrySet()) parts.add("\"" + e.getKey() + "\": " + inline(e.getValue()));
      return "{ " + String.join(", ", parts) + " }";
    }
    if (v instanceof List<?> l) {
      List<String> parts = new ArrayList<>();
      for (Object o : l) parts.add(inline(o));
      return "[ " + String.join(", ", parts) + " ]";
    }
    if (v instanceof String s) return "\"" + s + "\"";
    return String.valueOf(v);
  }

  public static String humanBytes(long b) {
    return b + " B";
  }
}
