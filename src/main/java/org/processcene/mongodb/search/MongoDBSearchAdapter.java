package org.processcene.mongodb.search;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.BsonArray;
import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.ProcessCene;
import org.processcene.core.ResponseDocument;
import org.processcene.core.SearchEngineAdapter;
import org.processcene.core.SearchRequest;
import org.processcene.core.SearchResponse;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.mongodb.client.model.Aggregates.limit;
import static com.mongodb.client.model.Aggregates.project;
import static com.mongodb.client.model.Projections.fields;
import static com.mongodb.client.model.Projections.include;
import static com.mongodb.client.model.Projections.meta;
import static com.mongodb.client.model.Projections.metaSearchScore;

public class MongoDBSearchAdapter implements SearchEngineAdapter {
  public final MongoDatabase database;
  public final MongoClient client;
  public final MongoCollection<Document> collection;
  private final Map<Object, Integer> doc_map = new HashMap<>();  // _id (ObjectId or String) -> avatar index
  public Document subset_filter = null;
  private List<Document> documents = new ArrayList<>();
  /** Run a second explain() aggregation per search to fill SearchResponse.explain. */
  public boolean fetch_explain = true;
  /** Search index to query; null uses the server's default ("default"). */
  public String index_name = null;

  /**
   * The connection string from the environment: {@code MONGODB_URI}, falling back to the older
   * {@code ATLAS_URI} so existing setups keep working. Null if neither is set.
   */
  public static String uriFromEnv() {
    String uri = System.getenv("MONGODB_URI");
    return (uri != null && !uri.isBlank()) ? uri : System.getenv("ATLAS_URI");
  }

  private static final Pattern TLS_CA_FILE = Pattern.compile("([?&])tlsCAFile=([^&]*)");

  /**
   * {@code MongoClients.create(uri)}, plus support for a {@code tlsCAFile=<path>} URI option (which
   * the Java driver ignores): the PEM CA certificate(s) at that path are trusted for TLS. That's
   * what a local MongoDB Community + Search install (bin/install mdb-community) needs, e.g.
   * {@code mongodb://localhost:27017/?tls=true&directConnection=true&tlsCAFile=.../tls/ca.pem}
   */
  // TODO: consider an export mode (e.g. PROCESSCENE_MONGODB_LOG=<file>) that writes out every MongoDB
  //  pipeline a deck runs, and maybe every driver command too, with or without the responses. Every
  //  client is made here, so a driver CommandListener (MongoClientSettings.addCommandListener) would see
  //  them all, including the queries AsYouTypeSlide and Setup run themselves. Mind credentials in output.
  public static MongoClient createClient(String uri) {
    Matcher m = TLS_CA_FILE.matcher(uri);
    if (!m.find()) {
      return MongoClients.create(uri);
    }
    String ca_file = URLDecoder.decode(m.group(2), StandardCharsets.UTF_8);
    String rest = uri.substring(0, m.start()) + m.group(1) + uri.substring(m.end());
    rest = rest.replace("?&", "?").replace("&&", "&").replaceAll("[?&]$", "");

    SSLContext ssl_context;
    try (InputStream in = Files.newInputStream(Path.of(ca_file))) {
      KeyStore trust_store = KeyStore.getInstance(KeyStore.getDefaultType());
      trust_store.load(null, null);
      int i = 0;
      for (Certificate cert : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
        trust_store.setCertificateEntry("ca" + i++, cert);
      }
      TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
      tmf.init(trust_store);
      ssl_context = SSLContext.getInstance("TLS");
      ssl_context.init(null, tmf.getTrustManagers(), null);
    } catch (Exception e) {
      throw new IllegalArgumentException("Can't load tlsCAFile " + ca_file + ": " + e, e);
    }

    return MongoClients.create(MongoClientSettings.builder()
        .applyConnectionString(new ConnectionString(rest))
        .applyToSslSettings(b -> b.enabled(true).context(ssl_context))
        .build());
  }

  public MongoDBSearchAdapter(String database, String collection) {
    this(uriFromEnv(), database, collection, null);
  }

  public MongoDBSearchAdapter(String uri, String database, String collection) {
    this(uri, database, collection, null);
  }

  public MongoDBSearchAdapter(String database, String collection, List<Bson> doc_selector) {
    this(uriFromEnv(), database, collection, doc_selector);
  }

  public MongoDBSearchAdapter(String uri, String db, String coll, List<Bson> doc_selector) {
    this.client = createClient(uri);
    this.database = this.client.getDatabase(db);
    this.collection = this.database.getCollection(coll);

    List<Bson> ds = doc_selector;
    if (ds == null) {
      // Load every document, but only what the slides use (_id for cross-referencing, title for labels).
      // Pulling whole movie documents (plot, fullplot, poster, embeddings...) took minutes over the network.
      ds = Arrays.asList(
          new Document("$match", new Document()),
          new Document("$project", new Document("title", 1)));
    }

    List<Document> docs = new ArrayList<>();
    try {
      // A client connects lazily, on its first command; ping first so connecting (DNS, TLS, auth)
      // and loading the documents are timed separately.
      long start = System.currentTimeMillis();
      database.runCommand(new Document("ping", 1));
      long connected = System.currentTimeMillis();
      docs = collection.aggregate(ds).into(new ArrayList<>());
      long end = System.currentTimeMillis();
      System.out.println("MongoDBSearchAdapter " + collection.getNamespace().getFullName()
          + ": connected: " + (connected - start) + "ms, loaded " + docs.size() + " docs: " + (end - connected) + "ms");

      //System.out.println(collection.aggregate(ds).explain());  // TODO: capture and report?
    } catch (Exception e) {
      // TODO: handle better?
      System.err.println(e.getMessage());

      throw e;
    }

    // The first `ProcessCene.MAX_DOCS` are all we keep, unless we're after ALL of them
    documents = (doc_selector == null) ?
        docs :
        docs.subList(0, (docs.size() > ProcessCene.MAX_DOCS) ? ProcessCene.MAX_DOCS : docs.size());

    long start = System.currentTimeMillis();
    List<Object> ids = new ArrayList<>();
    for (int i = 0; i < documents.size(); i++) {
      Document doc = documents.get(i);
      int index = i + 1; // cross-reference for each doc to know where in the list it is
      doc.put("index", index);

      // _id as is: an ObjectId, or a String like the entities collection's "title-The Matrix"
      Object id = doc.get("_id");
      ids.add(id);
      doc_map.put(id, index); // cross-ref to know where an _id is in the full list
    }
    long end = System.currentTimeMillis();
    System.out.println("MongoDBSearchAdapter: building obj_id cross-ref: " + (end - start) + "ms");

    // Build a selector for this subset of documents, so all searches are filtered by it
    if (doc_selector != null) {
      //      "in": {
      //        "path": "_id",
      //            "value": [ObjectId("5ca4bbcea2dd94ee58162a72"), ObjectId("5ca4bbcea2dd94ee58162a91")]
      //      }
      // `in` needs _id indexed for it: ObjectIds are by default, string _ids need a "token" mapping
      subset_filter = new Document("in", new Document("path", "_id").append("value", ids));
//    System.out.println("subset_filter = " + subset_filter);
    }
  }

  @Override
  public SearchResponse search(SearchRequest request) {
    MongoDBSearchRequest asr = (MongoDBSearchRequest) request;

    // Build the $search stage as plain BSON - the operator document, plus the stage-level
    // options that sit alongside it:
    //   { "$search": { <operator>, "scoreDetails": true, "tracking": { "searchTerms": "..." } } }
    Document operator = (subset_filter != null)
        ? new Document("compound", new Document("filter", List.of(subset_filter))
            .append("must", List.of(asr.search_operator)))
        : asr.search_operator;

    Document search_body = new Document();
    if (index_name != null) search_body.append("index", index_name);
    search_body.putAll(operator);
    search_body.append("scoreDetails", true);
    // Total matches for SearchResponse.num_found: exact up to 1,000, a lower bound past that
    search_body.append("count", new Document("type", "lowerBound"));

    Bson search_stage = new Document("$search", search_body);

    System.out.println("MongoDBSearchAdapter search_stage: " + search_body.toJson());

    // TODO: Note/doc this - the aggregation call to bring, say, 14k docs into a List takes many seconds
    Bson limit_stage = limit(10);

    Bson project_stage = project(fields(  // Include _id
        include("title", "cast", "genres"),
        metaSearchScore("score"),
        meta("scoreDetails", "searchScoreDetails")
    ));
    // ...and the count, from $$SEARCH_META, on every hit
    Bson search_meta_stage = new Document("$set", new Document("search_meta", "$$SEARCH_META"));

    List<Bson> search_results = new ArrayList<>();
    SearchResponse response = new SearchResponse();
    try {


      long start = System.currentTimeMillis();
      AggregateIterable<Document> aggregate = collection.aggregate(Arrays.asList(search_stage, project_stage, limit_stage, search_meta_stage));
      for (Document document : aggregate) {
        search_results.add(document);
      }
      long end = System.currentTimeMillis();
      long query_time = end - start;
      response.query_time = query_time;
      response.num_found = search_results.isEmpty() ? 0 : ((Document) search_results.get(0)).get("search_meta", Document.class)
          .get("count", Document.class).get("lowerBound", Number.class).longValue();
      response.num_found_is_lower_bound = response.num_found >= 1000;
      System.out.println("MongoDBSearchAdapter: search aggregate: " + query_time + "ms");

    } catch (Exception e) {
      response.error = e.getMessage();
    }

    // explain() is a nice-to-have: a failure here must not mask a successful search.
    // It's a second round trip per query, so decks that don't show it can turn it off.
    if (fetch_explain) try {
      Document explain = collection.aggregate(Arrays.asList(search_stage, project_stage)).explain();
      response.explain = extractSearchExplain(explain);
    } catch (Exception e) {
      System.err.println("MongoDBSearchAdapter: explain() failed: " + e.getMessage());
    }

    for (int i = 0; i < search_results.size(); i++) {
      Bson hit = search_results.get(i);
      BsonDocument atlas_doc = hit.toBsonDocument();
      Object id = ((Document) hit).get("_id");
      Integer index = doc_map.get(id);
      if (index == null) continue;  // not one of the loaded documents

      ResponseDocument rd = new ResponseDocument();

      Document document = documents.get(index - 1);
      rd.id = index;  //

      rd.fields.put("_id", id);
      rd.fields.put("title", document.getString("title"));
      float score = (float) atlas_doc.getDouble("score").getValue();
      if (score > response.max_score) response.max_score = score;
      rd.score = score;
      rd.explain = prettyScoreDetails(0, atlas_doc.getDocument("scoreDetails"));
      rd.fields.put("score_details", atlas_doc.get("scoreDetails"));

      response.documents.add(rd);
    }

//    response.print();

    response.parsed_query = "TBD: pull what explain() provides";
    return response;
  }

  /**
   * Pull mongot's explain out of an aggregate explain. The internal stage name differs by
   * server version:
   *   - older:  stages[0].$_internalSearchMongotRemote.explain
   *   - 9.0+:   stages[0].$_internalDocumentResultsAndMetadata.source.$search.explain
   */
  private String extractSearchExplain(Document explain) {
    List<Document> stages = explain.getList("stages", Document.class);
    if (stages == null || stages.isEmpty()) return null;
    Document first = stages.get(0);

    Document legacy = first.get("$_internalSearchMongotRemote", Document.class);
    if (legacy != null && legacy.get("explain") != null) {
      return legacy.get("explain").toString();
    }

    Document results = first.get("$_internalDocumentResultsAndMetadata", Document.class);
    if (results != null) {
      Document source = results.get("source", Document.class);
      Document search = (source != null) ? source.get("$search", Document.class) : null;
      if (search != null && search.get("explain") != null) {
        return search.get("explain").toString();
      }
    }

    System.err.println("MongoDBSearchAdapter: unrecognized explain shape, stage keys = " + first.keySet());
    return null;
  }

  private String prettyScoreDetails(int indentLevel, BsonDocument scoreDetails) {
    String spaces = " ".repeat(indentLevel);

    StringBuilder output = new StringBuilder();

    output.append(spaces + scoreDetails.getDouble("value").doubleValue() + ", " +
        scoreDetails.getString("description").getValue() + "\n");
    BsonArray details = scoreDetails.getArray("details");
    for (org.bson.BsonValue detail : details) {
      output.append(prettyScoreDetails(indentLevel + 2, (BsonDocument) detail));
    }

    return output.toString();
  }


//  @Override
//  public List<SearchRequest> getQueries() {
//    return queries;
//  }

  @Override
  public List<DocumentAvatar> getDocuments() {
    List<DocumentAvatar> docs = new ArrayList<>();

    int index = 1;
    for (Document raw_document : documents) {
      //      System.out.println("raw_document = " + raw_document.toJson());

      Map<String, Object> d = new HashMap<>();

      d.put("id", index);
      d.put("title", raw_document.getString("title"));
      d.put("type", "movie");

      for (String f : raw_document.keySet()) {
        d.put(f, raw_document.get(f));
      }


      docs.add(new DocumentAvatar(d));

      index++;
    }

    return docs;
  }
}
