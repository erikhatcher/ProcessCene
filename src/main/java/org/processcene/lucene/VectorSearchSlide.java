package org.processcene.lucene;

import org.apache.lucene.analysis.core.SimpleAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.KnnFloatVectorField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.FloatVectorValues;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.KnnVectorValues;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.index.VectorSimilarityFunction;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.KnnFloatVectorQuery;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;
import processing.core.PImage;
import processing.core.PVector;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.apache.lucene.search.DocIdSetIterator.NO_MORE_DOCS;

public class VectorSearchSlide extends BaseSlide {
  private static int MAX_PIXELS = 400;
  private final List<float[]> sample_vectors;
  private final float[] query_vector;  // 2-d, like the sample vectors
  private int k = 2;  // how many nearest documents the KNN query returns
  private static final int LAST_STEP = 3;
  private boolean final_only = false;  // each variation shows its last step, with no steps to get there
  private final PImage[] doc_images = new PImage[10];  // icons for numbers 0 - 9
  private final PImage[] doc_images_inverted = new PImage[10];  // icons for numbers 0 - 9
  private PImage search_icon;
  private PImage lucene_logo;

  public VectorSearchSlide(String title, List<float[]> vectors, float[] query_vector) {
    super(title);

    sample_vectors = vectors;
    this.query_vector = query_vector;
  }

  /**
   * How many nearest documents the KNN query returns (default 2). With as many documents as k, every one comes
   * back whatever the similarity; k = 1 shows which document each similarity function picks.
   */
  public VectorSearchSlide k(int k) {
    this.k = k;
    return this;
  }

  /**
   * Show each variation (Euclidean, Cosine) only as its last step: the vectors, the query, the hits and the
   * full narrative at once, so the spacebar goes straight from one similarity to the other.
   */
  public VectorSearchSlide finalOnly() {
    this.final_only = true;
    return this;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    for (int i = 0; i < 10; i++) {
      doc_images[i] = p.loadImage(p.getFilePathFromResources("Assets/normal/" + i + "_10x.png"));
      doc_images[i].resize(30, 30);
      doc_images_inverted[i] = p.loadImage(p.getFilePathFromResources("Assets/normal/" + i + "_Inverted10x.png"));
      doc_images_inverted[i].resize(30, 30);
    }

    lucene_logo = p.loadImage(p.getFilePathFromResources("lucene_green_300.png"));
    lucene_logo.resize(300, 0);

    search_icon = p.loadImage(p.getFilePathFromResources("Assets/normal/Technical_ATLAS_Search10x.png"));
    search_icon.resize(30, 30);
  }

  @Override
  public void draw(ProcessCene p, int step) {
    int real_step = step;
    if (final_only) step = LAST_STEP;
    if (p.theme.brand_layout) {
      drawBranded(p, step);
      super.draw(p, real_step);
      return;
    }

    if (lucene_logo != null) {
      p.image(lucene_logo, 10, 10);
    }


    try {
      ByteBuffersDirectory index = new ByteBuffersDirectory();
      IndexWriter writer = new IndexWriter(index, new IndexWriterConfig(new SimpleAnalyzer()));

      for (int i = 0; i < sample_vectors.size(); i++) {
        Document doc = new Document();
        doc.add(new StringField("id", "" + (i + 1), Field.Store.YES));
        doc.add(new KnnFloatVectorField("vector", sample_vectors.get(i),
            (getCurrentVariation() == 1) ? VectorSimilarityFunction.EUCLIDEAN : VectorSimilarityFunction.COSINE));
        writer.addDocument(doc);
      }

      writer.close();

      p.translate(p.width / 2, p.height / 2);
      p.line(-MAX_PIXELS, 0, MAX_PIXELS, 0);
      p.line(0, -MAX_PIXELS, 0, MAX_PIXELS);
      p.text((getCurrentVariation() == 1) ? "Euclidean" : "Cosine", -MAX_PIXELS, -MAX_PIXELS + p.textAscent());

      DirectoryReader r = DirectoryReader.open(index);

      int[] lucene_docid_to_sample_index = new int[sample_vectors.size()];
      for (LeafReaderContext ctx : r.leaves()) {
        FloatVectorValues vectorValues = ctx.reader().getFloatVectorValues("vector");
        if (vectorValues != null) {
          StoredFields storedFields = ctx.reader().storedFields();
          // As of Lucene 10, vector values are iterated with a separate iterator whose
          // index() gives the ordinal to look the vector up by.
          KnnVectorValues.DocIndexIterator vector_iterator = vectorValues.iterator();
          while (vector_iterator.nextDoc() != NO_MORE_DOCS) {
            float[] v = vectorValues.vectorValue(vector_iterator.index());
            Document d = storedFields.document(vector_iterator.docID(), Set.of("id"));
            int id = Integer.parseInt(d.get("id"));

            // TODO: this is a hack until I figure out how to retrieve stored vectors by docid
            lucene_docid_to_sample_index[vector_iterator.docID()] = id - 1;

            PVector pv = vector_for(v[0], v[1]);
            p.line(0, 0, pv.x, pv.y);
            p.circle(pv.x, pv.y, 2);
            p.image(doc_images[id], pv.x, pv.y - p.textAscent() - p.textDescent());
          }
        }
      }

      if (step > 0) {
        IndexSearcher searcher = new IndexSearcher(r);
        float[] v = query_vector;
        PVector query_point = vector_for(v[0], v[1]);
        p.stroke(p.theme.color_by_name("spring_green"));
        p.line(0, 0, query_point.x, query_point.y);
        p.circle(query_point.x, query_point.y, 2);
        p.image(search_icon, query_point.x, query_point.y - p.textAscent() - p.textDescent());

        if (step > 1) {
          TopDocs nearest_docs = searcher.search(new KnnFloatVectorQuery("vector", v, k), 10);
          for (ScoreDoc scoreDoc : nearest_docs.scoreDocs) {
            int sample_index = lucene_docid_to_sample_index[scoreDoc.doc];
            v = sample_vectors.get(sample_index);
            PVector result_vector = vector_for(v[0], v[1]);
            p.image(doc_images_inverted[sample_index + 1], result_vector.x, result_vector.y - p.textAscent() - p.textDescent());

            if (step > 2) {
              p.stroke(p.theme.color_by_name("spring_green"));
              if (getCurrentVariation() == 1) {
                // Euclidean
                p.line(result_vector.x, result_vector.y, query_point.x, query_point.y);
              } else {
                p.noFill();
                float h1 = query_point.heading();
                float h2 = result_vector.heading();
                if (h1 < h2) {
                  p.arc(0, 0, 100, 100, h1, h2);
                } else {
                  p.arc(0, 0, 200, 200, h2, h1);
                }
              }
            }
          }
        }
      }


    } catch (IOException e) {
      throw new RuntimeException(e);
    }

    super.draw(p, real_step);
  }

  // ---------- branded layout ----------

  private String[] stepText() {
    return new String[]{
        "Each document is embedded as a vector.",
        "The query is embedded the same way.",
        "KNN returns the k = " + k + (k == 1 ? " nearest document." : " nearest documents."),
        null // depends on the similarity function, see similarity_text()
    };
  }

  // Hover (branded layout): coordinates for the query, the indexed document plus its similarity to
  // the query for a document.

  private int cached_variation = -1;
  private List<Integer> cached_hits = new ArrayList<>(); // sample indexes, nearest first
  private List<Float> cached_scores = new ArrayList<>();

  private String similarity_name() {
    return (getCurrentVariation() == 1) ? "Euclidean" : "Cosine";
  }

  private String similarity_text() {
    return (getCurrentVariation() == 1)
        ? "Euclidean: closeness is the straight-line distance."
        : "Cosine: closeness is the angle between vectors.";
  }

  /** Index the sample vectors and run the KNN query once per variation; draw() then only renders. */
  private void ensure_search() throws IOException {
    if (cached_variation == getCurrentVariation()) return;
    ByteBuffersDirectory index = new ByteBuffersDirectory();
    VectorSimilarityFunction f = (getCurrentVariation() == 1) ? VectorSimilarityFunction.EUCLIDEAN : VectorSimilarityFunction.COSINE;
    try (IndexWriter writer = new IndexWriter(index, new IndexWriterConfig(new SimpleAnalyzer()))) {
      for (int i = 0; i < sample_vectors.size(); i++) {
        Document doc = new Document();
        doc.add(new StringField("id", "" + i, Field.Store.YES));
        doc.add(new KnnFloatVectorField("vector", sample_vectors.get(i), f));
        writer.addDocument(doc);
      }
    }
    List<Integer> hits = new ArrayList<>();
    List<Float> scores = new ArrayList<>();
    try (DirectoryReader r = DirectoryReader.open(index)) {
      IndexSearcher searcher = new IndexSearcher(r);
      TopDocs top = searcher.search(new KnnFloatVectorQuery("vector", query_vector, k), k);
      StoredFields stored = searcher.storedFields();
      for (ScoreDoc sd : top.scoreDocs) {
        hits.add(Integer.parseInt(stored.document(sd.doc, Set.of("id")).get("id")));
        scores.add(sd.score);
      }
    }
    cached_hits = hits;
    cached_scores = scores;
    cached_variation = getCurrentVariation();
  }

  private void drawBranded(ProcessCene p, int step) {
    try {
      ensure_search();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }

    float left = p.theme.margin;
    float y = p.theme.header(p, "Vector search  ·  k-nearest neighbors in Lucene", title);

    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    int axis = p.theme.color_by_name("axis");
    int fill = p.theme.color_by_name("token_fill");
    int doc_stroke = p.theme.color_by_name("token_stroke");
    int query_color = p.theme.color_by_name("lime");

    // ---- narrative on the left: one line per step, current step highlighted ----
    p.theme.monoFont(p, 15);
    p.fill(accent);
    p.text("SIMILARITY: " + similarity_name().toUpperCase(), left, y);
    y += 50;
    String[] step_text = stepText();
    for (int i = 0; i <= step && i < step_text.length; i++) {
      String line = (step_text[i] != null) ? step_text[i] : similarity_text();
      boolean current = (i == step);
      p.noStroke();
      p.fill(current ? accent : fill);
      p.circle(left + 16, y - 7, 32);
      p.theme.monoFont(p, 15);
      p.fill(current ? p.theme.background : muted);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text("" + (i + 1), left + 16, y - 2);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 22);
      p.fill(current ? p.theme.foreground : muted);
      p.text(line, left + 48, y);
      y += 56;
    }

    // results table once KNN has run
    if (step >= 2) {
      y += 10;
      p.theme.monoFont(p, 15);
      p.fill(muted);
      p.text("RANK   DOC   SCORE", left + 48, y);
      y += 30;
      for (int r = 0; r < cached_hits.size(); r++) {
        p.fill(r == 0 ? accent : p.theme.foreground);
        p.text(String.format("#%d     d%d    %.4f", r + 1, cached_hits.get(r) + 1, cached_scores.get(r)), left + 48, y);
        y += 26;
      }
    }

    // ---- plot on the right ----
    float cx = p.width * 0.70f;
    float cy = 480;
    float scale = 270;
    p.pushMatrix();
    p.translate(cx, cy);

    p.stroke(axis);
    p.strokeWeight(1);
    p.noFill();
    p.circle(0, 0, 2 * scale); // unit circle: helps read cosine
    p.line(-scale - 20, 0, scale + 20, 0);
    p.line(0, -scale - 20, 0, scale + 20);
    p.theme.monoFont(p, 12);
    p.fill(muted);
    p.noStroke();
    p.text("+1", scale + 6, -6);
    p.text("+1", 6, -scale - 6);

    int hovered_doc = -1;
    boolean hovered_query = false;
    if (step >= 1
        && PApplet.dist(p.mouseX, p.mouseY, cx + query_vector[0] * scale, cy - query_vector[1] * scale) <= 15) {
      hovered_query = true;
    }

    // documents
    for (int i = 0; i < sample_vectors.size(); i++) {
      float[] v = sample_vectors.get(i);
      float px = v[0] * scale, py = -v[1] * scale;
      if (!hovered_query && hovered_doc < 0 && PApplet.dist(p.mouseX, p.mouseY, cx + px, cy + py) <= 17) {
        hovered_doc = i;
        p.noStroke();
        p.fill(p.theme.color_by_name("accent"), 70);
        p.circle(px, py, 48);
      }
      boolean hit = step >= 2 && cached_hits.contains(i);
      p.stroke(hit ? accent : doc_stroke);
      p.strokeWeight(hit ? 2.5f : 1.5f);
      p.line(0, 0, px, py);
      p.fill(hit ? accent : fill);
      p.circle(px, py, 34);
      p.noStroke();
      p.theme.monoFont(p, 15);
      p.fill(hit ? p.theme.background : p.theme.foreground);
      p.textAlign(PApplet.CENTER, PApplet.CENTER);
      p.text("d" + (i + 1), px, py - 1);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    }

    if (step >= 1) {
      float qx = query_vector[0] * scale, qy = -query_vector[1] * scale;

      if (step >= 3) {
        p.stroke(accent);
        p.strokeWeight(2);
        p.noFill();
        for (int i : cached_hits) {
          float[] v = sample_vectors.get(i);
          if (getCurrentVariation() == 1) {
            // Euclidean: dashed straight line query -> doc
            float dx = v[0] * scale - qx, dy = -v[1] * scale - qy;
            int dashes = 14;
            for (int d = 0; d < dashes; d += 2) {
              p.line(qx + dx * d / dashes, qy + dy * d / dashes, qx + dx * (d + 1) / dashes, qy + dy * (d + 1) / dashes);
            }
          } else {
            // Cosine: arc between the query angle and the doc angle
            float hq = PApplet.atan2(qy, qx);
            float hd = PApplet.atan2(-v[1] * scale, v[0] * scale);
            float r = 70 + 40 * cached_hits.indexOf(i);
            p.arc(0, 0, 2 * r, 2 * r, Math.min(hq, hd), Math.max(hq, hd));
          }
        }
      }

      p.stroke(query_color);
      p.strokeWeight(2.5f);
      p.line(0, 0, qx, qy);
      p.noStroke();
      p.fill(query_color);
      p.circle(qx, qy, 30);
      p.theme.monoFont(p, 15);
      p.fill(p.theme.background);
      p.textAlign(PApplet.CENTER, PApplet.CENTER);
      p.text("q", qx, qy - 2);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    }
    p.popMatrix();

    if (hovered_query) {
      List<String[]> rows = new ArrayList<>();
      rows.add(new String[]{"x", String.format("%.4f", query_vector[0])});
      rows.add(new String[]{"y", String.format("%.4f", query_vector[1])});
      drawDetailsBox(p, "q", "QUERY VECTOR", rows);
    } else if (hovered_doc >= 0) {
      drawDetailsBox(p, "d" + (hovered_doc + 1), "DOCUMENT", documentRows(hovered_doc, step));
    }
  }

  /** The document as indexed, plus how it relates to the query once the query is shown. */
  private List<String[]> documentRows(int i, int step) {
    float[] v = sample_vectors.get(i);
    float[] q = query_vector;
    boolean euclidean = getCurrentVariation() == 1;
    List<String[]> rows = new ArrayList<>();
    rows.add(new String[]{"id", "\"" + i + "\"  (StringField, stored)"});
    rows.add(new String[]{"vector", String.format("[%.4f, %.4f]  (KnnFloatVectorField, %s)", v[0], v[1],
        euclidean ? "EUCLIDEAN" : "COSINE")});
    double magnitude = Math.hypot(v[0], v[1]);
    rows.add(new String[]{"|v|", String.format("%.4f", magnitude)});
    rows.add(new String[]{"angle", String.format("%.1f\u00b0", Math.toDegrees(Math.atan2(v[1], v[0])))});
    if (step >= 1) {
      double distance = Math.hypot(v[0] - q[0], v[1] - q[1]);
      double cosine = (v[0] * q[0] + v[1] * q[1]) / (magnitude * Math.hypot(q[0], q[1]));
      rows.add(new String[]{"distance to q", String.format("%.4f", distance)});
      rows.add(new String[]{"cosine to q", String.format("%.4f", cosine)});
      // Lucene's scores for these similarity functions
      double score = euclidean ? 1 / (1 + distance * distance) : (1 + cosine) / 2;
      rows.add(new String[]{"Lucene score", String.format("%.4f  %s", score, euclidean ? "1/(1+d\u00b2)" : "(1+cos)/2")});
    }
    if (step >= 2) {
      int rank = cached_hits.indexOf(i);
      rows.add(new String[]{"KNN rank", rank >= 0 ? "#" + (rank + 1) + " of k = " + k : "not in the top " + k});
    }
    return rows;
  }

  private void drawDetailsBox(ProcessCene p, String heading, String subheading, List<String[]> rows) {
    float pad = 16, row_h = 26, label_w = 160;
    p.push();
    p.theme.monoFont(p, 16);
    float value_w = 0;
    for (String[] r : rows) value_w = Math.max(value_w, p.textWidth(r[1]));
    p.theme.monoFont(p, 26);
    float w = Math.max(Math.max(label_w + value_w, p.textWidth(heading)) + 2 * pad, 260);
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
      p.fill(p.theme.foreground);
      p.text(r[1], bx + pad + label_w, y);
      y += row_h;
    }
    p.pop();
  }

  private float map(float value) {
    return -MAX_PIXELS + ((MAX_PIXELS - -MAX_PIXELS) * (value - -1.0f)) / (1.0f - -1.0f);
  }

  @Override
  public int getNumberOfVariations() {
    return 2;
  }

  @Override
  public int getNumberOfSteps() {
    return final_only ? 0 : LAST_STEP;
  }

  private PVector vector_for(float x, float y) {
    // we invert the y coordinate, until we figure out how to do 8th grade math coordinate system
    return new PVector(map(x), -map(y));
  }
}
