package org.processcene.solr;

/**
 * Where the decks look for Solr. Defaults to a local Solr; set SOLR_URL (e.g. http://solr:8983 in the
 * devcontainer) to point somewhere else.
 */
public final class SolrConfig {
  private SolrConfig() {}

  /** Base URL with no trailing slash and no "/solr" path, e.g. "http://localhost:8983". */
  public static String baseUrl() {
    String url = System.getenv("SOLR_URL");
    if (url == null || url.isBlank()) {
      return "http://localhost:8983";
    }
    url = url.trim();
    while (url.endsWith("/")) {
      url = url.substring(0, url.length() - 1);
    }
    return url;
  }

  /** "host:port", for messages and for code that builds its own "http://" prefix. */
  public static String hostPort() {
    return baseUrl().replaceFirst("^https?://", "");
  }
}
