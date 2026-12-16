package org.processcene.mongodb.mongot;

import org.bson.Document;
import org.processcene.core.SearchRequest;

/**
 * A $search stage body for MongoTAdapter, as plain BSON: { text: { query, path } }, { compound: ... }, with
 * returnStoredSource, highlight and the rest beside the operator, as a MongoDB Search user writes it.
 * MongoTAdapter also takes a MongoDBSearchRequest, so the same request can run against both.
 */
public class MongoTSearchRequest implements SearchRequest {
  private final String label;
  public final Document search;

  public MongoTSearchRequest(String label, Document search) {
    this.label = label;
    this.search = search;
  }

  @Override
  public String getLabel() {
    return label;
  }

  @Override
  public String toString() {
    return search.toJson();
  }
}
