package org.processcene.mongodb.mongot;

import com.xgen.mongot.featureflag.FeatureFlags;
import com.xgen.mongot.featureflag.dynamic.DynamicFeatureFlagRegistry;
import com.xgen.mongot.index.IndexMetricsUpdater;
import com.xgen.mongot.index.analyzer.AnalyzerRegistry;
import com.xgen.mongot.index.analyzer.wrapper.LuceneAnalyzer;
import com.xgen.mongot.index.definition.IndexDefinition;
import com.xgen.mongot.index.definition.SearchIndexDefinition;
import com.xgen.mongot.index.ingestion.BsonDocumentProcessor;
import com.xgen.mongot.index.lucene.document.DefaultIndexingPolicy;
import com.xgen.mongot.index.lucene.document.builder.DocumentBlockBuilder;
import com.xgen.mongot.index.lucene.query.LuceneSearchQueryFactoryDistributor;
import com.xgen.mongot.index.lucene.synonym.LuceneSynonymRegistry;
import com.xgen.mongot.index.lucene.util.LuceneDocumentIdEncoder;
import com.xgen.mongot.index.query.OperatorQuery;
import com.xgen.mongot.index.query.QueryOptimizationFlags;
import com.xgen.mongot.index.query.SearchQuery;
import com.xgen.mongot.index.version.Generation;
import com.xgen.mongot.index.version.GenerationId;
import com.xgen.mongot.index.version.IndexFormatVersion;
import com.xgen.mongot.metrics.MeterAndFtdcRegistry;
import com.xgen.mongot.metrics.PerIndexMetricsFactory;
import com.xgen.mongot.util.BsonUtils;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.analysis.tokenattributes.OffsetAttribute;
import org.apache.lucene.analysis.tokenattributes.PositionIncrementAttribute;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.FieldInfo;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;
import org.apache.lucene.util.BytesRef;
import org.bson.BsonBinary;
import org.bson.BsonDocument;
import org.bson.BsonObjectId;
import org.bson.BsonString;
import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.types.ObjectId;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * mongot, MongoDB Search's own Java code, running in this JVM: no mongod, no connection string. Hand it an index
 * definition and some documents, and it parses and validates the definition, builds its analyzers, indexes the
 * documents into an in-memory Lucene index the way mongot does, translates $search operators into Lucene
 * queries and runs them. The Lucene index it builds is open for introspection: fields, terms, files.
 * <p>
 * Needs .install/mongot/mongot.jar (bin/install mongot), which build.gradle puts on the classpath when it's there.
 * These are mongot's internal APIs, pinned to whatever commit the jar was built from; expect churn.
 */
public class MongoT implements AutoCloseable {
  /** Building every stock analyzer is slow, so one registry is shared by definitions without custom analyzers. */
  private static AnalyzerRegistry stock_registry;

  public final String name;
  public final Document definition_json;
  public final SearchIndexDefinition definition;
  public final AnalyzerRegistry registry;
  public final Analyzer index_analyzer;
  public final Analyzer query_analyzer;
  public final List<Document> documents;
  public final Directory directory = new ByteBuffersDirectory();
  public final DirectoryReader reader;
  private final PerIndexMetricsFactory metrics;
  private final LuceneSearchQueryFactoryDistributor query_factory;
  /** Lucene doc id of each root document -> its source document */
  private final Map<Integer, Document> by_lucene_doc = new TreeMap<>();
  public final long index_ms;

  /**
   * @param definition an index definition as you'd give createSearchIndex: { mappings, typeSets, analyzers, ... }
   * @throws Exception mongot's own parse/validation errors (BsonParseException etc.), which say what's wrong
   */
  public MongoT(String name, Document definition, List<Document> documents) throws Exception {
    long start = System.currentTimeMillis();
    this.name = name;
    this.definition_json = definition;
    this.documents = documents;
    this.definition = SearchIndexDefinition.fromBson(withMetadata(name, definition));
    this.registry = this.definition.getAnalyzers().isEmpty() ? stockRegistry()
        : AnalyzerRegistry.factory().create(this.definition.getAnalyzers(), true);
    this.index_analyzer = LuceneAnalyzer.indexAnalyzer(this.definition, registry);
    this.query_analyzer = LuceneAnalyzer.queryAnalyzer(this.definition, registry);
    this.metrics = new PerIndexMetricsFactory(IndexMetricsUpdater.NAMESPACE,
        MeterAndFtdcRegistry.createWithSimpleRegistries(), new GenerationId(new ObjectId(), Generation.CURRENT));

    var policy = DefaultIndexingPolicy.create(index_analyzer,
        this.definition.createFieldDefinitionResolver(IndexFormatVersion.CURRENT),
        new IndexMetricsUpdater.IndexingMetricsUpdater(metrics, IndexDefinition.Type.SEARCH),
        FeatureFlags.getDefault());
    IndexWriterConfig config = new IndexWriterConfig(index_analyzer);
    config.setUseCompoundFile(false);
    int next_doc = 0;
    try (IndexWriter writer = new IndexWriter(directory, config)) {
      for (Document d : documents) {
        BsonDocument bson = d.toBsonDocument();
        DocumentBlockBuilder builder = policy.createBuilder(LuceneDocumentIdEncoder.encodeDocumentId(bson.get("_id")));
        BsonDocumentProcessor.process(BsonUtils.documentToRaw(bson), builder);
        List<org.apache.lucene.document.Document> block = builder.buildBlock();
        writer.addDocuments(block);
        // In a block, the root document comes last (embedded documents first)
        next_doc += block.size();
        by_lucene_doc.put(next_doc - 1, d);
      }
      writer.forceMerge(1);
      writer.commit();
    }
    this.reader = DirectoryReader.open(directory);
    this.query_factory = LuceneSearchQueryFactoryDistributor.create(this.definition, IndexFormatVersion.CURRENT,
        registry, LuceneSynonymRegistry.create(registry, Map.of(), Optional.empty()),
        new IndexMetricsUpdater.QueryingMetricsUpdater(metrics), false, FeatureFlags.getDefault(),
        DynamicFeatureFlagRegistry.empty());
    this.index_ms = System.currentTimeMillis() - start;
  }

  static synchronized AnalyzerRegistry stockRegistry() throws Exception {
    if (stock_registry == null) stock_registry = AnalyzerRegistry.factory().create(List.of(), true);
    return stock_registry;
  }

  /** The metadata mongot needs but a createSearchIndex body doesn't carry. */
  static BsonDocument withMetadata(String name, Document definition) {
    BsonDocument d = definition.toBsonDocument();
    d.putIfAbsent("indexID", new BsonObjectId(new ObjectId()));
    d.putIfAbsent("name", new BsonString(name));
    d.putIfAbsent("database", new BsonString("processcene"));
    d.putIfAbsent("lastObservedCollectionName", new BsonString("documents"));
    d.putIfAbsent("collectionUUID", new BsonBinary(UUID.randomUUID(), UuidRepresentation.STANDARD));
    return d;
  }

  /** Parses a definition without indexing anything; returns null if mongot accepts it, else its error. */
  public static String validate(Document definition) {
    try {
      SearchIndexDefinition.fromBson(withMetadata("check", definition));
      return null;
    } catch (Throwable e) {
      return e.getClass().getSimpleName() + ": " + e.getMessage();
    }
  }

  /** mongot's normalized form of the parsed definition (defaults filled in, metadata included). */
  public Document normalized() {
    return Document.parse(definition.toBson().toJson());
  }

  // ---------- analysis ----------

  public record Token(String term, int position, int start, int end) {}

  /**
   * Runs a Lucene field's analyzer (e.g. "$type:string/description") over text: index time (the field's analyzer)
   * or query time (its searchAnalyzer).
   */
  public List<Token> analyze(String lucene_field, String text, boolean query_time) throws IOException {
    List<Token> out = new ArrayList<>();
    Analyzer a = query_time ? query_analyzer : index_analyzer;
    try (TokenStream ts = a.tokenStream(lucene_field, text)) {
      CharTermAttribute term = ts.addAttribute(CharTermAttribute.class);
      OffsetAttribute offset = ts.addAttribute(OffsetAttribute.class);
      PositionIncrementAttribute inc = ts.addAttribute(PositionIncrementAttribute.class);
      ts.reset();
      int position = -1;
      while (ts.incrementToken()) {
        position += inc.getPositionIncrement();
        out.add(new Token(term.toString(), position, offset.startOffset(), offset.endOffset()));
      }
      ts.end();
    }
    return out;
  }

  /** A named analyzer from mongot's registry (lucene.standard, lucene.english, ..., or a custom one). */
  public List<Token> analyzeWith(String analyzer_name, String text) throws IOException {
    List<Token> out = new ArrayList<>();
    try (TokenStream ts = registry.getAnalyzer(analyzer_name).tokenStream("f", text)) {
      CharTermAttribute term = ts.addAttribute(CharTermAttribute.class);
      OffsetAttribute offset = ts.addAttribute(OffsetAttribute.class);
      PositionIncrementAttribute inc = ts.addAttribute(PositionIncrementAttribute.class);
      ts.reset();
      int position = -1;
      while (ts.incrementToken()) {
        position += inc.getPositionIncrement();
        out.add(new Token(term.toString(), position, offset.startOffset(), offset.endOffset()));
      }
      ts.end();
    }
    return out;
  }

  // ---------- querying ----------

  public record Hit(Document document, float score, int lucene_doc) {}

  public record Result(String operator_json, Query query, List<Hit> hits, long total, String error) {}

  /** The Lucene query mongot builds for a $search stage body ({ text: {...} }, { compound: {...} }, ...). */
  public Query translate(Document search) throws Exception {
    BsonDocument stage = search.toBsonDocument();
    stage.putIfAbsent("index", new BsonString(name));
    SearchQuery sq = SearchQuery.fromBson(stage);
    if (!(sq instanceof OperatorQuery oq)) throw new IllegalArgumentException("not an operator query (a collector?)");
    return query_factory.createQuery(oq.operator(), reader, Optional.empty(), QueryOptimizationFlags.DEFAULT_OPTIONS);
  }

  public Result search(Document search, int n) {
    try {
      Query q = translate(search);
      IndexSearcher searcher = new IndexSearcher(reader);
      TopDocs top = searcher.search(q, Math.max(1, n));
      List<Hit> hits = new ArrayList<>();
      for (ScoreDoc sd : top.scoreDocs) {
        hits.add(new Hit(by_lucene_doc.get(sd.doc), sd.score, sd.doc));
      }
      return new Result(search.toJson(), q, hits, top.totalHits.value(), null);
    } catch (Throwable e) {
      return new Result(search.toJson(), null, List.of(), 0, e.getClass().getSimpleName() + ": " + e.getMessage());
    }
  }

  public String explain(Document search, int lucene_doc) {
    try {
      return new IndexSearcher(reader).explain(translate(search), lucene_doc).toString();
    } catch (Throwable e) {
      return e.getMessage();
    }
  }

  // ---------- introspection ----------

  /** A Lucene field in the index mongot built, with what it holds. */
  public record IndexField(String name, String index_options, boolean norms, String doc_values, int point_dims,
                           long terms, long docs, List<String> sample_terms) {}

  public List<IndexField> fields() throws IOException {
    List<IndexField> out = new ArrayList<>();
    for (LeafReaderContext leaf : reader.leaves()) {
      for (FieldInfo fi : leaf.reader().getFieldInfos()) {
        long n_terms = 0, n_docs = 0;
        List<String> sample = new ArrayList<>();
        Terms terms = leaf.reader().terms(fi.name);
        if (terms != null) {
          n_docs = terms.getDocCount();
          TermsEnum te = terms.iterator();
          BytesRef t;
          while ((t = te.next()) != null) {
            n_terms++;
            if (sample.size() < 12) sample.add(printable(t));
          }
        }
        out.add(new IndexField(fi.name, fi.getIndexOptions().toString(), fi.hasNorms(),
            fi.getDocValuesType().toString(), fi.getPointDimensionCount(), n_terms, n_docs, sample));
      }
    }
    return out;
  }

  private static String printable(BytesRef t) {
    for (int i = t.offset; i < t.offset + t.length; i++) {
      int b = t.bytes[i] & 0xff;
      if (b < 0x20 || b == 0x7f) return t.toString();  // binary (encoded numbers, ids): show the bytes
    }
    return t.utf8ToString();
  }

  /** Bytes per Lucene file extension (tim, doc, pos, pay, nvd, dvd, kdd, fdt, ...). */
  public Map<String, Long> fileSizes() throws IOException {
    Map<String, Long> out = new TreeMap<>();
    for (String f : directory.listAll()) {
      int dot = f.lastIndexOf('.');
      if (dot > 0) out.merge(f.substring(dot + 1), directory.fileLength(f), Long::sum);
    }
    return out;
  }

  @Override
  public void close() throws IOException {
    reader.close();
    directory.close();
  }
}
