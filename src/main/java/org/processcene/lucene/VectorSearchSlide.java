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
  private final PImage[] doc_images = new PImage[10];  // icons for numbers 0 - 9
  private final PImage[] doc_images_inverted = new PImage[10];  // icons for numbers 0 - 9
  private PImage search_icon;
  private PImage lucene_logo;

  public VectorSearchSlide(String title, List<float[]> vectors) {
    super(title);

    sample_vectors = vectors;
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
    if (p.theme.brand_layout) {
      drawBranded(p, step);
      super.draw(p, step);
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
        float[] v = new float[]{0.25f, 0.15f};
        PVector query_vector = vector_for(v[0], v[1]);
        p.stroke(p.theme.color_by_name("spring_green"));
        p.line(0, 0, query_vector.x, query_vector.y);
        p.circle(query_vector.x, query_vector.y, 2);
        p.image(search_icon, query_vector.x, query_vector.y - p.textAscent() - p.textDescent());

        if (step > 1) {
          TopDocs nearest_docs = searcher.search(new KnnFloatVectorQuery("vector", v, 2), 10);
          for (ScoreDoc scoreDoc : nearest_docs.scoreDocs) {
            int sample_index = lucene_docid_to_sample_index[scoreDoc.doc];
            v = sample_vectors.get(sample_index);
            PVector result_vector = vector_for(v[0], v[1]);
            p.image(doc_images_inverted[sample_index + 1], result_vector.x, result_vector.y - p.textAscent() - p.textDescent());

            if (step > 2) {
              p.stroke(p.theme.color_by_name("spring_green"));
              if (getCurrentVariation() == 1) {
                // Euclidean
                p.line(result_vector.x, result_vector.y, query_vector.x, query_vector.y);
              } else {
                p.noFill();
                float h1 = query_vector.heading();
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

    super.draw(p, step);
  }

  // ---------- branded layout ----------

  private static final float[] QUERY = new float[]{0.25f, 0.15f};
  private static final int K = 2;
  private static final String[] STEP_TEXT = {
      "Each document is embedded as a vector.",
      "The query is embedded the same way.",
      "KNN returns the k = " + K + " nearest documents.",
      null // depends on the similarity function, see similarity_text()
  };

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
      TopDocs top = searcher.search(new KnnFloatVectorQuery("vector", QUERY, K), K);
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
    for (int i = 0; i <= step && i < STEP_TEXT.length; i++) {
      String line = (STEP_TEXT[i] != null) ? STEP_TEXT[i] : similarity_text();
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

    // documents
    for (int i = 0; i < sample_vectors.size(); i++) {
      float[] v = sample_vectors.get(i);
      float px = v[0] * scale, py = -v[1] * scale;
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
      float qx = QUERY[0] * scale, qy = -QUERY[1] * scale;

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
    return 3;
  }

  private PVector vector_for(float x, float y) {
    // we invert the y coordinate, until we figure out how to do 8th grade math coordinate system
    return new PVector(map(x), -map(y));
  }
}
