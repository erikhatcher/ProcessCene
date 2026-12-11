package org.processcene.lucene;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.MultiTerms;
import org.apache.lucene.index.PostingsEnum;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.search.DocIdSetIterator;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.processcene.core.BaseSlide;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.ProcessCene;

import java.io.IOException;
import java.util.List;

public class InvertedIndexSlide extends BaseSlide {

  private LuceneAnalyzer text_analyzer = new LuceneAnalyzer();
  private List<DocumentAvatar> documents;
  private String analyzer_name = "lucene.standard";  // must be one of LuceneAnalyzer's names

  public InvertedIndexSlide(String title, List<DocumentAvatar> docs) {
    super(title);
    documents = docs;
  }

  public InvertedIndexSlide(String title, List<DocumentAvatar> docs, String analyzer_name) {
    this(title, docs);

    this.analyzer_name = analyzer_name;
  }

  /** Index with a shared LuceneAnalyzer; analyzer_name must be one of its names (e.g. "lucene.standard"). */
  public InvertedIndexSlide(String title, List<DocumentAvatar> docs, LuceneAnalyzer text_analyzer, String analyzer_name) {
    this(title, docs, analyzer_name);

    this.text_analyzer = text_analyzer;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
//    documents = p.documents;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (step == 0) {
      step = documents.size();
      // p.text("Inverted Index Demonstration", p.width / 2, p.height / 2);
    }

    if (p.theme.brand_layout) {
      drawBranded(p, step);
      super.draw(p, step);
      return;
    }

    ByteBuffersDirectory index = new ByteBuffersDirectory();

    // TODO: Make analyzer name variations
    Analyzer analyzer = text_analyzer.getAnalyzer(analyzer_name);
    try {
      IndexWriter writer = new IndexWriter(index, new IndexWriterConfig(analyzer));

      for (int i = 0; i < step; i++) {
        DocumentAvatar d = documents.get(i);

        Document doc = new Document();
        doc.add(new StringField("id", "" + d.id, Field.Store.YES));
        doc.add(new StringField("type", d.type, Field.Store.YES));
        doc.add(new TextField("title", d.title, Field.Store.YES));
        // TODO: Add all other fields
        writer.addDocument(doc);
      }
      writer.close();
    } catch (Exception e) {
      System.err.println(e.getLocalizedMessage());
    }

    float x = 20;
    float y = p.textAscent() + p.textDescent() + 10;

    for (int i = 0; i < step; i++) {
      DocumentAvatar d = documents.get(i);
      d.draw(p, x, y);
      p.text(d.title, x, y);
      y += 70;
    }

    x = 500;
    y = 50;
    float top_of_postings_y = y - p.textAscent();
    /*
          Other index stats: avg field length?

          term | df |      postings list        |
          foo  |  3 |  "

     */
    try {
      IndexReader reader = DirectoryReader.open(index);
      Terms terms = MultiTerms.getTerms(reader, "title");

      float df_x = x + p.textWidth("XXXXXXXXXXXXX");
      float posting_list_x = df_x + p.textWidth("XXX");

      if (terms != null) {
        p.text("Term", x, y);
        p.text("df", df_x, y);
        String postings_list_header = "Postings List";
        p.text(postings_list_header, posting_list_x, y);

        // draw line under posting list header row
        p.line(x, y + p.textDescent(), posting_list_x + p.textWidth(postings_list_header), y + p.textDescent());

        y += p.textAscent() + p.textDescent() + 15;

        TermsEnum terms_enum = terms.iterator();
        while (terms_enum.next() != null) {
          int df = terms_enum.docFreq();
          String term_value = terms_enum.term().utf8ToString();

          p.text(term_value, x, y);
          p.text(df, df_x, y);

          PostingsEnum postings = terms_enum.postings(null);
          while (postings.nextDoc() != DocIdSetIterator.NO_MORE_DOCS) {
            int id = Integer.parseInt(reader.storedFields().document(postings.docID()).get("id"));

            documents.get(id - 1).draw(p, posting_list_x + 30 * (id - 1), y - p.textAscent() - p.textDescent());
          }
          // horizontal line under posting
          p.line(x, y + p.textDescent(), posting_list_x + p.textWidth(postings_list_header), y + p.textDescent());

          y += p.textAscent() + p.textDescent() + 15;
        }

        // draw lines for the columns
        p.line(df_x - 5, top_of_postings_y, df_x - 5, y - p.textAscent() - p.textDescent());
        p.line(posting_list_x - 5, top_of_postings_y, posting_list_x - 5, y - p.textAscent() - p.textDescent());
      }
    } catch (IOException e) {
      throw new RuntimeException(e);
    }

    super.draw(p, step);
  }

  /** Index the first `count` documents with the slide's analyzer. */
  private ByteBuffersDirectory build_index(int count) throws IOException {
    ByteBuffersDirectory index = new ByteBuffersDirectory();
    Analyzer analyzer = text_analyzer.getAnalyzer(analyzer_name);
    try (IndexWriter writer = new IndexWriter(index, new IndexWriterConfig(analyzer))) {
      for (int i = 0; i < count; i++) {
        DocumentAvatar d = documents.get(i);
        Document doc = new Document();
        doc.add(new StringField("id", "" + d.id, Field.Store.YES));
        doc.add(new StringField("type", d.type, Field.Store.YES));
        doc.add(new TextField("title", d.title, Field.Store.YES));
        writer.addDocument(doc);
      }
    }
    return index;
  }

  /** Branded layout: documents as cards on the left, term dictionary + postings table on the right. */
  private void drawBranded(ProcessCene p, int step) {
    float left = p.theme.margin;
    float top = p.theme.header(p, "Inverted index  ·  analyzer " + analyzer_name, title);
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    int axis = p.theme.color_by_name("axis");

    // documents
    p.theme.monoFont(p, 14);
    p.fill(muted);
    p.text("DOCUMENTS", left, top);
    float y = top + 20;
    for (int i = 0; i < step; i++) {
      DocumentAvatar d = documents.get(i);
      boolean newest = (i == step - 1) && step < documents.size();
      p.stroke(newest ? accent : axis);
      p.strokeWeight(1.5f);
      p.fill(p.theme.color_by_name("token_fill"));
      p.rect(left, y, 520, 56, 10);
      d.on = false;
      d.drawBadge(p, left + 14, y + 13);
      p.noStroke();
      p.theme.bodyFont(p, 21);
      p.fill(p.theme.foreground);
      p.text(d.title, left + 60, y + 36);
      y += 70;
    }

    // term dictionary + postings
    float tx = 720;
    float df_x = tx + 230;
    float post_x = df_x + 80;
    float row_h = 40;
    y = top;
    p.theme.monoFont(p, 14);
    p.fill(muted);
    p.text("TERM", tx, y);
    p.text("DF", df_x, y);
    p.text("POSTINGS", post_x, y);
    y += 14;
    p.stroke(axis);
    p.strokeWeight(1);
    p.line(tx, y, p.width - left, y);

    try (IndexReader reader = DirectoryReader.open(build_index(step))) {
      Terms terms = MultiTerms.getTerms(reader, "title");
      if (terms == null) return;
      TermsEnum terms_enum = terms.iterator();
      while (terms_enum.next() != null) {
        String term_value = terms_enum.term().utf8ToString();
        int df = terms_enum.docFreq();
        float row_mid = y + row_h / 2;

        p.noStroke();
        p.theme.monoFont(p, 18);
        p.fill(df > 1 ? accent : p.theme.foreground);
        p.text(term_value, tx, row_mid + 6);
        p.fill(muted);
        p.text("" + df, df_x, row_mid + 6);

        PostingsEnum postings = terms_enum.postings(null);
        float bx = post_x;
        while (postings.nextDoc() != DocIdSetIterator.NO_MORE_DOCS) {
          int id = Integer.parseInt(reader.storedFields().document(postings.docID()).get("id"));
          DocumentAvatar d = documents.get(id - 1);
          d.on = false;
          d.drawBadge(p, bx, row_mid - 15);
          bx += 40;
        }

        y += row_h;
        p.stroke(axis);
        p.strokeWeight(1);
        p.line(tx, y, p.width - left, y);
        if (y > p.height - 110) break; // keep clear of the footer
      }
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  @Override
  public int getNumberOfSteps() {
    return documents.size();
  }
}
