package org.processcene.mongodb.search;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.mongodb.search.IndexOptions.Capability;
import org.processcene.mongodb.search.IndexOptions.Config;
import org.processcene.mongodb.search.IndexOptions.FieldMapping;
import org.processcene.mongodb.search.IndexOptions.Section;
import processing.core.PApplet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Index mappings, document-centric: for each of the typeSet playgrounds at mdb.link/typeset, every field of the
 * sample document beside the index definition, with how it's indexed (route, types, what it can do) and what it
 * costs, indexed and stored; then a summary with a row per playground.
 * <p>
 * Static: the definitions, notes, queries and the Wireless Widget document come from
 * {@code typeset_playgrounds.json} (see {@link IndexOptions}), no server needed. Hover a field for its route and
 * costs (and the definition lines that map it), a capability letter or a bar slice for what it means, and
 * "playground notes" for the playground's own commentary and query.
 * <p>
 * The mdb overview (OverviewPresentation) adds these slides. On their own:
 * <pre>
 * bin/processcene org.processcene.mongodb.search.IndexOptionsPresentation
 * bin/processcene org.processcene.mongodb.search.IndexOptionsPresentation 'typeSet: lean strings' 'typeSet: leaner strings'
 * </pre>
 */
public class IndexOptionsPresentation extends ProcessCene {
  static final String RESOURCE = "typeset_playgrounds.json";

  public IndexOptionsPresentation(List<String> names) {
    super();
    addSlides(this, new IndexOptions(RESOURCE, names));
  }

  /**
   * For other decks: a slide per named playground (by its "name" in typeset_playgrounds.json, in this order;
   * none for all of them), then the summary of just those. Each call gets its own model.
   */
  public static void addSlides(ProcessCene deck, String... names) {
    addSlides(deck, new IndexOptions(RESOURCE, List.of(names)));
  }

  /** A slide per playground, then the summary. */
  static void addSlides(ProcessCene deck, IndexOptions model) {
    for (Config c : model.configs) deck.add(new MappingSlide(model, c));
    deck.add(new SummarySlide(model));
  }

  // ---------- shared drawing ----------

  static int color(ProcessCene p, Section s) {
    int green = p.theme.color_by_name("green"), blue = p.theme.color_by_name("blue");
    return switch (s) {
      case TERMS -> p.theme.color_by_name("green_d");
      case DOCS -> green;
      case FREQS -> p.theme.color_by_name("lime");
      case POSITIONS -> p.theme.color_by_name("amber");
      case OFFSETS -> p.lerpColor(p.theme.color_by_name("amber"), p.theme.color_by_name("red"), 0.5f);
      case NORMS -> p.theme.color_by_name("purple");
      case POINTS -> p.lerpColor(green, blue, 0.5f);
      case VALUES -> p.lerpColor(p.theme.color_by_name("purple"), blue, 0.5f);
      case STORE -> blue;
      case STORED_SOURCE -> p.lerpColor(blue, p.theme.background, 0.45f);
    };
  }

  static int color(ProcessCene p, Capability c) {
    if (c == Capability.STORED) return p.theme.color_by_name("blue");
    if (c.exact()) return p.lerpColor(p.theme.color_by_name("green"), p.theme.color_by_name("blue"), 0.5f);
    return p.theme.color_by_name("green");
  }

  static boolean over(ProcessCene p, float x, float y, float w, float h) {
    return p.mouseX >= x && p.mouseX < x + w && p.mouseY >= y && p.mouseY < y + h;
  }

  /** A horizontal bar of sections (indexed or stored), scaled so max fills w; returns the hovered section. */
  static Section bar(ProcessCene p, FieldMapping m, boolean indexed, float x, float y, float w, float h, long max) {
    Section hovered = null;
    float sx = x;
    for (Section s : Section.values()) {
      if (s.indexed != indexed) continue;
      long b = m.bytes.getOrDefault(s, 0L);
      if (b == 0) continue;
      float sw = Math.max(2, w * b / (float) max);
      if (over(p, sx, y, sw, h)) hovered = s;
      p.noStroke();
      p.fill(color(p, s));
      p.rect(sx, y, sw - 1, h, 2);
      sx += sw;
    }
    return hovered;
  }

  /** Capability letters as small chips; returns the hovered one. */
  static Capability chips(ProcessCene p, FieldMapping m, float x, float y, float size) {
    Capability hovered = null;
    p.theme.monoFont(p, size * 0.62f);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    for (Capability c : Capability.values()) {
      boolean on = m.capabilities.contains(c);
      if (on) {
        if (over(p, x, y, size, size)) hovered = c;
        p.noStroke();
        p.fill(color(p, c));
        p.rect(x, y, size, size, 3);
        p.fill(p.theme.background);
        p.text(c.letter, x + size / 2, y + size / 2 - 1);
      } else {
        p.noFill();
        p.stroke(p.theme.color_by_name("line"));
        p.strokeWeight(1);
        p.rect(x + 0.5f, y + 0.5f, size - 1, size - 1, 3);
        p.noStroke();
      }
      x += size + 3;
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    return hovered;
  }

  static String fieldTip(FieldMapping m) {
    StringBuilder sb = new StringBuilder(m.field.path() + "  (" + m.field.bson_type() + ")\n");
    sb.append("route: ").append(m.route).append('\n');
    if (m.indexed()) {
      sb.append("indexed as: ").append(m.typeNames()).append('\n');
    } else {
      sb.append(m.not_indexed).append('\n');
    }
    if (!m.capabilities.isEmpty()) {
      List<String> can = new ArrayList<>();
      for (Capability c : m.capabilities) can.add(c.label);
      sb.append("can: ").append(String.join(", ", can)).append('\n');
    }
    if (!m.bytes.isEmpty()) {
      sb.append('\n');
      List<String> parts = new ArrayList<>();
      for (var e : m.bytes.entrySet()) parts.add(e.getKey().label + " " + e.getValue());
      sb.append("≈ ").append(m.indexedBytes()).append(" B indexed, ").append(m.storedBytes()).append(" B stored: ")
          .append(String.join(", ", parts));
    }
    return sb.toString();
  }

  static String notesTip(Config c) {
    return c.name + "\n\n" + String.join("\n", c.notes) + "\n\nQuery:\n" + c.query;
  }

  /** A hover box with wrapped text, beside the mouse and kept on screen; mono for code-ish text. */
  static void tip(ProcessCene p, String text, boolean mono) {
    if (text == null) return;
    float w = mono ? 560 : 430, pad = 14, lh = mono ? 16 : 19;
    if (mono) p.theme.monoFont(p, 12.5f);
    else p.theme.bodyFont(p, 15);
    List<String> lines = new ArrayList<>();
    for (String para : text.split("\n", -1)) {
      if (para.isEmpty()) {
        lines.add("");
        continue;
      }
      String lead = para.replaceAll("^(\\s*).*$", "$1");
      StringBuilder line = new StringBuilder();
      for (String word : para.trim().split(" ")) {
        if (line.length() > 0 && p.textWidth(lead + line + " " + word) > w - 2 * pad) {
          lines.add(lead + line);
          line.setLength(0);
        }
        if (line.length() > 0) line.append(' ');
        line.append(word);
      }
      lines.add(lead + line);
    }
    int max_lines = (int) ((p.height - 40) / lh);
    if (lines.size() > max_lines) lines = new ArrayList<>(lines.subList(0, max_lines));
    float h = lines.size() * lh + 2 * pad - 2;
    float x = p.mouseX + 18, y = p.mouseY + 18;
    if (x + w > p.width - 10) x = Math.max(10, p.mouseX - w - 18);
    if (y + h > p.height - 10) y = Math.max(10, p.height - 10 - h);
    p.fill(p.theme.color_by_name("panel"));
    p.stroke(p.theme.color_by_name("green_d"));
    p.strokeWeight(1.5f);
    p.rect(x, y, w, h, 10);
    p.noStroke();
    p.fill(p.theme.foreground);
    p.textAlign(PApplet.LEFT, PApplet.TOP);
    float ly = y + pad - 2;
    for (String l : lines) {
      p.text(l, x + pad, ly);
      ly += lh;
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  static void columnLabel(ProcessCene p, String s, float x, float y) {
    p.theme.bodyFont(p, 15);
    p.fill(p.theme.color_by_name("muted"));
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(s, x, y);
  }

  /** "playground notes" chip, top right; returns whether it's hovered. */
  static boolean notesChip(ProcessCene p) {
    String label = "playground notes";
    p.theme.monoFont(p, 13);
    float w = p.textWidth(label) + 24, x = p.width - p.theme.margin - w, y = 64;
    boolean hovered = over(p, x, y, w, 26);
    p.noFill();
    p.stroke(p.theme.color_by_name(hovered ? "green" : "green_d"));
    p.strokeWeight(1.5f);
    p.rect(x, y, w, 26, 13);
    p.noStroke();
    p.fill(p.theme.color_by_name(hovered ? "green" : "muted"));
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    p.text(label, x + 12, y + 12);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    return hovered;
  }

  static final String SIZE_CAPTION = "Sizes: a cost model for this one document (the analyzer's real tokens × what each option keeps), not a measurement.";

  static String sectionTip(FieldMapping m, Section s) {
    return s.label + ": " + s.detail + "\n\n" + m.field.path() + ": ≈ " + m.bytes.getOrDefault(s, 0L) + " B";
  }

  // ---------- slides ----------

  /** One playground: the document's fields beside its definition, and what each field becomes. */
  static final class MappingSlide extends BaseSlide {
    private final IndexOptions model;
    private final Config config;

    MappingSlide(IndexOptions model, Config config) {
      super(config.title);
      this.model = model;
      this.config = config;
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = p.theme.margin;
      p.theme.header(p, config.name, config.title);
      int muted = p.theme.color_by_name("muted");
      String tip = null;
      boolean mono_tip = false;

      p.theme.bodyFont(p, 20);
      p.fill(p.theme.foreground);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.text(MongoDarkTheme.fit(p, config.subtitle, p.width - 2 * margin), margin, 188);
      if (notesChip(p)) {
        tip = notesTip(config);
        mono_tip = true;
      }

      float fields_x = margin, fields_w = 220;
      float conf_x = 320, conf_w = 440;
      float ix_x = 785, ix_w = 190;
      float caps_x = 990, chip = 18;
      float st_x = 1155, st_w = 110;
      float size_x = 1330, size_w = 70;
      float head_y = 236, top = 248;
      List<FieldMapping> rows = config.fields;
      float row_h = Math.min(52, (668 - top) / Math.max(1, rows.size()));
      float rows_bottom = top + rows.size() * row_h;

      columnLabel(p, "Document fields", fields_x, head_y);
      columnLabel(p, "Index configuration", conf_x, head_y);
      columnLabel(p, "Indexed", ix_x, head_y);
      columnLabel(p, "Can", caps_x, head_y);
      columnLabel(p, "Stored", st_x, head_y);
      columnLabel(p, "Size", size_x, head_y);

      // Which field is hovered (its whole row, outside the definition panel)
      FieldMapping hovered = null;
      for (int i = 0; i < rows.size(); i++) {
        float y = top + i * row_h;
        boolean in_row = p.mouseY >= y && p.mouseY < y + row_h - 6
            && ((p.mouseX >= fields_x && p.mouseX < conf_x - 10) || (p.mouseX >= ix_x && p.mouseX < st_x + st_w));
        if (in_row) hovered = rows.get(i);
      }

      // The definition, with the lines that map the hovered field lit up
      float conf_h = rows_bottom - top - 6;
      p.noFill();
      p.stroke(p.theme.color_by_name("green_d"));
      p.strokeWeight(1.5f);
      p.rect(conf_x, top, conf_w, conf_h, 10);
      p.noStroke();
      List<String> lines = config.definition_lines;
      float lh = Math.min(19, (conf_h - 24) / Math.max(1, lines.size()));
      p.theme.monoFont(p, Math.min(14, lh * 0.78f));
      float ly = top + 14;
      for (String line : lines) {
        boolean lit = hovered != null && hovered.definition_keys.stream().anyMatch(line::contains);
        if (lit) {
          p.fill(p.theme.color_by_name("line"));
          p.rect(conf_x + 6, ly - 1, conf_w - 12, lh, 3);
        }
        p.fill(lit ? p.theme.color_by_name("green") : p.theme.foreground);
        p.textAlign(PApplet.LEFT, PApplet.TOP);
        p.text(MongoDarkTheme.fit(p, line, conf_w - 30), conf_x + 16, ly);
        ly += lh;
      }
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);

      long max_field = model.maxFieldBytes();
      for (int i = 0; i < rows.size(); i++) {
        FieldMapping m = rows.get(i);
        float y = top + i * row_h;
        float box_h = Math.min(36, row_h - 8);
        boolean is_hovered = m == hovered;

        // The field, outlined if it's indexed
        p.noFill();
        p.stroke(m.indexed() || m.stored_source ? p.theme.color_by_name(is_hovered ? "green" : "green_d")
            : p.theme.color_by_name("line"));
        p.strokeWeight(is_hovered ? 2.5f : 1.5f);
        p.rect(fields_x, y, fields_w, box_h, 6);
        p.noStroke();
        p.theme.monoFont(p, 15);
        p.fill(m.indexed() ? p.theme.foreground : muted);
        p.textAlign(PApplet.LEFT, PApplet.CENTER);
        p.text(MongoDarkTheme.fit(p, m.field.path(), fields_w - 90), fields_x + 12, y + box_h / 2 - 1);
        p.theme.monoFont(p, 11);
        p.fill(muted);
        p.textAlign(PApplet.RIGHT, PApplet.CENTER);
        p.text(m.field.bson_type(), fields_x + fields_w - 10, y + box_h / 2 - 1);
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);

        // Indexed: the bar and what it's indexed as, or why not
        float bar_h = Math.min(16, box_h * 0.45f);
        if (m.indexed()) {
          Section s = bar(p, m, true, ix_x, y + 3, ix_w, bar_h, max_field);
          if (s != null) tip = sectionTip(m, s);
          p.theme.monoFont(p, 11);
          p.fill(muted);
          p.text(MongoDarkTheme.fit(p, m.typeNames(), caps_x - ix_x - 12), ix_x, y + bar_h + 17);
        } else {
          p.theme.bodyFont(p, 14);
          p.fill(muted);
          p.textAlign(PApplet.LEFT, PApplet.CENTER);
          p.text(MongoDarkTheme.fit(p, m.not_indexed, st_x - ix_x - 12), ix_x, y + box_h / 2 - 1);
          p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        }
        if (m.indexed() || m.stored_source) {
          Capability c = chips(p, m, caps_x, y + (box_h - chip) / 2, chip);
          if (c != null) tip = c.label + ": " + c.detail;
        }

        // Stored
        if (m.storedBytes() > 0) {
          Section s = bar(p, m, false, st_x, y + 3, st_w, bar_h, max_field);
          if (s != null) tip = sectionTip(m, s);
          p.theme.monoFont(p, 11);
          p.fill(muted);
          List<String> kinds = new ArrayList<>();
          if (m.bytes.containsKey(Section.STORE)) kinds.add("store");
          if (m.bytes.containsKey(Section.STORED_SOURCE)) kinds.add("storedSource");
          p.text(String.join(" + ", kinds), st_x, y + bar_h + 17);
        }
        if (is_hovered && tip == null) tip = fieldTip(m);
      }

      // The whole document: indexed (bottom) and stored (top), on a scale shared by every playground
      float size_y = top, size_h = rows_bottom - top - 6;
      p.noFill();
      p.stroke(p.theme.color_by_name("line"));
      p.strokeWeight(1.5f);
      p.rect(size_x, size_y, size_w, size_h, 6);
      p.noStroke();
      long max_total = model.maxTotalBytes();
      float ih = size_h * config.indexedBytes() / (float) max_total;
      float sh = size_h * config.storedBytes() / (float) max_total;
      p.fill(p.theme.color_by_name("green_d"));
      p.rect(size_x + 1, size_y + size_h - ih, size_w - 2, ih, 0, 0, 5, 5);
      p.fill(p.theme.color_by_name("blue"));
      p.rect(size_x + 1, size_y + size_h - ih - sh, size_w - 2, sh);
      if (over(p, size_x, size_y, size_w, size_h)) {
        tip = "This document: ≈ " + config.totalBytes() + " B: " + config.indexedBytes() + " B indexed (green), "
            + config.storedBytes() + " B stored (blue).\nThe bar's height is on the same scale on every playground's slide.\n\n" + SIZE_CAPTION;
      }
      p.theme.monoFont(p, 12);
      p.fill(muted);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text("≈ " + config.totalBytes() + " B", size_x + size_w / 2, rows_bottom + 12);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);

      // What a new field would get, from the playground's notes
      String note = config.newFieldNote();
      if (note != null) {
        p.theme.bodyFont(p, 18);
        p.fill(p.theme.foreground);
        p.text(MongoDarkTheme.fit(p, note, p.width - 2 * margin), margin, rows_bottom + 40);
      }
      p.theme.monoFont(p, 11);
      p.fill(p.theme.color_by_name("muted"));
      p.text(MongoDarkTheme.fit(p, "T text  P phrase  H highlight  S sort  E equals/in/range  F facet  R returnStoredSource",
          p.width - 2 * margin), margin, rows_bottom + 62);
      p.text(MongoDarkTheme.fit(p, SIZE_CAPTION, p.width - 2 * margin), margin, rows_bottom + 82);

      tip(p, tip, mono_tip);
      super.draw(p, step);
    }
  }

  /** Every playground as a row, every field as a column: what each field can do, and the document's size. */
  static final class SummarySlide extends BaseSlide {
    // the kicker counts the playgrounds this deck chose
    private static final String[] WAYS = {"no ways", "one way", "two ways", "three ways", "four ways", "five ways",
        "six ways", "seven ways", "eight ways", "nine ways", "many ways"};
    private final IndexOptions model;

    SummarySlide(IndexOptions model) {
      super("Index only what the use case demands");
      this.model = model;
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = p.theme.margin;
      float top = p.theme.header(p, "mdb.link/typeset  ·  the Wireless Widget, " + WAYS[Math.min(model.configs.size(), WAYS.length - 1)], getTitle());
      int muted = p.theme.color_by_name("muted");
      String tip = null;
      boolean mono_tip = false;

      List<IndexOptions.Field> fields = model.fields;
      float name_w = 300, col_w = Math.min(100, 760f / fields.size());
      float cols_x = margin + name_w;
      float bar_x = cols_x + fields.size() * col_w + 16, bar_w = p.width - margin - bar_x - 64;
      float chip = 11;
      float head_h = 40;
      float row_h = Math.min(66, (p.height - 160 - top - head_h) / Math.max(1, model.configs.size()));

      // Field names across the top
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      for (int i = 0; i < fields.size(); i++) {
        IndexOptions.Field f = fields.get(i);
        float size = 13;  // shrink long paths to fit their column before truncating them
        p.theme.monoFont(p, size);
        while (size > 10 && p.textWidth(f.path()) > col_w - 6) p.theme.monoFont(p, size -= 0.5f);
        p.fill(p.theme.foreground);
        p.text(MongoDarkTheme.fit(p, f.path(), col_w - 6), cols_x + i * col_w, top + 8);
        p.theme.monoFont(p, 10);
        p.fill(muted);
        p.text(f.bson_type(), cols_x + i * col_w, top + 24);
      }
      columnLabel(p, "document size", bar_x, top + 8);

      long max_total = model.maxTotalBytes();
      float y = top + head_h;
      for (Config c : model.configs) {
        boolean row_over = over(p, margin - 10, y, p.width - 2 * margin + 20, row_h - 4);
        p.noStroke();
        p.fill(p.theme.color_by_name(row_over ? "line" : "token_fill"));
        p.rect(margin - 10, y + 2, p.width - 2 * margin + 20, row_h - 6, 8);
        float mid = y + row_h / 2;
        p.theme.bodyFont(p, 17);
        p.fill(p.theme.foreground);
        p.text(MongoDarkTheme.fit(p, c.title, name_w - 14), margin, mid - 3);
        p.theme.monoFont(p, 11);
        p.fill(muted);
        p.text(MongoDarkTheme.fit(p, c.name, name_w - 14), margin, mid + 15);
        if (over(p, margin, y, name_w, row_h)) {
          tip = notesTip(c);
          mono_tip = true;
        }
        for (int i = 0; i < c.fields.size(); i++) {
          FieldMapping m = c.fields.get(i);
          float cx = cols_x + i * col_w;
          if (m.capabilities.isEmpty()) {
            p.fill(p.theme.color_by_name("axis"));
            p.theme.monoFont(p, 13);
            p.text("—", cx, mid + 4);
          } else {
            // Text abilities on the first line, exact and stored on the second
            float x1 = cx, x2 = cx, ly1 = mid - chip - 1, ly2 = mid + 2;
            p.theme.monoFont(p, 8.5f);
            p.textAlign(PApplet.CENTER, PApplet.CENTER);
            for (Capability cap : m.capabilities) {
              boolean first = !cap.exact() && cap != Capability.STORED;
              float bx = first ? x1 : x2, by = first ? ly1 : ly2;
              p.noStroke();
              p.fill(color(p, cap));
              p.rect(bx, by, chip, chip, 2);
              p.fill(p.theme.background);
              p.text(cap.letter, bx + chip / 2, by + chip / 2 - 1);
              if (first) x1 += chip + 2;
              else x2 += chip + 2;
            }
            p.textAlign(PApplet.LEFT, PApplet.BASELINE);
          }
          if (over(p, cx, y, col_w, row_h)) tip = fieldTip(m);
        }
        // The document's size: indexed, then stored
        float ih = bar_w * c.indexedBytes() / (float) max_total, sh = bar_w * c.storedBytes() / (float) max_total;
        float bh = 16;
        p.noStroke();
        p.fill(p.theme.color_by_name("green_d"));
        p.rect(bar_x, mid - bh / 2, ih, bh, 3, 0, 0, 3);
        p.fill(p.theme.color_by_name("blue"));
        p.rect(bar_x + ih, mid - bh / 2, sh, bh, 0, 3, 3, 0);
        p.theme.monoFont(p, 12);
        p.fill(muted);
        p.textAlign(PApplet.LEFT, PApplet.CENTER);
        p.text("≈" + c.totalBytes() + " B", bar_x + ih + sh + 8, mid - 1);
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        if (over(p, bar_x, y, bar_w + 60, row_h)) {
          tip = c.title + ": ≈ " + c.totalBytes() + " B for this document, " + c.indexedBytes() + " B indexed (green), "
              + c.storedBytes() + " B stored (blue).\n\n" + SIZE_CAPTION;
        }
        y += row_h;
      }

      p.theme.monoFont(p, 12);
      p.fill(muted);
      p.text("T text  P phrase  H highlight      S sort  E equals/in/range  F facet      R returnStoredSource", margin, y + 26);
      p.theme.monoFont(p, 11);
      p.text("Hover a playground for its notes and query, a cell for the field's route.", margin, y + 48);
      p.text(MongoDarkTheme.fit(p, SIZE_CAPTION, p.width - 2 * margin), margin, y + 68);

      tip(p, tip, mono_tip);
      super.draw(p, step);
    }
  }

  public static void main(String[] args) {
    ProcessCene.run(new IndexOptionsPresentation(Arrays.asList(args)));
  }
}
