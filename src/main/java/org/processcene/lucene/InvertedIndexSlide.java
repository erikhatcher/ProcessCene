package org.processcene.lucene;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.FieldType;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexOptions;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.MultiTerms;
import org.apache.lucene.index.PostingsEnum;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.DocIdSetIterator;
import org.apache.lucene.search.Explanation;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.util.BytesRef;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.processcene.core.BaseSlide;
import org.processcene.core.DocumentAvatar;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class InvertedIndexSlide extends BaseSlide {

  // Its own LuceneAnalyzer plus "lucene.english" (stemming), so inverted index slides can show it
  // without adding English to every deck that loops over the shared analyzers
  private LuceneAnalyzer text_analyzer = new LuceneAnalyzer()
      .addAnalyzer("lucene.english", new EnglishAnalyzer());
  private List<DocumentAvatar> documents;
  private String analyzer_name = "lucene.standard";  // must be one of LuceneAnalyzer's names
  // Hover (branded layout): a term row or a postings badge shows details and highlights the
  // matching text in the document cards. Off in tour mode, where the mouse is wherever it happens to be.
  private static final boolean HOVER_ENABLED = System.getenv("PROCESSCENE_TOUR") == null;

  // "title" as a TextField, plus offsets, so hover can point at where each occurrence is
  private static final FieldType TITLE_TYPE = new FieldType(TextField.TYPE_STORED);
  static {
    TITLE_TYPE.setIndexOptions(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS_AND_OFFSETS);
    TITLE_TYPE.freeze();
  }

  private boolean step_per_document = true;  // false: no steps, just the full index (step 0 draws all documents)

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
        doc.add(new Field("title", d.title, TITLE_TYPE));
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
    float[] card_y = new float[step];
    for (int i = 0; i < step; i++) {
      DocumentAvatar d = documents.get(i);
      card_y[i] = y;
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
    float header_y = y;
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
      String hovered_term = null;   // set when the mouse is on a term's row (outside its badges)
      int hovered_doc = -1;         // Lucene docID, set when the mouse is on a postings badge
      float hovered_row_y = 0;
      while (terms_enum.next() != null) {
        String term_value = terms_enum.term().utf8ToString();
        int df = terms_enum.docFreq();
        float row_mid = y + row_h / 2;
        boolean row_hovered = HOVER_ENABLED && hovered_term == null
            && p.mouseX >= tx && p.mouseX < p.width - left && p.mouseY >= y && p.mouseY < y + row_h;
        if (row_hovered) {
          hovered_term = term_value;
          hovered_row_y = y;
          p.noStroke();
          p.fill(p.theme.color_by_name("token_fill"));
          p.rect(tx - 8, y + 1, p.width - left - tx + 8, row_h - 1, 6);
        }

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
          boolean badge_hovered = row_hovered && PApplet.dist(p.mouseX, p.mouseY, bx + 15, row_mid) <= 17;
          if (badge_hovered) hovered_doc = postings.docID();
          d.on = badge_hovered;
          d.drawBadge(p, bx, row_mid - 15);
          d.on = false;
          bx += 40;
        }

        y += row_h;
        p.stroke(axis);
        p.strokeWeight(1);
        p.line(tx, y, p.width - left, y);
        if (y > p.height - 110) { // keep clear of the footer, and say how many terms didn't fit
          int not_shown = 0;
          while (terms_enum.next() != null) not_shown++;
          if (not_shown > 0) {
            p.noStroke();
            p.theme.monoFont(p, 14);
            p.fill(p.theme.color_by_name("amber"));
            p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
            p.text("+ " + not_shown + " MORE " + (not_shown == 1 ? "TERM" : "TERMS") + " NOT SHOWN", p.width - left, header_y);
            p.textAlign(PApplet.LEFT, PApplet.BASELINE);
          }
          break;
        }
      }

      if (hovered_term != null) {
        drawHover(p, reader, terms, hovered_term, hovered_doc, card_y, left);
      }
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  /** One occurrence of a term in a document */
  private record Occurrence(int doc_index, int position, int start_offset, int end_offset) {}

  /**
   * Details for the hovered term (or, if a badge is hovered, that term in that document), and its
   * occurrences highlighted in the document cards.
   */
  private void drawHover(ProcessCene p, IndexReader reader, Terms terms, String term_value, int hovered_doc,
                         float[] card_y, float left) throws IOException {
    TermsEnum te = terms.iterator();
    if (!te.seekExact(new BytesRef(term_value))) return;
    int df = te.docFreq();
    long ttf = te.totalTermFreq();
    int doc_count = terms.getDocCount();

    // Every occurrence, from the postings (positions + offsets)
    List<Occurrence> occurrences = new ArrayList<>();
    PostingsEnum postings = te.postings(null, PostingsEnum.ALL);
    StringBuilder per_doc = new StringBuilder();
    int hovered_index = -1;
    List<Integer> hovered_positions = new ArrayList<>();
    List<String> hovered_offsets = new ArrayList<>();
    int hovered_freq = 0;
    while (postings.nextDoc() != DocIdSetIterator.NO_MORE_DOCS) {
      int index = Integer.parseInt(reader.storedFields().document(postings.docID()).get("id")) - 1;
      String title = documents.get(index).title;
      int freq = postings.freq();
      if (per_doc.length() > 0) per_doc.append("  ");
      per_doc.append("d").append(index + 1).append("\u00d7").append(freq);
      for (int i = 0; i < freq; i++) {
        int pos = postings.nextPosition();
        Occurrence o = new Occurrence(index, pos, postings.startOffset(), postings.endOffset());
        boolean in_hovered = (postings.docID() == hovered_doc);
        if (hovered_doc < 0 || in_hovered) occurrences.add(o);
        if (in_hovered) {
          hovered_positions.add(pos);
          String span = (o.start_offset() >= 0 && o.end_offset() <= title.length())
              ? " \"" + title.substring(o.start_offset(), o.end_offset()) + "\"" : "";
          hovered_offsets.add(o.start_offset() + "\u2013" + o.end_offset() + span);
        }
      }
      if (postings.docID() == hovered_doc) {
        hovered_index = index;
        hovered_freq = freq;
      }
    }

    // Highlight the occurrences in the document cards (same geometry as the card loop above)
    p.push();
    for (Occurrence o : occurrences) {
      if (o.doc_index() >= card_y.length) continue;
      DocumentAvatar d = documents.get(o.doc_index());
      if (o.start_offset() < 0 || o.end_offset() > d.title.length() || o.start_offset() >= o.end_offset()) continue;
      float cy = card_y[o.doc_index()];
      p.theme.bodyFont(p, 21);
      float x = left + 60 + p.textWidth(d.title.substring(0, o.start_offset()));
      String span = d.title.substring(o.start_offset(), o.end_offset());
      p.noStroke();
      p.fill(p.theme.color_by_name("accent"));
      p.rect(x - 3, cy + 36 - p.textAscent() - 3, p.textWidth(span) + 6, p.textAscent() + p.textDescent() + 6, 5);
      p.fill(p.theme.background);
      p.text(span, x, cy + 36);
      d.on = true;
      d.drawBadge(p, left + 14, cy + 13);
      d.on = false;
    }
    p.pop();

    // Details
    String heading;
    String subheading;
    List<String[]> rows = new ArrayList<>();
    if (hovered_index >= 0) {
      heading = term_value;
      subheading = "IN D" + (hovered_index + 1);
      rows.add(new String[]{"term frequency", String.valueOf(hovered_freq)});
      rows.add(new String[]{"positions", join(hovered_positions)});
      rows.add(new String[]{"offsets", String.join(", ", hovered_offsets)});
      // BM25, as Lucene's default similarity scores this term alone against this doc
      Explanation e = new IndexSearcher(reader).explain(new TermQuery(new Term("title", term_value)), hovered_doc);
      Explanation dl = find(e, "dl,");
      Explanation avgdl = find(e, "avgdl,");
      if (dl != null) {
        rows.add(new String[]{"field length", fmt(dl.getValue()) + (avgdl != null ? "  (avg " + fmt(avgdl.getValue()) + ")" : "")});
      }
      rows.add(new String[]{"BM25 score", String.format("%.4f", e.getValue().floatValue())});
    } else {
      heading = term_value;
      subheading = "TERM";
      StringBuilder hex = new StringBuilder();
      BytesRef br = new BytesRef(term_value);
      for (int i = 0; i < br.length; i++) hex.append(i > 0 ? " " : "").append(String.format("%02x", br.bytes[br.offset + i]));
      rows.add(new String[]{"UTF-8 bytes", br.length + "  [" + hex + "]"});
      rows.add(new String[]{"doc freq", df + " of " + doc_count + " docs"});
      rows.add(new String[]{"total term freq", String.valueOf(ttf)});
      double idf = Math.log(1 + (doc_count - df + 0.5) / (df + 0.5));
      rows.add(new String[]{"BM25 idf", String.format("%.4f", idf)});
      rows.add(new String[]{"postings", per_doc.toString()});
      rows.add(new String[]{"", "hover a badge for that document"});
    }
    drawDetailsBox(p, heading, subheading, rows);
  }

  private static String join(List<Integer> values) {
    StringBuilder sb = new StringBuilder();
    for (int v : values) sb.append(sb.length() > 0 ? ", " : "").append(v);
    return sb.toString();
  }

  private static String fmt(Number n) {
    double d = n.doubleValue();
    return (d == Math.rint(d)) ? String.valueOf((long) d) : String.format("%.2f", d);
  }

  /** Depth-first search of an Explanation tree for a detail whose description starts with prefix. */
  private static Explanation find(Explanation e, String prefix) {
    if (e.getDescription().startsWith(prefix)) return e;
    for (Explanation child : e.getDetails()) {
      Explanation found = find(child, prefix);
      if (found != null) return found;
    }
    return null;
  }

  private void drawDetailsBox(ProcessCene p, String heading, String subheading, List<String[]> rows) {
    float pad = 16, row_h = 26, label_w = 190;
    p.push();
    p.theme.monoFont(p, 16);
    float value_w = 0;
    for (String[] r : rows) value_w = Math.max(value_w, p.textWidth(r[1]));
    p.theme.monoFont(p, 26);
    float w = Math.max(Math.max(label_w + value_w, p.textWidth(heading)) + 2 * pad, 320);
    float h = pad + 26 + 26 + 4 + rows.size() * row_h + pad;

    // Beside the mouse, flipped to stay on screen
    float bx = p.mouseX + 18, by = p.mouseY + 18;
    if (bx + w > p.width - 8) bx = p.mouseX - 18 - w;
    if (by + h > p.height - 8) by = p.mouseY - 18 - h;
    bx = Math.max(8, bx);
    by = Math.max(8, by);

    p.stroke(p.theme.color_by_name("accent"));
    p.strokeWeight(1.5f);
    p.fill(p.theme.background, 240);
    p.rect(bx, by, w, h, 10);
    p.noStroke();

    float y = by + pad + 26;
    p.theme.monoFont(p, 26);
    p.fill(p.theme.color_by_name("accent"));
    p.text(heading, bx + pad, y);
    y += 26;
    p.theme.monoFont(p, 13);
    p.fill(p.theme.color_by_name("muted"));
    p.text(subheading, bx + pad, y);
    y += row_h + 4;

    p.theme.monoFont(p, 16);
    for (String[] r : rows) {
      p.fill(p.theme.color_by_name("muted"));
      p.text(r[0], bx + pad, y);
      p.fill(r[0].isEmpty() ? p.theme.color_by_name("muted") : p.theme.foreground);
      p.text(r[1], bx + pad + label_w, y);
      y += row_h;
    }
    p.pop();
  }

  /** builder-style: true (default) adds one document per step; false shows only the finished index */
  public InvertedIndexSlide stepPerDocument(boolean step_per_document) {
    this.step_per_document = step_per_document;
    return this;
  }

  @Override
  public int getNumberOfSteps() {
    return step_per_document ? documents.size() : 0;
  }
}
