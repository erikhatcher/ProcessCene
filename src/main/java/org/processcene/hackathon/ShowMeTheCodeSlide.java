package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A whole ProcessCene deck in two files, side by side: the presentation (a ProcessCene subclass whose constructor
 * adds slides) and a slide (a BaseSlide with init and draw). The code is the real source of
 * org.processcene.example.HelloPresentation and MySlide, copied into the jar by the build (see processResources
 * in build.gradle), minus package and import lines and any lines the source marks as details to hide, so what's
 * shown is what runs. Step 0 types in the deck,
 * step 1 the slide, with an arrow from add(new MySlide(s)) to the class it creates.
 */
public class ShowMeTheCodeSlide extends BaseSlide {
  private static final String[][] FILES = {
      {"/example/HelloPresentation.java", "HelloPresentation.java", "the deck"},
      {"/example/MySlide.java", "MySlide.java", "a slide"}};
  private static final String COMMAND = "bin/processcene org.processcene.example.HelloPresentation \"purple rain\"";
  private static final Set<String> KEYWORDS = Set.of("public", "private", "protected", "class", "extends", "new",
      "for", "void", "final", "static", "return", "super", "this", "int", "float", "boolean", "if", "else");

  private final List<List<String>> sources = new ArrayList<>();
  private final int[] step_ms = new int[2];
  private int last_step = -1, last_frame = -10;

  public ShowMeTheCodeSlide(String title) {
    super(title);
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    for (String[] f : FILES) sources.add(read(f[0]));
  }

  /** The source, without its package and import lines or the blank lines before the class. */
  private static List<String> read(String resource) {
    List<String> lines = new ArrayList<>();
    try (InputStream in = ShowMeTheCodeSlide.class.getResourceAsStream(resource)) {
      if (in == null) return List.of("// " + resource + " isn't in the build");
      BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
      boolean hiding = false;
      for (String line; (line = r.readLine()) != null; ) {
        if (line.startsWith("package ") || line.startsWith("import ")) continue;
        // a source can hide its gory details: from a comment naming this slide to "// end of details"
        if (line.contains("ShowMeTheCodeSlide hides")) hiding = true;
        if (hiding) {
          hiding = !line.contains("// end of details");
          continue;
        }
        if (lines.isEmpty() && line.isBlank()) continue;
        lines.add(line);
      }
    } catch (Exception e) {
      return List.of("// " + resource + ": " + e.getMessage());
    }
    return lines;
  }

  @Override
  public int getNumberOfSteps() {
    return 1;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    int now = p.millis();
    if (p.frameCount - last_frame > 2) last_step = -1;   // (re)entered: replay
    last_frame = p.frameCount;
    if (step != last_step) {
      if (step == 0 || last_step == -1) step_ms[0] = now;
      step_ms[1] = step >= 1 ? now : -1;
      if (step >= 1 && last_step == -1) step_ms[0] = now - 5000;   // arrived on step 1: the deck is already typed
      last_step = step;
    }

    float top = p.theme.header(p, "the whole framework, essentials only", getTitle());
    int accent = p.theme.color_by_name("accent"), muted = p.theme.color_by_name("muted");

    // How you'd run it, on the title's line
    p.theme.monoFont(p, 18);
    p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
    float cw = p.textWidth(COMMAND);
    p.fill(p.theme.foreground);
    p.text(COMMAND, p.width - p.theme.margin, 150);
    p.fill(accent);
    p.text("$ ", p.width - p.theme.margin - cw, 150);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    float gap = 34, pw = (p.width - 2 * p.theme.margin - gap) / 2, py = top + 20, ph = p.height - py - 70;
    float[] line_end_x = new float[1], line_y = new float[1];
    float[] class_x = new float[1], class_y = new float[1];
    for (int f = 0; f < 2; f++) {
      if (f == 1 && step < 1) break;
      float px = p.theme.margin + f * (pw + gap);
      float t = (now - step_ms[f]) / 1000f;
      float in = ease(clamp(t / 0.5f));
      panel(p, f, px, py + (1 - in) * 24, pw, ph, in, t, accent, muted,
          f == 0 ? line_end_x : class_x, f == 0 ? line_y : class_y);
    }

    // add(new MySlide(s)) -> class MySlide: a wire that draws itself, right, up the gap between the panels, right
    if (step >= 1 && line_y[0] > 0 && class_y[0] > 0) {
      float t = ease(clamp(((now - step_ms[1]) / 1000f - 0.7f) / 0.8f));
      float x0 = line_end_x[0] + 14, y0 = line_y[0], x1 = class_x[0] + 4, y1 = class_y[0];
      float gx = class_x[0] - gap / 2, r = 12;
      List<float[]> path = new ArrayList<>();
      path.add(new float[]{x0, y0});
      corner(p, path, gx - r, y0, gx, y0, gx, y0 - r);   // right, then turn up
      corner(p, path, gx, y1 + r, gx, y1, gx + r, y1);   // up, then turn right
      path.add(new float[]{x1, y1});
      float total = 0;
      for (int i = 1; i < path.size(); i++) total += PApplet.dist(path.get(i - 1)[0], path.get(i - 1)[1], path.get(i)[0], path.get(i)[1]);
      int amber = p.theme.color_by_name("amber");
      p.noFill();
      p.stroke(amber);
      p.strokeWeight(2.5f);
      p.beginShape();
      float left = total * t;
      p.vertex(path.get(0)[0], path.get(0)[1]);
      for (int i = 1; i < path.size() && left > 0; i++) {
        float[] a = path.get(i - 1), b = path.get(i);
        float d = PApplet.dist(a[0], a[1], b[0], b[1]);
        float u = Math.min(1, left / Math.max(0.001f, d));
        p.vertex(PApplet.lerp(a[0], b[0], u), PApplet.lerp(a[1], b[1], u));
        left -= d;
      }
      p.endShape();
      p.noStroke();
      p.fill(amber);
      p.circle(x0, y0, 7);
      if (t >= 0.999f) p.triangle(x1 + 2, y1, x1 - 11, y1 - 7, x1 - 11, y1 + 7);   // the head
    }
  }

  /** A rounded corner from (ax, ay) to (bx, by) around (cx, cy), as points along a curve. */
  private static void corner(PApplet p, List<float[]> path, float ax, float ay, float cx, float cy, float bx, float by) {
    for (int i = 0; i <= 8; i++) {
      float u = i / 8f;
      path.add(new float[]{p.bezierPoint(ax, cx, cx, bx, u), p.bezierPoint(ay, cy, cy, by, u)});
    }
  }

  /** One file: a tab with its name and role, then the code, typed in line by line. */
  private void panel(ProcessCene p, int f, float x, float y, float w, float h, float in, float t, int accent,
                     int muted, float[] mark_x, float[] mark_y) {
    p.noStroke();
    p.fill(p.theme.color_by_name("panel"), 240 * in);
    p.rect(x, y, w, h, 12);
    p.stroke(f == 0 ? accent : p.theme.color_by_name("blue"), 200 * in);
    p.strokeWeight(1.5f);
    p.noFill();
    p.rect(x, y, w, h, 12);
    p.noStroke();
    // the tab
    p.theme.monoFont(p, 16);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.fill(f == 0 ? accent : p.theme.color_by_name("blue"), 255 * in);
    p.text(FILES[f][1], x + 20, y + 30);
    float nw = p.textWidth(FILES[f][1]);
    p.fill(muted, 255 * in);
    p.text("  ·  " + FILES[f][2], x + 20 + nw, y + 30);
    p.stroke(p.theme.color_by_name("line"), 255 * in);
    p.line(x, y + 44, x + w, y + 44);
    p.noStroke();

    List<String> lines = sources.get(f);
    float lh = Math.min(21, (h - 64) / Math.max(1, lines.size())), size = Math.min(16, lh * 0.85f);
    p.theme.monoFont(p, size);
    float cw = p.textWidth("M"), lx = x + 20, cx = x + 58, ly = y + 70;
    for (int i = 0; i < lines.size(); i++) {
      float a = clamp((t - 0.25f - i * 0.03f) / 0.25f) * in;
      if (a <= 0) continue;
      float yy = ly + i * lh;
      p.fill(p.theme.color_by_name("axis"), 255 * a);
      p.textAlign(PApplet.RIGHT, PApplet.BASELINE);
      p.text(String.valueOf(i + 1), cx - 14, yy);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      String line = lines.get(i);
      highlight(p, line, cx, yy, cw, a);
      if (f == 0 && line.contains("new MySlide")) { mark_x[0] = cx + line.stripTrailing().length() * cw; mark_y[0] = yy - size / 3; }
      if (f == 1 && line.contains("class MySlide")) { mark_x[0] = x; mark_y[0] = yy - size / 3; }
    }
  }

  /** Draws one line of Java with simple colors: keywords, types, strings, numbers, annotations, comments. */
  private void highlight(ProcessCene p, String line, float x, float y, float cw, float a) {
    int kw = p.theme.color_by_name("purple"), type = p.theme.color_by_name("blue"),
        str = p.theme.color_by_name("lime"), num = p.theme.color_by_name("amber"),
        comment = p.theme.color_by_name("axis"), plain = p.theme.foreground;
    int i = 0, n = line.length();
    while (i < n) {
      char c = line.charAt(i);
      int j = i + 1, color = plain;
      if (c == '/' && i + 1 < n && line.charAt(i + 1) == '/') {
        j = n; color = comment;
      } else if (c == '"') {
        while (j < n && line.charAt(j) != '"') j += line.charAt(j) == '\\' ? 2 : 1;
        j = Math.min(n, j + 1); color = str;
      } else if (c == '@' || Character.isJavaIdentifierStart(c)) {
        while (j < n && Character.isJavaIdentifierPart(line.charAt(j))) j++;
        String word = line.substring(i, j);
        if (c == '@') color = num;
        else if (KEYWORDS.contains(word)) color = kw;
        else if (Character.isUpperCase(c)) color = type;
      } else if (Character.isDigit(c)) {
        while (j < n && (Character.isLetterOrDigit(line.charAt(j)) || line.charAt(j) == '.')) j++;
        color = num;
      }
      p.fill(color, 255 * a);
      p.text(line.substring(i, j), x + i * cw, y);
      i = j;
    }
  }

  private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
  private static float ease(float v) { return 1 - (1 - v) * (1 - v) * (1 - v); }
}
