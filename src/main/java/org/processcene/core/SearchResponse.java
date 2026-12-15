package org.processcene.core;

import java.util.ArrayList;
import java.util.List;

public class SearchResponse {
  // hits
  // errors
  public String error;
  public float max_score = 0.0f;

  public List<ResponseDocument> documents = new ArrayList<>();
  // Total matches, not just the documents returned (those are capped, e.g. at 10). -1: unknown.
  public long num_found = -1;
  // num_found is only a lower bound (MongoDB's count "lowerBound" is exact up to 1,000)
  public boolean num_found_is_lower_bound = false;
  public String explain; // TODO: Implement?  For Atlas it's the explain(), for Solr it'd be the full debug node output, for Lucene (??)
  public String parsed_query;
  public long query_time = -1;

  /** "1,234 matches", "1,000+ matches", or (total unknown) the count of returned documents. */
  public String matches() {
    if (num_found < 0) return documents.size() + (documents.size() == 1 ? " result" : " results");
    return String.format("%,d", num_found) + (num_found_is_lower_bound ? "+" : "") + (num_found == 1 ? " match" : " matches");
  }

  public void print() {
    System.out.println("SearchResponse: ");
    System.out.println("  error: " + error);
    System.out.println("  parsed_query: " + parsed_query);
    System.out.println("  max_score: " + max_score);
    System.out.println("  explain: " + explain);

    for (ResponseDocument document : documents) {
      System.out.println("  * " + document.id + " " + document.score + " :: " + document.fields.get("_id") + " :: " + document.fields.get("title"));
    }

  }
}

//public class AtlasResponse {
//  public List<Document> documents = new ArrayList<>();
//  public Document explain = null;
//  public String error = null;
//}
