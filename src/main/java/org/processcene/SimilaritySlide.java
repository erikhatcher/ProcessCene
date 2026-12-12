package org.processcene;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.awt.*;
import java.util.List;
import java.util.function.Function;

public class SimilaritySlide extends BaseSlide {
  private static final float MIN_X = -1.0f; // (float) (-1.0f * Math.PI);
  private static final float MAX_X = 10.0f; // (float) Math.PI;
  private static final float MIN_Y = -1.0f;
  private static final float MAX_Y = 3.0f;
  private static final float START_X = 1.0f;
  private static final float interval = 0.1f;

  private final Point center = new Point(0, 0);
  private final Point left_middle = new Point(MIN_X, 0);
  private final Point right_middle = new Point(MAX_X, 0);
  private final Point bottom_middle = new Point(0, MIN_Y);
  private final Point top_middle = new Point(0, MAX_Y);
  private final Point bottom_left = new Point(MIN_X, MIN_Y);
  private final Point top_left = new Point(MIN_X, MAX_Y);
  private final Point bottom_right = new Point(MAX_X, MIN_Y);
  private final Point top_right = new Point(MAX_X, MAX_Y);
  private List<Function<Float, Float>> functions;
  private List<String> function_labels;  // one per function, drawn at the right end of its curve

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    System.out.println("Screen size: " + p.width + "x" + p.height);

    center.print(p, "Center");
    bottom_middle.print(p, "bm");
    top_middle.print(p, "tm");

  }

  public SimilaritySlide(String title) {
    super(title);

//    Function<Float, Float> line_sloped = v -> Line.factory(0.2f,0.0f).f(v);
//    Function<Float, Float> line_flat = x -> Line.factory(0.0f,1.2f * 0.75f).f(x);

    Function<Float, Float> classic_tf = tf -> (float) Math.sqrt(tf);
    Function<Float, Float> bm25_tf_default = tf -> BM25.factory(1.2f, 0.75f, 50.0f, 75.0f).f(tf);
    Function<Float, Float> bm25_tf_1 = tf -> BM25.factory(0.0f, 0.75f, 50.0f, 75.0f).f(tf);
    Function<Float, Float> bm25_tf_2 = tf -> BM25.factory(1.2f, 0.0f, 50.0f, 75.0f).f(tf);
    Function<Float, Float> bm25_tf_3 = tf -> BM25.factory(0.0f, 0.0f, 50.0f, 75.0f).f(tf);
    Function<Float, Float> bm25_tf_4 = tf -> BM25.factory(5.0f, 3.0f, 50.0f, 75.0f).f(tf);
    Function<Float, Float> bm25_tf_5 = tf -> BM25.factory(0.1f, 0.2f, 50.0f, 75.0f).f(tf);
    Function<Float, Float> bm25_tf_6 = tf -> BM25.factory(0.00001f, 0.00001f, 50.0f, 75.0f).f(tf);

    functions = List.of(classic_tf, bm25_tf_default, bm25_tf_5);
    function_labels = List.of("classic \u221atf", "BM25 tf  (k1=1.2, b=0.75)", "BM25 tf (k1=0.1, b=0.2)");
  }

  private float function_classic_idf(long doc_freq, long doc_count) {
    return (float) (Math.log((doc_count + 1) / (double) (doc_freq + 1)) + 1.0);
  }

  //  private float function_bm25_idf(long doc_freq, long doc_count) {
//    return (float) Math.log(1 + (doc_count - doc_freq + 0.5D) / (doc_freq + 0.5D));
//  }
//
//  private float function_classic_tf(float tf) {
//    return (float) Math.sqrt(tf);
//  }
//
  private float function_bm25_tf(float tf, float k1, float b, float dl, float avgdl) {
//    float k1 = 1.2f;
//    float b = 0.75f;

    return tf / (tf + k1 * (1 - b + b * dl / avgdl));
  }

  private float sin(float x) {
    return (float) Math.sin(x);
  }


  private float function_line(float x, float m, float b) {
    return m * x + b;
  }

//  private float function_1(float x) {
//    //return (float) Math.sin(x);
//
////    float m = 1.0f;
////    float b = 0;
////    return m*x+b;
//
//  //    return (float) Math.sqrt(x);
//
//
//    float k1 = 1.2f;
//    float b = 0.75f;
//    float dl = 1.0f;
//    float avgdl = 10.0f;
//
//    return x / (x + k1 * (1 - b + b * dl / avgdl));
//  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.theme.brand_layout) {
      drawBranded(p);
      super.draw(p, step);
      return;
    }
    draw_grid(p);

    for (float x = START_X; x <= MAX_X; x += interval) {
      p.strokeWeight(5);

//      float y = function_classic_idf((long) x, 1000);
//      Point p = new Point(x, y);
//      presentation.stroke(Color.decode("#FF0000").getRGB());
//      p.draw();
//
//      y = function_bm25_idf((long) x, 1000);
//      p = new Point(x, y);
//      presentation.stroke(Color.decode("#00FF00").getRGB());
//      p.draw();
//
//      y = function_line(x, 0.1f, 0);
//      p = new Point(x, y);
//      presentation.stroke(Color.decode("#0000FF").getRGB());
//      p.draw();
      int c1 = Color.getHSBColor(204, 102, 0).getRGB();
      int c2 = Color.getHSBColor(0, 102, 153).getRGB();

      for (int i = 0; i < functions.size(); i++) {
        Function<Float, Float> f = functions.get(i);
        int f_color = p.lerpColor(c1, c2, (float) (i + 1) / (float) functions.size());
        float y = f.apply(x);
        Point pt = new Point(x, y);
        p.stroke(f_color);
        pt.draw(p);

        if (x + interval > MAX_X) {  // last point: label the curve
          p.noStroke();
          p.fill(f_color);
          p.textSize(20);
          p.textAlign(PApplet.RIGHT, PApplet.BOTTOM);
          p.text(function_labels.get(i), pt.map_x(p) - 10, pt.map_y(p) - 8);
          p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        }
      }


//      y = sin(x);
//      p = new Point(x, y);
//      presentation.stroke(Color.decode("#AA00FF").getRGB());
//      p.draw();


//      y = function_classic_tf(x);
//      p = new Point(x,y);
//      presentation.stroke(Color.decode("#FF0000").getRGB());
//      p.draw();
//
//      y = function_bm25_tf(x, 1.2f, 0.75f, 50.0f, 75.0f);;
//      p = new Point(x,y);
//      presentation.stroke(Color.decode("#0000FF").getRGB());
//      p.draw();
    }

    super.draw(p, step);
  }

  // ---------- branded layout ----------

  private static final String[] LEGEND = {
      "classic TF:  \u221a tf",
      "BM25 TF:  tf / (tf + k1\u00b7(1 \u2212 b + b\u00b7dl/avgdl))   k1=1.2  b=0.75  dl=50  avgdl=75",
  };

  /**
   * Branded: the same functions as the classic view (classic sqrt TF vs BM25 TF), drawn as curves in a framed
   * plot with labeled axes and a legend, so the saturation of BM25 is easy to read.
   */
  private void drawBranded(ProcessCene p) {
    float left = p.theme.margin;
    float top = p.theme.header(p, "Relevance  \u00b7  how scores grow with term frequency", title);

    int muted = p.theme.color_by_name("muted");
    int axis = p.theme.color_by_name("axis");
    int[] colors = {p.theme.color_by_name("accent"), p.theme.color_by_name("lime")};

    // legend
    for (int i = 0; i < functions.size() && i < LEGEND.length; i++) {
      float ly = top + i * 30;
      p.noStroke();
      p.fill(colors[i % colors.length]);
      p.rect(left, ly - 12, 28, 5, 2);
      p.theme.monoFont(p, 17);
      p.fill(p.theme.foreground);
      p.text(LEGEND[i], left + 42, ly - 4);
    }

    // plot frame: x = term frequency 0..MAX_X, y = score contribution 0..Y_MAX
    final float y_max = 3.5f;
    float px0 = left + 50, px1 = p.width - left;
    float py0 = p.height - 110, py1 = top + 70;

    p.theme.monoFont(p, 13);
    for (int t = 0; t <= (int) MAX_X; t++) {
      float gx = PApplet.map(t, 0, MAX_X, px0, px1);
      p.stroke(axis, t == 0 ? 255 : 90);
      p.strokeWeight(1);
      p.line(gx, py1, gx, py0);
      p.noStroke();
      p.fill(muted);
      p.textAlign(PApplet.CENTER, PApplet.TOP);
      p.text("" + t, gx, py0 + 8);
    }
    for (float v = 0; v <= y_max + 0.001f; v += 0.5f) {
      float gy = PApplet.map(v, 0, y_max, py0, py1);
      p.stroke(axis, v == 0 ? 255 : 90);
      p.line(px0, gy, px1, gy);
      p.noStroke();
      p.fill(muted);
      p.textAlign(PApplet.RIGHT, PApplet.CENTER);
      p.text(String.format("%.1f", v), px0 - 10, gy);
    }
    p.textAlign(PApplet.RIGHT, PApplet.TOP);
    p.text("term frequency (tf)", px1, py0 + 30);

    // y-axis label, rotated to read bottom-to-top, left of the tick labels
    p.push();
    p.translate(left + 6, (py0 + py1) / 2);
    p.rotate(-PApplet.HALF_PI);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("score contribution", 0, 0);
    p.pop();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    // curves
    p.noFill();
    p.strokeWeight(3);
    for (int i = 0; i < functions.size(); i++) {
      Function<Float, Float> f = functions.get(i);
      p.stroke(colors[i % colors.length]);
      p.beginShape();
      for (float x = 0; x <= MAX_X + 0.001f; x += 0.05f) {
        float y = Math.min(f.apply(x), y_max);
        p.vertex(PApplet.map(x, 0, MAX_X, px0, px1), PApplet.map(y, 0, y_max, py0, py1));
      }
      p.endShape();
    }
    p.noStroke();

    // label each curve at its right end, just above it
    p.theme.monoFont(p, 17);
    p.textAlign(PApplet.RIGHT, PApplet.BOTTOM);
    for (int i = 0; i < functions.size() && i < function_labels.size(); i++) {
      float y = Math.min(functions.get(i).apply(MAX_X), y_max);
      p.fill(colors[i % colors.length]);
      p.text(function_labels.get(i), px1 - 6, PApplet.map(y, 0, y_max, py0, py1) - 10);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  private void draw_grid(ProcessCene p) {
    p.push();

    // Draw axis/grid
    p.strokeWeight(1);
    p.stroke(p.theme.foreground);
    p.fill(p.theme.background);
    line(p, left_middle, right_middle);  // x-axis
    line(p, bottom_middle, top_middle);  // y-axis

    p.fill(p.theme.foreground);
    p.textSize(18);
    p.textAlign(PApplet.RIGHT, PApplet.TOP);
    p.text("term frequency (tf)", right_middle.map_x(p) - 10, right_middle.map_y(p) + 12);
    p.textAlign(PApplet.LEFT, PApplet.TOP);
    p.text("score contribution", top_middle.map_x(p) + 12, top_middle.map_y(p) + 10);

    // hash marks
    int num_ticks = 10;
    float x_interval = (MAX_X - MIN_X) / num_ticks;
    float y_interval = (MAX_Y - MIN_Y) / num_ticks;
    float x_tick_size = 0.1f;
    float y_tick_size = 0.1f;
    for (int i = 1; i <= num_ticks; i++) {
      float x = i * x_interval;
      line(p, new Point(x, -(x_tick_size / 2)), new Point(x, x_tick_size / 2));
      line(p, new Point(-x, -(x_tick_size / 2)), new Point(-x, x_tick_size / 2));
    }
    for (int i = 1; i <= num_ticks; i++) {
      float y = i * y_interval;
      line(p, new Point(-(y_tick_size / 2), y), new Point(y_tick_size / 2, y));
      line(p, new Point(-(y_tick_size / 2), -y), new Point(y_tick_size / 2, -y));
    }

    p.pop();
  }

  private void line(ProcessCene p, Point p1, Point p2) {
    p.line(p1.map_x(p), p1.map_y(p), p2.map_x(p), p2.map_y(p));
  }

  private class Point {
    private final float x;
    private final float y;

    public Point(float x, float y) {
      this.x = x;
      this.y = y;
    }

    public void draw(ProcessCene p) {
      p.point(map_x(p), map_y(p));
    }

    private float map_y(ProcessCene p) {
      return PApplet.map(y, MIN_Y, MAX_Y, p.height, 0);
    }

    private float map_x(ProcessCene p) {
      return PApplet.map(x, MIN_X, MAX_X, 0, p.width);
    }

    public void print(ProcessCene p) {
      print(p, "");
    }

    private void print(ProcessCene p, String prefix) {
      System.out.println(("".equals(prefix) ? "" : (prefix + ": ")) + x + "," + y +  " => " + map_x(p) +"," + map_y(p));
    }
  }

  private static class Line {
    private final float m;
    private final float b;

    public Line(float m, float b) {
      this.m = m;
      this.b = b;
    }

    public float f(float x) {
      return m * x + b;
    }

    public static Line factory(float m, float b) {
      return new Line(m, b);
    }
  }

  private static class BM25 {

    private final float k1;
    private final float b;
    private final float dl;
    private final float avgdl;

    public BM25(float k1, float b, float dl, float avgdl) {
      this.k1 = k1;
      this.b = b;
      this.dl = dl;
      this.avgdl = avgdl;
    }

    public float f(float tf) {
      return tf / (tf + k1 * (1 - b + b * dl / avgdl));
    }

    public static BM25 factory(float k1, float b, float dl, float avgdl) {
      return new BM25(k1, b, dl, avgdl);
    }
  }
}
