package org.processcene.lucene;

import org.processcene.AllAnalyzersSlide;
import org.processcene.core.BulletPointsSlide;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.ProcessCene;
import org.processcene.mongodb.search.MongoDarkTheme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lucene-level look at a few strings: lists them, indexes them as one document each
 * (InvertedIndexSlide, lucene.standard), then analyzes each one (AllAnalyzersSlide).
 * <p>
 * bin/processcene org.processcene.lucene.LuceneOverviewPresentation "First string" "Second string"
 */
public class LuceneOverviewPresentation extends ProcessCene {

  public LuceneOverviewPresentation(String[] texts) {
    super();

    setTheme(new MongoDarkTheme());

    LuceneAnalyzer lucene_analyzers = new LuceneAnalyzer();

    // One document per string; ids are 1-based, as InvertedIndexSlide expects
    List<DocumentAvatar> documents = new ArrayList<>();
    for (int i = 0; i < texts.length; i++) {
      Map<String, Object> doc = new HashMap<>();
      doc.put("id", i + 1);
      doc.put("title", texts[i]);
      doc.put("type", "doc");
      documents.add(new DocumentAvatar(doc));
    }

    add(new BulletPointsSlide("Strings", texts));
    for (String text : texts) {
      add(new AllAnalyzersSlide("Analysis: " + text, lucene_analyzers, text));
    }
    for (String analyzerName : lucene_analyzers.getAnalyzerNames()) {
      add(new InvertedIndexSlide("Inverted Index", documents, lucene_analyzers, analyzerName)
          .stepPerDocument(false));
    }
    for (String text : texts) {
      for (String analyzerName : lucene_analyzers.getAnalyzerNames()) {
        add(new FieldStorageSlide("Field Storage", text, lucene_analyzers, analyzerName));
      }
      add(new QueryParsingSlide("Query Parsing", text));
    }
  }

  public static void main(String[] args) {
    // Each command-line argument is a string to present; see bin/processcene
    ProcessCene.run(new LuceneOverviewPresentation(args));
  }
}
