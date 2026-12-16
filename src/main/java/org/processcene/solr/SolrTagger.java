package org.processcene.solr;

import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.processcene.core.Tagger;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

/**
 * Calls a Solr Tagger request handler (/tag) on a local Solr.
 * <p>
 * Never throws: on any failure it returns {"error": "<a readable sentence>"}, so a slide can
 * render the message instead of crashing.
 */
public class SolrTagger implements Tagger {
  private static final String SOLR = SolrConfig.hostPort();

  private final String tagger_collection;

  public SolrTagger(String collection) {
    super();

    tagger_collection = collection;
  }

  @Override
  public JSONObject tag(String input) {
    HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();
    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create("http://" + SOLR + "/solr/" + tagger_collection + "/tag" +
            "?overlaps=NO_SUB&tagsLimit=5000" +
            "&fl=*&wt=json&indent=on&echoParams=all"))
        .timeout(Duration.ofSeconds(30))
        .header("Content-Type", "text/plain")
        .POST(HttpRequest.BodyPublishers.ofString(input))
        .build();

    HttpResponse<String> response;
    try {
      response = client.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (ConnectException e) {
      return error("Solr isn't answering at " + SOLR + ".");
    } catch (HttpTimeoutException e) {
      return error("Solr at " + SOLR + " didn't respond in time.");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return error("Interrupted while calling Solr at " + SOLR + ".");
    } catch (Exception e) {
      return error("Couldn't call Solr at " + SOLR + ": " + e);
    }

    int status = response.statusCode();
    if (status == 404) {
      // Solr answers a missing collection or handler with an HTML page, not JSON
      return error("No \"" + tagger_collection + "\" collection, or it has no /tag handler, at " + SOLR + ".");
    }

    Object parsed;
    try {
      parsed = new JSONParser().parse(response.body());
    } catch (Exception e) {
      return error("Solr at " + SOLR + " returned HTTP " + status + " with a non-JSON response.");
    }
    if (!(parsed instanceof JSONObject)) {
      return error("Solr at " + SOLR + " returned HTTP " + status + " with an unexpected response.");
    }

    JSONObject json = (JSONObject) parsed;
    // Solr's own JSON errors look like {"error": {"msg": ..., "code": ...}}; flatten to a string
    Object solr_error = json.get("error");
    if (solr_error != null || status >= 400) {
      String msg = null;
      if (solr_error instanceof JSONObject) {
        Object m = ((JSONObject) solr_error).get("msg");
        if (m != null) msg = m.toString();
      } else if (solr_error != null) {
        msg = solr_error.toString();
      }
      return error("Solr returned HTTP " + status + (msg != null ? ": " + msg : "."));
    }

    return json;
  }

  @SuppressWarnings("unchecked")
  private static JSONObject error(String message) {
    JSONObject o = new JSONObject();
    o.put("error", message);
    return o;
  }
}
