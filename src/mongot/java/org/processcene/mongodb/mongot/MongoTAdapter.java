package org.processcene.mongodb.mongot;

import org.bson.Document;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.ProcessCene;
import org.processcene.core.ResponseDocument;
import org.processcene.core.SearchEngineAdapter;
import org.processcene.core.SearchRequest;
import org.processcene.core.SearchResponse;
import org.processcene.mongodb.search.MongoDBSearchRequest;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * A SearchEngineAdapter over mongot running in this JVM (see MongoT): the avatars' documents indexed with a
 * MongoDB Search index definition, by mongot's own code, into an in-memory Lucene index; no mongod, no
 * connection string. Kept apart from MongoDBSearchAdapter on purpose: that one talks to a real deployment
 * through mongod; this one gives slides mongot's insides (its Lucene fields, analyzers and queries), which a
 * deployment doesn't expose.
 * <p>
 * Takes a MongoTSearchRequest or a MongoDBSearchRequest (its search_operator), so one request can run on both.
 */
public class MongoTAdapter implements SearchEngineAdapter {
  public final MongoT mongot;
  private final List<DocumentAvatar> avatars;
  private final Map<Document, Integer> avatar_ids = new IdentityHashMap<>();
  public String error;

  public MongoTAdapter(String index_name, Document definition, List<DocumentAvatar> avatars) throws Exception {
    this.avatars = avatars;
    List<Document> docs = new ArrayList<>();
    for (DocumentAvatar a : avatars) {
      Document d = new Document(a.document);
      d.putIfAbsent("_id", a.id);
      docs.add(d);
      avatar_ids.put(d, a.id);
    }
    this.mongot = new MongoT(index_name, definition, docs);
  }

  @Override
  public SearchResponse search(SearchRequest request) {
    SearchResponse response = new SearchResponse();
    Document search = switch (request) {
      case MongoTSearchRequest r -> r.search;
      case MongoDBSearchRequest r -> r.search_operator;
      default -> null;
    };
    if (search == null) {
      response.error = "MongoTAdapter can't run a " + request.getClass().getSimpleName();
      return response;
    }
    long start = System.nanoTime();
    MongoT.Result result = mongot.search(search, ProcessCene.MAX_DOCS);
    response.query_time = (System.nanoTime() - start) / 1_000_000;
    response.error = result.error();
    response.parsed_query = (result.query() != null) ? result.query().toString() : null;
    response.num_found = result.total();
    for (MongoT.Hit hit : result.hits()) {
      ResponseDocument rd = new ResponseDocument();
      Integer id = avatar_ids.get(hit.document());
      rd.id = (id != null) ? id : -1;
      rd.score = hit.score();
      rd.explain = mongot.explain(search, hit.lucene_doc());
      if (hit.document() != null) rd.fields.putAll(hit.document());
      response.max_score = Math.max(response.max_score, hit.score());
      response.documents.add(rd);
    }
    return response;
  }

  @Override
  public List<DocumentAvatar> getDocuments() {
    return avatars;
  }
}
