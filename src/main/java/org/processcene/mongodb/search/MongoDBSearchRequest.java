package org.processcene.mongodb.search;

import org.bson.Document;
import org.bson.json.JsonWriterSettings;
import org.processcene.core.SearchRequest;

public class MongoDBSearchRequest implements SearchRequest {

  private final String label;

  /**
   * The `$search` operator as plain BSON, eg. `{"text": {"query": "...", "path": "..."}}`.
   * Deliberately a raw Document rather than the driver's `com.mongodb.client.model.search`
   * builders, so the slides show the same JSON an Atlas user would write.
   */
  public Document search_operator;
  public String query_string;

  public MongoDBSearchRequest(String label, String query_string, Document so) {
    search_operator = so;
    this.label = label;
    this.query_string = query_string;
  }

  @Override
  public String toString() {
    return search_operator.toJson(JsonWriterSettings.builder().indent(true).build());
  }

  @Override
  public String getLabel() {
    return label;
  }
}
