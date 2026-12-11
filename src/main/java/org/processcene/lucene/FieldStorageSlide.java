package org.processcene.lucene;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.codecs.CodecUtil;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.FieldType;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexOptions;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.PostingsEnum;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.IOContext;
import org.apache.lucene.store.IndexInput;
import org.apache.lucene.util.BytesRef;
import org.apache.lucene.util.Version;
import org.processcene.TextAnalyzer;
import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * What it costs, byte by byte, to index one string. Pure Lucene: each variation indexes a single
 * document with a single field into its own in-memory directory, using different FieldType
 * settings (indexed docs only, then stored, freqs, positions, offsets, norms, term vectors), and
 * shows:
 * <ul>
 *   <li>the FieldType code, with what changed since the previous variation highlighted,</li>
 *   <li>a grid with one square per byte on disk, colored by what it stores (stored value, term
 *       dictionary, postings, positions, offsets, norms, term vectors, bookkeeping), codec
 *       headers/footers dimmed and actual data bright,</li>
 *   <li>which files grew or appeared since the previous variation.</li>
 * </ul>
 * Compound files are turned off so each Lucene file maps to one kind of storage. Everything shown
 * is measured from the index Lucene actually wrote, not estimated.
 * <p>
 * The field is analyzed with the given Lucene Analyzer; e.g. KeywordAnalyzer indexes the whole
 * string as one term.
 */
public class FieldStorageSlide extends BaseSlide {
  private static final String FIELD = "text";

  /** A kind of storage, the file extensions that hold it, and its color in the grid. */
  private record Component(String name, int color, String... extensions) {
    boolean owns(String extension) {
      return Arrays.asList(extensions).contains(extension);
    }
  }

  // Grid order: the parts a field's options control first, then per-segment bookkeeping
  private static final List<Component> COMPONENTS = List.of(
      new Component("Stored value", rgb("#FFC010"), "fdt", "fdx", "fdm"),
      new Component("Term dictionary", rgb("#00ED64"), "tim", "tip", "tmd"),
      new Component("Postings: doc ids, freqs", rgb("#0498EC"), "doc", "psm"),
      new Component("Positions", rgb("#B45AF2"), "pos"),
      new Component("Payloads & offsets", rgb("#FF6960"), "pay"),
      new Component("Norms", rgb("#2DD4BF"), "nvd", "nvm"),
      new Component("Term vectors", rgb("#F472B6"), "tvd", "tvx", "tvm"),
      new Component("Field infos", rgb("#889397"), "fnm"),
      new Component("Segment info & commit", rgb("#5C6C75"), "si", "segments"),
      new Component("Other", rgb("#C1C7C6"))
  );

  /** A labeled byte range of a file, e.g. a codec header field. */
  private record Region(long start, long end, String label) {}

  /**
   * One Lucene file: its bytes, how much of them is codec header and footer, and the labeled
   * fields of that header and footer (for hover details).
   */
  private record IndexFile(String name, Component component, byte[] bytes, long header, long footer,
                           List<Region> regions) {
    long length() {
      return bytes.length;
    }

    long data() {
      return Math.max(0, length() - header - footer);
    }

    /** What byte b is: a header/footer field's label, or "data". */
    String describe(long b) {
      for (Region r : regions) {
        if (b >= r.start() && b < r.end()) return r.label();
      }
      return "data";
    }
  }

  /**
   * What the index recorded for one term, read back from it: the term's bytes, how many documents
   * contain it, and (when the field type records them) its frequency, positions and offsets.
   * Logical values, before Lucene's encoding and compression.
   */
  private record TermInfo(String term, int bytes, int doc_freq, long freq,
                          List<Integer> positions, List<int[]> offsets) {}

  /** How long the mouse must rest on a byte before its details appear. */
  private static final int HOVER_DELAY_MS = 1500;
  /** Bytes shown either side of the hovered one */
  private static final int HOVER_CONTEXT = 8;

  /** One FieldType setting: what it's called, what it stores, and how it changes the type. */
  private record Variation(String name, String note, Consumer<FieldType> change) {}

  private static final List<Variation> VARIATIONS = List.of(
      new Variation("Indexed: docs only",
          "The inverted index at its leanest: each term and which documents contain it. Enough to match, not to score by term frequency or match phrases.",
          t -> {
            t.setIndexOptions(IndexOptions.DOCS);
            t.setOmitNorms(true);
            t.setStored(false);
          }),
      new Variation("+ stored value",
          "The original string, kept verbatim to return with search results. Stored fields live apart from the inverted index.",
          t -> t.setStored(true)),
      new Variation("+ term frequencies",
          "How many times each term occurs in each document; BM25 scoring uses it.",
          t -> t.setIndexOptions(IndexOptions.DOCS_AND_FREQS)),
      new Variation("+ term positions",
          "Where each occurrence sits in the token stream; phrase and span queries need it.",
          t -> t.setIndexOptions(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS)),
      new Variation("+ term offsets",
          "Start and end character offsets of each occurrence, so highlighters can find terms in the original text.",
          t -> t.setIndexOptions(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS_AND_OFFSETS)),
      new Variation("+ norms",
          "A per-document byte encoding the field's length, so scoring can favor shorter fields. Settings now match TextField with offsets.",
          t -> t.setOmitNorms(false)),
      new Variation("+ term vectors",
          "A small per-document inverted index of just this field: its terms and frequencies, for more-like-this and some highlighters.",
          t -> t.setStoreTermVectors(true)),
      new Variation("+ term vector positions & offsets",
          "Positions and offsets inside the term vectors too.",
          t -> {
            t.setStoreTermVectorPositions(true);
            t.setStoreTermVectorOffsets(true);
          })
  );

  private final String text;
  private final TextAnalyzer text_analyzer;
  /** Which of text_analyzer's analyzers to use; also the slide's headline */
  private final String analyzer_key;
  /** The Lucene analyzer for analyzer_key, resolved in init */
  private Analyzer analyzer;
  /** Terms (tokens) the analyzer emits for text, counted in init; -1 if analysis failed */
  private int term_count = -1;
  /** Distinct terms among those */
  private int unique_term_count = -1;

  // Per variation, filled in init
  private final List<List<IndexFile>> files = new ArrayList<>();
  private final List<List<TermInfo>> terms = new ArrayList<>();
  private final List<IndexOptions> index_options = new ArrayList<>();
  private final List<Map<String, String>> code = new ArrayList<>();
  private String error = null;
  /** Largest index across variations, so the grid's scale stays put and growth is visible */
  private long max_total = 1;

  /**
   * @param text          the string to index
   * @param text_analyzer where the analyzer comes from; must be a LuceneAnalyzer, since this slide
   *                      builds a real Lucene index
   * @param analyzer_key  one of text_analyzer's analyzer names, e.g. "lucene.standard"
   */
  public FieldStorageSlide(String title, String text, TextAnalyzer text_analyzer, String analyzer_key) {
    super(title);
    this.text = text;
    this.text_analyzer = text_analyzer;
    this.analyzer_key = analyzer_key;
  }

  @Override
  public int getNumberOfVariations() {
    return VARIATIONS.size();
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);

    // Indexing needs a real Lucene Analyzer; only a LuceneAnalyzer can hand one over
    if (!(text_analyzer instanceof LuceneAnalyzer lucene_analyzers)) {
      error = "FieldStorageSlide builds a Lucene index, so it needs a LuceneAnalyzer, not a "
          + text_analyzer.getClass().getSimpleName();
      System.err.println("FieldStorageSlide: " + error);
      return;
    }
    // LuceneAnalyzer.getAnalyzer throws IndexOutOfBounds for an unknown key; say what's available
    if (!lucene_analyzers.getAnalyzerNames().contains(analyzer_key)) {
      error = "No analyzer \"" + analyzer_key + "\"; available: " + lucene_analyzers.getAnalyzerNames();
      System.err.println("FieldStorageSlide: " + error);
      return;
    }
    analyzer = lucene_analyzers.getAnalyzer(analyzer_key);

    countTerms();

    FieldType type = new FieldType();
    try {
      for (Variation v : VARIATIONS) {
        v.change().accept(type);
        FieldType frozen = new FieldType(type);
        frozen.freeze();
        List<TermInfo> recorded = new ArrayList<>();
        List<IndexFile> index_files = indexAndMeasure(frozen, recorded);
        files.add(index_files);
        terms.add(recorded);
        index_options.add(frozen.indexOptions());
        code.add(codeFor(frozen));
        max_total = Math.max(max_total, total(index_files));
      }
    } catch (Exception e) {
      error = e.toString();
      System.err.println("FieldStorageSlide: " + error);
    }
  }

  /** Sets term_count (repeats included) and unique_term_count from the analyzer's terms for text. */
  private void countTerms() {
    try (TokenStream tokens = analyzer.tokenStream(FIELD, text)) {
      CharTermAttribute term = tokens.addAttribute(CharTermAttribute.class);
      Set<String> unique = new HashSet<>();
      int count = 0;
      tokens.reset();
      while (tokens.incrementToken()) {
        count++;
        unique.add(term.toString());
      }
      tokens.end();
      term_count = count;
      unique_term_count = unique.size();
    } catch (Exception e) {
      System.err.println("FieldStorageSlide: analysis failed: " + e);
    }
  }

  /** Index one document into a fresh in-memory directory and measure every file Lucene wrote. */
  private List<IndexFile> indexAndMeasure(FieldType type, List<TermInfo> recorded) throws Exception {
    List<IndexFile> result = new ArrayList<>();
    try (Directory dir = new ByteBuffersDirectory()) {
      IndexWriterConfig config = new IndexWriterConfig(analyzer);
      config.setUseCompoundFile(false);  // keep each kind of data in its own files
      try (IndexWriter writer = new IndexWriter(dir, config)) {
        Document doc = new Document();
        doc.add(new Field(FIELD, text, type));
        writer.addDocument(doc);
        writer.commit();
      }
      recorded.addAll(readTerms(dir, type.indexOptions()));

      for (String name : dir.listAll()) {
        if (name.equals("write.lock")) continue;
        String extension = name.startsWith("segments") ? "segments" : name.substring(name.lastIndexOf('.') + 1);
        Component component = COMPONENTS.stream()
            .filter(c -> c.owns(extension))
            .findFirst()
            .orElse(COMPONENTS.get(COMPONENTS.size() - 1));
        byte[] bytes = new byte[(int) dir.fileLength(name)];
        try (IndexInput in = dir.openInput(name, IOContext.READONCE)) {
          in.readBytes(bytes, 0, bytes.length);
        }
        List<Region> regions = headerRegions(dir, name);
        long header = regions.isEmpty() ? 0 : regions.get(regions.size() - 1).end();
        long footer = 0;
        if (header > 0 && bytes.length >= header + CodecUtil.footerLength()) {
          footer = CodecUtil.footerLength();
          long end = bytes.length;
          regions.add(new Region(end - 16, end - 12, "codec footer: footer magic"));
          regions.add(new Region(end - 12, end - 8, "codec footer: checksum algorithm (0 = CRC32)"));
          regions.add(new Region(end - 8, end, "codec footer: CRC32 checksum of the file"));
        }
        result.add(new IndexFile(name, component, bytes, header, footer, regions));
      }
    }
    // Grid order: by component, then by file name
    result.sort((a, b) -> {
      int by_component = COMPONENTS.indexOf(a.component()) - COMPONENTS.indexOf(b.component());
      return (by_component != 0) ? by_component : a.name().compareTo(b.name());
    });
    return result;
  }

  /** Every term of the field, in index (byte) order, with what the index recorded for it. */
  private static List<TermInfo> readTerms(Directory dir, IndexOptions options) throws Exception {
    boolean has_freqs = options.compareTo(IndexOptions.DOCS_AND_FREQS) >= 0;
    boolean has_positions = options.compareTo(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS) >= 0;
    boolean has_offsets = options.compareTo(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS_AND_OFFSETS) >= 0;

    List<TermInfo> result = new ArrayList<>();
    try (DirectoryReader reader = DirectoryReader.open(dir)) {
      for (LeafReaderContext leaf : reader.leaves()) {
        Terms field_terms = leaf.reader().terms(FIELD);
        if (field_terms == null) continue;
        TermsEnum terms_enum = field_terms.iterator();
        BytesRef term;
        while ((term = terms_enum.next()) != null) {
          List<Integer> positions = new ArrayList<>();
          List<int[]> offsets = new ArrayList<>();
          long freq = 0;
          PostingsEnum postings = terms_enum.postings(null, PostingsEnum.ALL);
          while (postings.nextDoc() != PostingsEnum.NO_MORE_DOCS) {
            int doc_freq_in_doc = postings.freq();
            freq += doc_freq_in_doc;
            for (int i = 0; has_positions && i < doc_freq_in_doc; i++) {
              positions.add(postings.nextPosition());
              if (has_offsets) offsets.add(new int[]{postings.startOffset(), postings.endOffset()});
            }
          }
          result.add(new TermInfo(term.utf8ToString(), term.length, terms_enum.docFreq(),
              has_freqs ? freq : -1, positions, offsets));
        }
      }
    }
    return result;
  }

  /**
   * The fields of a file's codec header (CodecUtil.writeIndexHeader): magic, codec name, version,
   * 16-byte segment id, then a length-prefixed suffix. Empty if the file doesn't start with one.
   * The magic and version are big-endian, unlike the rest of Lucene 10's (little-endian) files.
   */
  private static List<Region> headerRegions(Directory dir, String name) {
    List<Region> regions = new ArrayList<>();
    try (IndexInput in = dir.openInput(name, IOContext.READONCE)) {
      if (CodecUtil.readBEInt(in) != CodecUtil.CODEC_MAGIC) return regions;
      regions.add(new Region(0, 4, "codec header: magic number"));
      long start = in.getFilePointer();
      String codec = in.readString();
      regions.add(new Region(start, in.getFilePointer(), "codec header: codec name \"" + codec + "\""));
      start = in.getFilePointer();
      int version = CodecUtil.readBEInt(in);
      regions.add(new Region(start, in.getFilePointer(), "codec header: format version " + version));
      start = in.getFilePointer();
      in.seek(start + 16);
      regions.add(new Region(start, start + 16, "codec header: segment id"));
      start = in.getFilePointer();
      int suffix_length = in.readByte() & 0xFF;
      byte[] suffix = new byte[suffix_length];
      in.readBytes(suffix, 0, suffix_length);
      regions.add(new Region(start, in.getFilePointer(), "codec header: segment suffix "
          + (suffix_length == 0 ? "(none)" : "\"" + new String(suffix, java.nio.charset.StandardCharsets.UTF_8) + "\"")));
    } catch (Exception e) {
      regions.clear();
    }
    return regions;
  }

  /** The FieldType code for this variation, keyed by setting so changes can be spotted. */
  private Map<String, String> codeFor(FieldType t) {
    Map<String, String> lines = new LinkedHashMap<>();
    lines.put("new", "FieldType type = new FieldType();");
    lines.put("options", "type.setIndexOptions(IndexOptions." + t.indexOptions() + ");");
    lines.put("norms", "type.setOmitNorms(" + t.omitNorms() + ");");
    lines.put("stored", "type.setStored(" + t.stored() + ");");
    if (t.storeTermVectors()) lines.put("tv", "type.setStoreTermVectors(true);");
    if (t.storeTermVectorPositions()) lines.put("tv_pos", "type.setStoreTermVectorPositions(true);");
    if (t.storeTermVectorOffsets()) lines.put("tv_off", "type.setStoreTermVectorOffsets(true);");
    lines.put("add", "doc.add(new Field(\"" + FIELD + "\", text, type));");
    return lines;
  }

  private static long total(List<IndexFile> index_files) {
    return index_files.stream().mapToLong(IndexFile::length).sum();
  }

  @Override
  public void draw(ProcessCene p, int step) {
    // The headline is the analyzer, since that's what differs between slides of this kind
    String headline = analyzer_key;
    String kicker = "Lucene " + Version.LATEST + "  ·  1 document  ·  \"" + text + "\""
        + (term_count >= 0
            ? "  ·  " + term_count + (term_count == 1 ? " term" : " terms") + " (" + unique_term_count + " unique)"
            : "");
    float top;
    if (p.theme.brand_layout) {
      top = p.theme.header(p, kicker, headline) + 10;
    } else {
      p.fill(p.theme.foreground);
      p.textSize(30);
      p.text(headline, (p.width - p.textWidth(headline)) / 2, 50);
      p.textSize(16);
      p.text(kicker, (p.width - p.textWidth(kicker)) / 2, 80);
      top = 110;
    }

    float margin = Math.max(p.theme.margin, 30);
    float bottom = p.height - 80;  // clear of the footer

    if (error != null || files.isEmpty()) {
      p.fill(p.theme.error_color);
      p.theme.monoFont(p, 18);
      p.text("Indexing failed: " + error, margin, top + 30, p.width - 2 * margin, bottom - top);
      super.draw(p, step);
      return;
    }

    int v = getCurrentVariationIndex();
    List<IndexFile> current = files.get(v);
    List<IndexFile> previous = (v > 0) ? files.get(v - 1) : null;

    float left_w = (p.width - 2 * margin) * 0.40f;
    float right_x = margin + left_w + 40;
    float right_w = p.width - margin - right_x;

    drawSettings(p, v, current, previous, margin, top, left_w, bottom);
    drawBytes(p, current, right_x, top, right_w, bottom);
    drawHover(p, current);

    super.draw(p, step);
  }

  // Grid layout from the last drawBytes, so the mouse position can be mapped to a byte
  private float grid_x, grid_y, grid_pitch;
  private int grid_cols;
  // The byte under the mouse (index into the grid) and since when; -1 when none
  private int hovered = -1;
  private int hovered_since = 0;

  /**
   * After the mouse rests on a byte for HOVER_DELAY_MS, show its file, offset, what it is, and the
   * bytes around it in hex and as text. Off while touring, so screenshots stay clean.
   */
  private void drawHover(ProcessCene p, List<IndexFile> current) {
    if (System.getenv("PROCESSCENE_TOUR") != null || grid_cols == 0) return;

    int col = (int) Math.floor((p.mouseX - grid_x) / grid_pitch);
    int row = (int) Math.floor((p.mouseY - grid_y) / grid_pitch);
    int index = (col >= 0 && col < grid_cols && row >= 0) ? row * grid_cols + col : -1;
    if (index >= total(current)) index = -1;
    if (index != hovered) {
      hovered = index;
      hovered_since = p.millis();
    }
    if (hovered < 0) return;

    // Find the file and offset
    IndexFile file = null;
    long offset = hovered;
    for (IndexFile f : current) {
      if (offset < f.length()) {
        file = f;
        break;
      }
      offset -= f.length();
    }
    if (file == null) return;

    // A thin outline right away, so it's clear which square is being pointed at
    p.noFill();
    p.stroke(p.theme.foreground);
    p.strokeWeight(1);
    p.rect(grid_x + col * grid_pitch - 1, grid_y + row * grid_pitch - 1, grid_pitch, grid_pitch);
    p.noStroke();
    if (p.millis() - hovered_since < HOVER_DELAY_MS) return;

    // Hex and text of the bytes around the hovered one, the hovered one in [brackets]
    byte[] bytes = file.bytes();
    int b = (int) offset;
    List<String> hex = new ArrayList<>();
    StringBuilder chars = new StringBuilder();
    for (int k = Math.max(0, b - HOVER_CONTEXT); k <= Math.min(bytes.length - 1, b + HOVER_CONTEXT); k++) {
      int value = bytes[k] & 0xFF;
      char c = (value >= 32 && value < 127) ? (char) value : '·';
      hex.add(k == b ? String.format("[%02x]", value) : String.format("%02x", value));
      chars.append(k == b ? "[" + c + "]" : String.valueOf(c));
    }
    int value = bytes[b] & 0xFF;
    String[] lines = {
        file.name() + "  ·  " + file.component().name(),
        String.format("byte %,d of %,d  ·  %s", b + 1, bytes.length, file.describe(b)),
        String.format("0x%02x = %d%s", value, value,
            (value >= 32 && value < 127) ? "  '" + (char) value + "'" : ""),
        String.join(" ", hex),
        "text: " + chars
    };

    p.theme.monoFont(p, 13);
    float line_h = 19;
    float w = 0;
    for (String line : lines) w = Math.max(w, p.textWidth(line));
    w += 24;
    float h = lines.length * line_h + 16;
    // Below-right of the pointer, flipped to stay on screen
    float tx = p.mouseX + 16;
    float ty = p.mouseY + 18;
    if (tx + w > p.width - 8) tx = p.mouseX - 16 - w;
    if (ty + h > p.height - 8) ty = p.mouseY - 18 - h;

    p.noStroke();
    p.fill(0, 70);
    p.rect(tx + 3, ty + 4, w, h, 8);
    p.fill(p.theme.background);
    p.stroke(file.component().color());
    p.rect(tx, ty, w, h, 8);
    p.noStroke();
    p.textAlign(PApplet.LEFT, PApplet.TOP);
    for (int k = 0; k < lines.length; k++) {
      p.fill(k == 0 ? file.component().color() : (k == 1 ? p.theme.foreground : p.theme.color_by_name("muted")));
      p.text(lines[k], tx + 12, ty + 8 + k * line_h);
    }
  }

  /** Left column: variation name and note, the FieldType code, and what changed on disk. */
  private void drawSettings(ProcessCene p, int v, List<IndexFile> current, List<IndexFile> previous,
                            float x, float y, float w, float bottom) {
    Variation variation = VARIATIONS.get(v);
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");

    p.textAlign(PApplet.LEFT, PApplet.TOP);
    p.theme.bodyFont(p, 26);
    p.fill(accent);
    p.text(variation.name(), x, y);
    y += 38;

    p.theme.bodyFont(p, 16);
    p.fill(p.theme.foreground);
    p.text(variation.note(), x, y, w, 70);
    y += 78;

    // FieldType code; lines new or different since the previous variation in the accent color
    Map<String, String> lines = code.get(v);
    float code_size = 15;  // shrink until the longest line fits the box
    for (; code_size > 9; code_size -= 0.5f) {
      p.theme.monoFont(p, code_size);
      float widest = 0;
      for (String line : lines.values()) widest = Math.max(widest, p.textWidth("› " + line));
      if (widest <= w - 4) break;
    }
    Map<String, String> previous_lines = (v > 0) ? code.get(v - 1) : Map.of();
    float line_h = code_size * 1.45f;
    p.noStroke();
    p.fill(p.theme.color_by_name("token_fill"));
    p.rect(x - 10, y - 8, w + 10, lines.size() * line_h + 14, 8);
    for (Map.Entry<String, String> line : lines.entrySet()) {
      boolean changed = v > 0 && !line.getValue().equals(previous_lines.get(line.getKey()));
      p.fill(changed ? accent : p.theme.color_by_name("token_text"));
      p.text((changed ? "› " : "  ") + line.getValue(), x, y);
      y += line_h;
    }
    y += 26;

    // What changed on disk
    long now = total(current);
    p.theme.bodyFont(p, 18);
    p.fill(p.theme.foreground);
    if (previous == null) {
      p.text(String.format("%,d files, %,d bytes", current.size(), now), x, y);
      return;
    }
    long delta = now - total(previous);
    p.text(String.format("vs. previous: %+,d bytes", delta), x, y);
    y += 26;

    // One compact line (wrapping if needed) of which files changed; hover the grid for more
    Map<String, Long> before = new LinkedHashMap<>();
    for (IndexFile f : previous) before.put(f.name(), f.length());
    List<String> changes = new ArrayList<>();
    for (IndexFile f : current) {
      Long was = before.get(f.name());
      int dot = f.name().lastIndexOf('.');
      String extension = (dot >= 0) ? f.name().substring(dot) : f.name();  // segments_N has no extension
      if (was == null) {
        changes.add(String.format("%s %+d (new; %d data)", extension, f.length(), f.data()));
      } else if (was != f.length()) {
        changes.add(String.format("%s %+d", extension, f.length() - was));
      }
    }
    p.theme.monoFont(p, 13);
    p.fill(muted);
    p.text(String.join(",  ", changes), x, y, w, 40);
    y += 46;

    drawTerms(p, v, x, y, w, bottom);
  }

  /**
   * What the index recorded for each term, read back from it: a summary line, then a row per
   * term with only the columns this variation's index options record.
   */
  private void drawTerms(ProcessCene p, int v, float x, float y, float w, float bottom) {
    List<TermInfo> recorded = terms.get(v);
    IndexOptions options = index_options.get(v);
    boolean has_freqs = options.compareTo(IndexOptions.DOCS_AND_FREQS) >= 0;
    boolean has_positions = options.compareTo(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS) >= 0;
    boolean has_offsets = options.compareTo(IndexOptions.DOCS_AND_FREQS_AND_POSITIONS_AND_OFFSETS) >= 0;

    int term_bytes = recorded.stream().mapToInt(TermInfo::bytes).sum();
    long occurrences = recorded.stream().mapToLong(TermInfo::freq).sum();
    String summary = String.format("Recorded: %,d %s, %,d term bytes", recorded.size(),
        recorded.size() == 1 ? "term" : "terms", term_bytes);
    if (has_freqs) summary += String.format(", %,d occurrences", occurrences);
    if (has_positions) summary += String.format(", %,d positions", occurrences);
    if (has_offsets) summary += String.format(", %,d offset pairs", occurrences);
    p.theme.bodyFont(p, 16);
    p.fill(p.theme.foreground);
    p.text(summary, x, y, w, 44);
    y += (p.textWidth(summary) > w) ? 44 : 24;

    // Table: header row, then one row per term, cut to the column width
    p.theme.monoFont(p, 12);
    float row_h = 17;
    String header = String.format("%-16s %5s %4s", "term", "bytes", "docs")
        + (has_freqs ? String.format(" %4s", "freq") : "")
        + (has_positions ? "  positions" : "")
        + (has_offsets ? "  offsets" : "");
    p.fill(p.theme.color_by_name("muted"));
    p.text(fit(p, header, w), x, y);
    y += row_h;

    int fit_rows = Math.max(1, (int) ((bottom - y) / row_h));
    p.fill(p.theme.color_by_name("token_text"));
    for (int i = 0; i < recorded.size() && i < fit_rows; i++) {
      if (i == fit_rows - 1 && recorded.size() > fit_rows) {
        int rest = recorded.size() - i;
        int rest_bytes = recorded.subList(i, recorded.size()).stream().mapToInt(TermInfo::bytes).sum();
        p.fill(p.theme.color_by_name("muted"));
        p.text(String.format("... %,d more terms, %,d term bytes", rest, rest_bytes), x, y);
        break;
      }
      TermInfo t = recorded.get(i);
      String term = t.term().length() > 16 ? t.term().substring(0, 15) + "…" : t.term();
      StringBuilder row = new StringBuilder(String.format("%-16s %5d %4d", term, t.bytes(), t.doc_freq()));
      if (has_freqs) row.append(String.format(" %4d", t.freq()));
      if (has_positions) row.append("  ").append(t.positions());
      if (has_offsets) {
        List<String> spans = new ArrayList<>();
        for (int[] o : t.offsets()) spans.add(o[0] + "-" + o[1]);
        row.append("  [").append(String.join(", ", spans)).append("]");
      }
      p.text(fit(p, row.toString(), w), x, y);
      y += row_h;
    }
  }

  /** s, cut with "…" to fit width w in the current font. */
  private static String fit(ProcessCene p, String s, float w) {
    if (p.textWidth(s) <= w) return s;
    while (s.length() > 1 && p.textWidth(s + "…") > w) s = s.substring(0, s.length() - 1);
    return s + "…";
  }

  /** Right column: total, one square per byte colored by component, and the legend. */
  private void drawBytes(ProcessCene p, List<IndexFile> current, float x, float y, float w, float bottom) {
    long total = total(current);
    long data = current.stream().mapToLong(IndexFile::data).sum();

    p.textAlign(PApplet.LEFT, PApplet.TOP);
    p.theme.bodyFont(p, 26);
    p.fill(p.theme.foreground);
    String headline = String.format("%,d bytes on disk", total);
    p.text(headline, x, y);
    float headline_w = p.textWidth(headline);
    p.theme.bodyFont(p, 16);
    p.fill(p.theme.color_by_name("muted"));
    p.text(String.format("   %,d data  ·  %,d codec header/footer (dimmed)", data, total - data),
        x + headline_w, y + 9);
    y += 42;

    // Legend takes one row per component present; the grid gets the rest
    List<Component> present = new ArrayList<>();
    for (Component c : COMPONENTS) {
      if (current.stream().anyMatch(f -> f.component() == c)) present.add(c);
    }
    float legend_row = 22;
    int legend_rows = (present.size() + 1) / 2 + 1;  // + caption row
    float grid_h = bottom - y - legend_rows * legend_row - 20;

    // Square size: the largest that fits the biggest variation, so all variations share a scale
    float pitch = 2;
    for (float candidate = 16; candidate >= 2; candidate -= 0.5f) {
      int cols = (int) (w / candidate);
      if (Math.ceil((double) max_total / cols) * candidate <= grid_h) {
        pitch = candidate;
        break;
      }
    }
    int cols = (int) (w / pitch);
    float cell = Math.max(1, pitch - (pitch >= 6 ? 2 : 1));
    grid_x = x;
    grid_y = y;
    grid_pitch = pitch;
    grid_cols = cols;

    p.noStroke();
    int i = 0;
    for (IndexFile f : current) {
      int color = f.component().color();
      int dim = (color & 0x00FFFFFF) | (70 << 24);
      for (long b = 0; b < f.length(); b++, i++) {
        boolean overhead = b < f.header() || b >= f.length() - f.footer();
        p.fill(overhead ? dim : color);
        p.rect(x + (i % cols) * pitch, y + (i / cols) * pitch, cell, cell);
      }
    }
    float grid_bottom = y + (float) Math.ceil((double) max_total / cols) * pitch;

    // Legend: two columns of swatch, name, data/total bytes and file extensions
    float ly = grid_bottom + 20;
    float col_w = w / 2;
    p.theme.monoFont(p, 12);
    p.fill(p.theme.color_by_name("muted"));
    for (int k = 0; k < Math.min(2, present.size()); k++) {
      String caption = "data / total bytes";
      p.text(caption, x + k * col_w + col_w - 20 - p.textWidth(caption), ly);
    }
    ly += legend_row;
    for (int k = 0; k < present.size(); k++) {
      Component c = present.get(k);
      float lx = x + (k % 2) * col_w;
      float row_y = ly + (k / 2) * legend_row;
      long c_total = current.stream().filter(f -> f.component() == c).mapToLong(IndexFile::length).sum();
      long c_data = current.stream().filter(f -> f.component() == c).mapToLong(IndexFile::data).sum();
      p.noStroke();
      p.fill(c.color());
      p.rect(lx, row_y + 3, 12, 12, 2);
      p.theme.bodyFont(p, 14);
      p.fill(p.theme.foreground);
      p.text(c.name(), lx + 20, row_y);
      p.theme.monoFont(p, 13);
      p.fill(p.theme.color_by_name("muted"));
      String bytes = String.format("%,d / %,d", c_data, c_total);
      p.text(bytes, lx + col_w - 20 - p.textWidth(bytes), row_y + 1);
    }
  }

  private static int rgb(String hex) {
    return Color.decode(hex).getRGB();
  }
}
