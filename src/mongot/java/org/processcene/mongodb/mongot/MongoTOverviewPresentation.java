package org.processcene.mongodb.mongot;

import org.apache.lucene.util.Version;
import org.bson.Document;
import org.bson.json.JsonWriterSettings;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.mongodb.search.MongoDarkTheme;
import processing.core.PApplet;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What you can see with mongot in the JVM (MongoT) instead of behind a connection string and a mongod: the
 * definition as mongot parses it, the Lucene fields it builds from a document, index-time vs. query-time
 * analysis, the Lucene query a $search operator becomes, and one query across several mappings.
 * <p>
 * Uses the typeSet playgrounds of mdb.link/typeset (typeset_playgrounds.json) and their Wireless Widget
 * document; needs .install/mongot/mongot.jar (bin/install mongot).
 * <pre>
 * bin/processcene org.processcene.mongodb.mongot.MongoTOverviewPresentation
 * </pre>
 */
public class MongoTOverviewPresentation extends ProcessCene {
  static final JsonWriterSettings RELAXED = JsonWriterSettings.builder().outputMode(org.bson.json.JsonMode.RELAXED).build();

  /** A named index definition and the MongoT built from it (or why it couldn't be). */
  static final class Index {
    final String name, title;
    final Document definition;
    MongoT mongot;
    String error;

    Index(String name, String title, Document definition) {
      this.name = name;
      this.title = title;
      this.definition = definition;
    }
  }

  final Document document;
  final List<Index> playgrounds = new ArrayList<>();
  final Index analysis_index;
  final Map<String, Document> queries = new LinkedHashMap<>();

  public MongoTOverviewPresentation() throws Exception {
    super();
    setTheme(new MongoDarkTheme());
    Document spec = Document.parse(Files.readString(Path.of(getFilePathFromResources("typeset_playgrounds.json"))));
    document = spec.get("document", Document.class);
    for (Document d : spec.getList("indexes", Document.class)) {
      playgrounds.add(new Index(d.getString("name"), d.getString("title"), d.get("definition", Document.class)));
    }
    // Analysis worth looking at: an english-analyzed field searched with lucene.standard, a keyword multi,
    // and a custom edgeGram analyzer
    analysis_index = new Index("analysis", "Analyzers at work", Document.parse("""
        { "mappings": { "dynamic": false, "fields": {
            "description": { "type": "string", "analyzer": "lucene.english", "searchAnalyzer": "lucene.standard",
                             "multi": { "exact": { "type": "string", "analyzer": "lucene.keyword" } } },
            "name": { "type": "string", "analyzer": "edge_ngrams", "searchAnalyzer": "lucene.standard" },
            "specs": { "type": "document", "fields": { "color": { "type": "string", "analyzer": "lucene.simple" } } } } },
          "analyzers": [ { "name": "edge_ngrams", "tokenizer": { "type": "edgeGram", "minGram": 2, "maxGram": 5 },
                           "tokenFilters": [ { "type": "lowercase" } ] } ] }"""));

    queries.put("text", Document.parse("{ text: { query: 'popular widgets', path: 'description' } }"));
    queries.put("phrase", Document.parse("{ phrase: { query: 'popular widget', path: 'description' } }"));
    queries.put("wildcard", Document.parse("{ wildcard: { query: 'wire*', path: 'name', allowAnalyzedField: true } }"));
    queries.put("equals (token)", Document.parse("{ equals: { path: 'tags', value: 'Wireless' } }"));
    queries.put("range (number)", Document.parse("{ range: { path: 'price', gte: 20, lt: 30 } }"));
    queries.put("equals (boolean)", Document.parse("{ equals: { path: 'in_stock', value: true } }"));
    queries.put("compound", Document.parse("""
        { compound: { must: [ { text: { query: 'widget', path: 'name' } } ],
                      filter: [ { range: { path: 'price', lt: 50 } } ],
                      should: [ { equals: { path: 'specs.color', value: 'Midnight Black' } } ] } }"""));

    add(new IntroSlide());
    add(new DefinitionSlide());
    add(new LuceneFieldsSlide());
    add(new AnalysisSlide());
    add(new QuerySlide());
    add(new MatrixSlide());
  }

  /** Builds every index once, the first time a slide needs them. */
  synchronized void build() {
    if (playgrounds.get(0).mongot != null || playgrounds.get(0).error != null) return;
    List<Index> all = new ArrayList<>(playgrounds);
    all.add(analysis_index);
    for (Index ix : all) {
      try {
        ix.mongot = new MongoT("default", ix.definition, List.of(document));
      } catch (Throwable e) {
        ix.error = e.getClass().getSimpleName() + ": " + e.getMessage();
      }
    }
  }

  // ---------- drawing helpers ----------

  static float panel(ProcessCene p, String label, float x, float y, float w, float h) {
    p.theme.bodyFont(p, 15);
    p.fill(p.theme.color_by_name("muted"));
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(label, x, y - 10);
    p.noFill();
    p.stroke(p.theme.color_by_name("green_d"));
    p.strokeWeight(1.5f);
    p.rect(x, y, w, h, 10);
    p.noStroke();
    return y + 14;
  }

  /** Mono lines, wrapped to w, clipped to max_lines; returns the y after them. */
  static float lines(ProcessCene p, List<String> text, float x, float y, float w, float size, int color, int max_lines) {
    p.theme.monoFont(p, size);
    p.fill(color);
    p.textAlign(PApplet.LEFT, PApplet.TOP);
    float lh = size * 1.35f;
    int n = 0;
    for (String raw : text) {
      for (String line : wrap(p, raw, w)) {
        if (n++ >= max_lines) {
          p.text("…", x, y);
          p.textAlign(PApplet.LEFT, PApplet.BASELINE);
          return y + lh;
        }
        p.text(line, x, y);
        y += lh;
      }
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    return y;
  }

  static List<String> wrap(ProcessCene p, String s, float w) {
    List<String> out = new ArrayList<>();
    String lead = s.replaceAll("^(\\s*).*$", "$1");
    String rest = s;
    while (p.textWidth(rest) > w && rest.length() > 10) {
      int cut = rest.length();
      while (cut > 1 && p.textWidth(rest.substring(0, cut)) > w) cut--;
      int space = rest.lastIndexOf(' ', cut);
      if (space > lead.length() + 4) cut = space;
      out.add(rest.substring(0, cut));
      rest = lead + "  " + rest.substring(cut).trim();
    }
    out.add(rest);
    return out;
  }

  static List<String> pretty(Document d) {
    return List.of(d.toJson(JsonWriterSettings.builder().indent(true).outputMode(org.bson.json.JsonMode.RELAXED).build())
        .split("\n"));
  }

  static final boolean HOVER_ENABLED = System.getenv("PROCESSCENE_TOUR") == null;

  static boolean hovering(ProcessCene p, float x, float y, float w, float h) {
    return HOVER_ENABLED && p.mouseX >= x && p.mouseX < x + w && p.mouseY >= y && p.mouseY < y + h;
  }

  /** A panel of mono lines near the mouse, kept on screen. */
  static void popup(ProcessCene p, List<String> text, int color) {
    float size = 14, lh = size * 1.35f, w = 640;
    p.theme.monoFont(p, size);
    List<String> wrapped = new ArrayList<>();
    for (String t : text) wrapped.addAll(wrap(p, t, w - 32));
    float h = wrapped.size() * lh + 28;
    float x = Math.min(p.mouseX + 18, p.width - w - 20), y = Math.min(p.mouseY + 18, p.height - h - 20);
    p.fill(MongoDarkTheme.PANEL2);
    p.stroke(p.theme.color_by_name("green_d"));
    p.strokeWeight(1.5f);
    p.rect(x, y, w, h, 10);
    p.noStroke();
    lines(p, wrapped, x + 16, y + 14, w - 32, size, color, wrapped.size());
  }

  abstract class MongoTSlide extends BaseSlide {
    MongoTSlide(String title) {
      super(title);
    }

    @Override
    public void init(ProcessCene p) {
      build();
    }

    /** The playground for the current variation. */
    Index current() {
      return playgrounds.get(Math.min(getCurrentVariationIndex(), playgrounds.size() - 1));
    }
  }

  // ---------- slides ----------

  final class IntroSlide extends MongoTSlide {
    private final List<String[]> facts = new ArrayList<>();

    IntroSlide() {
      super("mongot in the JVM");
    }

    @Override
    public void init(ProcessCene p) {
      long start = System.currentTimeMillis();
      super.init(p);
      long built = System.currentTimeMillis() - start;
      String commit = "";
      try {
        commit = Files.readString(Path.of(System.getProperty("processcene.root", "."), ".install/mongot/VERSION")).trim();
      } catch (Exception ignored) {
      }
      facts.add(new String[]{"mongot", commit.isEmpty() ? "built from github.com/mongodb/mongot" : commit});
      facts.add(new String[]{"Lucene", Version.LATEST + " (MongoDB's fork for core, codecs, backward-codecs, join)"});
      facts.add(new String[]{"MongoDB driver / bson", com.mongodb.internal.build.MongoDriverVersion.VERSION});
      facts.add(new String[]{"No mongod, no connection string", "definitions parsed, documents indexed and queries run by mongot's own classes, in this process"});
      facts.add(new String[]{"Indexes built", playgrounds.size() + 1 + " in memory (the six mdb.link/typeset playgrounds and one for analysis), in " + built + " ms"});
      facts.add(new String[]{"Into an in-memory Lucene index", "ByteBuffersDirectory: every field, term and file is there to look at"});
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = p.theme.margin;
      float y = p.theme.header(p, "MongoTAdapter  ·  no mongod required", getTitle()) + 20;
      for (String[] f : facts) {
        p.theme.bodyFont(p, 24);
        p.fill(p.theme.color_by_name("green"));
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        p.text(f[0], margin, y);
        p.theme.bodyFont(p, 19);
        p.fill(p.theme.foreground);
        p.text(MongoDarkTheme.fit(p, f[1], p.width - 2 * margin), margin, y + 28);
        y += 76;
      }
      super.draw(p, step);
    }
  }

  /** The definition as written beside mongot's parsed, normalized form; the last variation is an invalid one. */
  final class DefinitionSlide extends MongoTSlide {
    private final Document invalid = Document.parse("""
        { "mappings": { "dynamic": { "typeSet": "strings" },
                        "fields": { "price": { "type": "number", "representation": "float" } } },
          "typeSets": [ { "name": "string", "types": [ { "type": "string" } ] } ] }""");

    DefinitionSlide() {
      super("Definitions, parsed by mongot");
    }

    @Override
    public int getNumberOfVariations() {
      return playgrounds.size() + 1;
    }

    @Override
    public void draw(ProcessCene p, int step) {
      boolean bad = getCurrentVariationIndex() >= playgrounds.size();
      Index ix = bad ? null : current();
      float margin = p.theme.margin;
      p.theme.header(p, bad ? "an invalid definition" : ix.name, getTitle());
      float top = 240, h = p.height - top - 110, w = (p.width - 2 * margin - 30) / 2;
      Document written = bad ? invalid : ix.definition;
      float y = panel(p, "As written", margin, top, w, h);
      lines(p, pretty(written), margin + 16, y, w - 32, 13, p.theme.foreground, (int) ((h - 28) / 17.5f));

      float x2 = margin + w + 30;
      if (bad) {
        y = panel(p, "mongot says", x2, top, w, h);
        String err = MongoT.validate(invalid);
        lines(p, List.of(err == null ? "(accepted)" : err), x2 + 16, y, w - 32, 15, p.theme.color_by_name("red"), 20);
      } else {
        y = panel(p, "SearchIndexDefinition.fromBson(...).toBson(): defaults filled in", x2, top, w, h);
        if (ix.mongot == null) {
          lines(p, List.of(String.valueOf(ix.error)), x2 + 16, y, w - 32, 14, p.theme.color_by_name("red"), 20);
        } else {
          Document n = ix.mongot.normalized();
          for (String k : List.of("indexID", "name", "database", "lastObservedCollectionName", "collectionUUID")) n.remove(k);
          lines(p, pretty(n), x2 + 16, y, w - 32, 13, p.theme.color_by_name("green"), (int) ((h - 28) / 17.5f));
        }
      }
      super.draw(p, step);
    }
  }

  /** The Lucene fields mongot built from the Wireless Widget, per playground, and the index's files. */
  final class LuceneFieldsSlide extends MongoTSlide {
    LuceneFieldsSlide() {
      super("The Lucene index mongot builds");
    }

    @Override
    public int getNumberOfVariations() {
      return playgrounds.size();
    }

    @Override
    public void draw(ProcessCene p, int step) {
      Index ix = current();
      float margin = p.theme.margin;
      p.theme.header(p, ix.name + "  ·  one document: the Wireless Widget", getTitle());
      int muted = p.theme.color_by_name("muted");
      if (ix.mongot == null) {
        lines(p, List.of(String.valueOf(ix.error)), margin, 240, p.width - 2 * margin, 15, p.theme.color_by_name("red"), 10);
        super.draw(p, step);
        return;
      }
      List<MongoT.IndexField> fields;
      Map<String, Long> files;
      try {
        fields = ix.mongot.fields();
        files = ix.mongot.fileSizes();
      } catch (Exception e) {
        lines(p, List.of(e.toString()), margin, 240, p.width - 2 * margin, 15, p.theme.color_by_name("red"), 10);
        super.draw(p, step);
        return;
      }
      float[] cols = {margin, margin + 330, margin + 620, margin + 690, margin + 830, margin + 890};
      String[] heads = {"Lucene field", "indexOptions", "norms", "docValues", "points", "terms"};
      float y = 236;
      p.theme.bodyFont(p, 14);
      p.fill(muted);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      for (int i = 0; i < heads.length; i++) p.text(heads[i], cols[i], y);
      float row_h = Math.min(30, (p.height - 330 - y) / Math.max(1, fields.size()));
      y += 10;
      for (MongoT.IndexField f : fields) {
        boolean meta = f.name().startsWith("$meta") || f.name().startsWith("$stored");
        y += row_h;
        p.theme.monoFont(p, Math.min(14, row_h * 0.55f));
        p.fill(meta ? muted : p.theme.color_by_name(f.name().startsWith("$type:string") ? "green" : "blue"));
        p.text(MongoDarkTheme.fit(p, f.name(), cols[1] - cols[0] - 10), cols[0], y);
        p.fill(p.theme.foreground);
        p.text(f.index_options().replace("DOCS_AND_", "").replace("_AND_", "+"), cols[1], y);
        p.text(f.norms() ? "yes" : "–", cols[2], y);
        p.text(f.doc_values().equals("NONE") ? "–" : f.doc_values(), cols[3], y);
        p.text(f.point_dims() > 0 ? "yes" : "–", cols[4], y);
        p.fill(muted);
        p.text(MongoDarkTheme.fit(p, f.terms() > 0 ? String.join("  ", f.sample_terms()) : "", p.width - margin - cols[5]), cols[5], y);
      }

      // The files Lucene wrote, by extension
      long total = files.values().stream().mapToLong(Long::longValue).sum();
      float by = p.height - 150, bx = margin, bw = p.width - 2 * margin;
      p.theme.bodyFont(p, 14);
      p.fill(muted);
      p.text("Lucene files, by extension: " + total + " bytes for one document (mostly per-file headers at this size)", margin, by - 10);
      int[] palette = {p.theme.color_by_name("green_d"), p.theme.color_by_name("green"), p.theme.color_by_name("lime"),
          p.theme.color_by_name("amber"), p.theme.color_by_name("purple"), p.theme.color_by_name("blue")};
      int i = 0;
      for (Map.Entry<String, Long> e : files.entrySet()) {
        float sw = bw * e.getValue() / (float) total;
        p.fill(palette[i++ % palette.length]);
        p.rect(bx, by, Math.max(1, sw - 1), 26, 2);
        p.theme.monoFont(p, 11);
        if (p.textWidth(e.getKey()) + 6 < sw) {
          p.fill(p.theme.background);
          p.textAlign(PApplet.CENTER, PApplet.CENTER);
          p.text(e.getKey(), bx + sw / 2, by + 12);
          p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        }
        bx += sw;
      }
      super.draw(p, step);
    }
  }

  /** Each string field's tokens, index time vs. query time, through mongot's per-field analyzer wrappers. */
  final class AnalysisSlide extends MongoTSlide {
    private final String text = "Our most popular Widgets: Rechargeable, in Midnight Black!";

    AnalysisSlide() {
      super("Analysis: index time vs. query time");
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = p.theme.margin;
      p.theme.header(p, "LuceneAnalyzer.indexAnalyzer / queryAnalyzer  ·  per field, from the definition", getTitle());
      Index ix = analysis_index;
      float top = 236, def_w = 520;
      float def_h = p.height - top - 110;
      float y = panel(p, "Definition", margin, top, def_w, def_h);
      lines(p, pretty(ix.definition), margin + 14, y, def_w - 28, 9.5f, p.theme.foreground, (int) ((def_h - 30) / (9.5f * 1.35f)));

      float x = margin + def_w + 30, w = p.width - margin - x;
      p.theme.bodyFont(p, 15);
      p.fill(p.theme.color_by_name("muted"));
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.text("\"" + text + "\"", x, top - 10);
      if (ix.mongot == null) {
        lines(p, List.of(String.valueOf(ix.error)), x, top + 10, w, 14, p.theme.color_by_name("red"), 10);
        super.draw(p, step);
        return;
      }
      float ry = top + 20;
      for (String field : List.of("$type:string/description", "$multi/description.exact", "$type:string/name",
          "$type:string/specs.color")) {
        p.theme.monoFont(p, 14);
        p.fill(p.theme.color_by_name("green"));
        p.text(field, x, ry);
        ry += 8;
        for (boolean query : new boolean[]{false, true}) {
          ry += 22;
          p.theme.bodyFont(p, 13);
          p.fill(p.theme.color_by_name("muted"));
          p.text(query ? "query" : "index", x, ry);
          float tx = x + 52;
          try {
            for (MongoT.Token t : ix.mongot.analyze(field, text, query)) {
              p.theme.monoFont(p, 13);
              float tw = p.textWidth(t.term()) + 14;
              if (tx + tw > x + w) {
                p.fill(p.theme.color_by_name("muted"));
                p.text("…", tx, ry);
                break;
              }
              p.fill(p.theme.color_by_name("token_fill"));
              p.rect(tx, ry - 15, tw, 21, 4);
              p.fill(p.theme.foreground);
              p.text(t.term(), tx + 7, ry);
              tx += tw + 5;
            }
          } catch (Exception e) {
            p.fill(p.theme.color_by_name("red"));
            p.text(MongoDarkTheme.fit(p, e.getMessage(), w - 60), tx, ry);
          }
        }
        ry += 42;
      }
      super.draw(p, step);
    }
  }

  /** A $search operator, the Lucene query mongot builds for it, and what it matches; a variation per query. */
  final class QuerySlide extends MongoTSlide {
    private final List<String> labels = new ArrayList<>(queries.keySet());

    QuerySlide() {
      super("$search, translated by mongot");
    }

    @Override
    public int getNumberOfVariations() {
      return labels.size();
    }

    @Override
    public void draw(ProcessCene p, int step) {
      String label = labels.get(getCurrentVariationIndex());
      Document q = queries.get(label);
      Index ix = playgrounds.get(3);  // explicit first, then dynamic: text, tokens and numbers all present
      float margin = p.theme.margin;
      p.theme.header(p, label + "  ·  on " + ix.name, getTitle());
      float top = 240, w = (p.width - 2 * margin - 30) * 0.42f, h = p.height - top - 110;
      float y = panel(p, "$search", margin, top, w, h);
      lines(p, pretty(q), margin + 16, y, w - 32, 14, p.theme.foreground, 26);

      float x2 = margin + w + 30, w2 = p.width - margin - x2;
      MongoT.Result r = (ix.mongot != null) ? ix.mongot.search(q, 5) : null;
      y = panel(p, "Lucene query", x2, top, w2, h * 0.55f);
      if (r == null || r.error() != null) {
        lines(p, List.of(r == null ? String.valueOf(ix.error) : r.error()), x2 + 16, y, w2 - 32, 14, p.theme.color_by_name("red"), 12);
      } else {
        lines(p, List.of(r.query().toString()), x2 + 16, y, w2 - 32, 13, p.theme.color_by_name("green"), 14);
        float y3 = panel(p, "Matches", x2, top + h * 0.55f + 34, w2, h * 0.45f - 34);
        List<String> out = new ArrayList<>();
        out.add(r.total() + (r.total() == 1 ? " match" : " matches"));
        for (MongoT.Hit hit : r.hits()) {
          out.add(String.format("%.4f  %s", hit.score(), hit.document() == null ? "?" : hit.document().getString("name")));
        }
        lines(p, out, x2 + 16, y3, w2 - 32, 14, p.theme.foreground, 8);
      }
      super.draw(p, step);
    }
  }

  /** Every query against every playground mapping: what matches, and what mongot refuses. */
  final class MatrixSlide extends MongoTSlide {
    MatrixSlide() {
      super("One document, seven queries, six mappings");
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = p.theme.margin;
      p.theme.header(p, "the same $search on each mdb.link/typeset mapping, run by mongot", getTitle());
      float name_w = 190, col_w = (p.width - 2 * margin - name_w) / playgrounds.size();
      float y = 250;
      p.theme.bodyFont(p, 14);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      for (int i = 0; i < playgrounds.size(); i++) {
        float cx = margin + name_w + i * col_w + col_w / 2;
        p.fill(p.theme.foreground);
        p.text(MongoDarkTheme.fit(p, playgrounds.get(i).title, col_w - 8), cx, y - 18);
        p.theme.monoFont(p, 10);
        p.fill(p.theme.color_by_name("muted"));
        p.text(MongoDarkTheme.fit(p, playgrounds.get(i).name, col_w - 8), cx, y - 2);
        p.theme.bodyFont(p, 14);
      }
      float row_h = Math.min(56, (p.height - 150 - y) / queries.size());
      y += 8;
      List<String> hover = null;
      int hover_color = p.theme.foreground;
      for (Map.Entry<String, Document> q : queries.entrySet()) {
        p.noStroke();
        p.fill(p.theme.color_by_name("token_fill"));
        p.rect(margin - 10, y + 3, p.width - 2 * margin + 20, row_h - 6, 8);
        p.theme.monoFont(p, 15);
        p.fill(p.theme.foreground);
        p.textAlign(PApplet.LEFT, PApplet.CENTER);
        p.text(q.getKey(), margin, y + row_h / 2);
        if (hovering(p, margin - 10, y + 3, name_w, row_h - 6)) {
          hover = pretty(q.getValue());
          hover_color = p.theme.foreground;
        }
        p.textAlign(PApplet.CENTER, PApplet.CENTER);
        for (int i = 0; i < playgrounds.size(); i++) {
          Index ix = playgrounds.get(i);
          float cx = margin + name_w + i * col_w + col_w / 2;
          MongoT.Result r = (ix.mongot != null) ? ix.mongot.search(q.getValue(), 1) : null;
          if (r == null || r.error() != null) {
            p.theme.bodyFont(p, 12);
            p.fill(p.theme.color_by_name("red"));
            String msg = (r == null) ? "no index" : r.error().replaceFirst("^\\w+: ", "");
            p.text(MongoDarkTheme.fit(p, "error: " + msg, col_w - 12), cx, y + row_h / 2);
            if (hovering(p, cx - col_w / 2, y + 3, col_w, row_h - 6)) {
              hover = List.of(ix.name + ":", r == null ? String.valueOf(ix.error) : r.error());
              hover_color = p.theme.color_by_name("red");
            }
          } else if (r.total() > 0) {
            p.theme.bodyFont(p, 16);
            p.fill(p.theme.color_by_name("green"));
            p.text("match", cx, y + row_h / 2 - 7);
            p.theme.monoFont(p, 11);
            p.fill(p.theme.color_by_name("muted"));
            p.text(String.format("score %.3f", r.hits().get(0).score()), cx, y + row_h / 2 + 12);
          } else {
            p.theme.bodyFont(p, 16);
            p.fill(p.theme.color_by_name("axis"));
            p.text("no match", cx, y + row_h / 2);
          }
        }
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        y += row_h;
      }
      if (hover != null) popup(p, hover, hover_color);
      super.draw(p, step);
    }
  }

  public static void main(String[] args) {
    ProcessCene.run(MongoTOverviewPresentation.class.getName());
  }
}
