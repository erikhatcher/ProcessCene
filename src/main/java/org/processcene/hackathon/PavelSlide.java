package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pavel's section: three animated slides, each with steps 0, 1, 2 that reveal one idea at a time on the
 * right while the picture on the left moves. No MongoDB or Solr needed.
 * <ul>
 *   <li>GALAXY: slide cards turn from the old light look to the dark Atlas Galaxy theme, then flip back
 *       and forth to show the one-flag switch.</li>
 *   <li>QUERY: the mongosh-style, colour-coded <code>$search</code> panel types itself out, gets focus
 *       (bigger, glowing), then is pinned.</li>
 *   <li>EXPORT: a deck is recorded step by step into a self-contained HTML player and a ZIP.</li>
 *   <li>CONTEXT: the team's shared <code>context/</code> folder: what is in it, who edits what, who reads it.</li>
 * </ul>
 */
public class PavelSlide extends BaseSlide {
  public enum Kind { GALAXY, QUERY, EXPORT, CONTEXT }

  private static final String[][] CAPTIONS_GALAXY = {
      {"Every deck, one look", "The dark Atlas Galaxy theme is the default everywhere"},
      {"Slides ask the theme", "Header, fonts, backdrop, footer and colours come from Theme hooks"},
      {"One flag to switch", "PROCESSCENE_THEME=dark, light or deck; no deck file edits"}};
  private static final String[][] CAPTIONS_QUERY = {
      {"Your query, on stage", "Pretty-printed like mongosh, one clause per line"},
      {"Hover to focus", "Operators, options, strings and numbers each get a colour"},
      {"Click or press q to pin", "Clicker friendly: the panel stays up while you talk"}};
  private static final String[][] CAPTIONS_EXPORT = {
      {"Esc, then Export to HTML", "Pick a folder; every slide, variation and step is recorded"},
      {"Animations included", "Each step's motion plus a settled still, live query results too"},
      {"One ZIP, no Java", "An offline player: keys, slide list, full screen, autoplay"}};

  private static final String[][] CAPTIONS_CONTEXT = {
      {"One folder, shared state", "Status, project, decisions, a log per person, longer notes"},
      {"No merge conflicts", "Everyone edits only their own people file; decisions are append-only"},
      {"Humans and agents read it first", "CLAUDE.md sends every Claude session to context/ before it starts work"}};
  /** The context/ tree: indent, name, comment, tag (S shared, P person, N notes), read-first. */
  private static final Object[][] TREE = {
      {0, "context/", "", 'S', false},
      {1, "README.md", "what is here, and the rules", 'S', true},
      {1, "status.md", "what is happening right now", 'S', true},
      {1, "project.md", "goal, scope, how to run", 'S', false},
      {1, "decisions.md", "dated, append-only: what and why", 'S', false},
      {1, "people/", "", 'P', false},
      {2, "afi.md", "Afi's log", 'P', false},
      {2, "diego.md", "Diego's log", 'P', false},
      {2, "erik.md", "Erik's log", 'P', false},
      {2, "pavel.md", "Pavel's log", 'P', false},
      {1, "notes/", "longer investigations", 'N', false}};

  /** The query shown in the panel. Keys that are search operators are green, the other keys blue. */
  private static final String[] QUERY = {
      "$search: {",
      "  compound: {",
      "    should: [",
      "      { text: { query: 'purple rain',",
      "                path: 'title',",
      "                score: { boost: { value: 3 } } } },",
      "      { text: { query: 'purple rain',",
      "                path: 'cast',",
      "                score: { boost: { value: 2 } } } },",
      "      { phrase: { query: 'purple rain',",
      "                  path: ['title', 'plot'],",
      "                  score: { boost: { value: 11 } } } }",
      "    ]",
      "  }",
      "}"};
  private static final Set<String> OPERATORS = Set.of("$search", "compound", "should", "text", "phrase");

  private final Kind kind;
  private final String kicker;
  private final float[] reveal = new float[3];   // 0..1 per step, eased toward 1 once the step is reached
  private float dark = 0;                        // GALAXY: 0 = light look, 1 = dark look
  private float focus = 0, pinned = 0;           // QUERY
  private int start_ms = -1, last_frame = -10;

  public PavelSlide(Kind kind) {
    super(switch (kind) {
      case GALAXY -> "One look, every deck";
      case QUERY -> "The $search query panel";
      case EXPORT -> "Export to HTML";
      case CONTEXT -> "Context for people and agents";
    });
    this.kind = kind;
    this.kicker = switch (kind) {
      case GALAXY -> "SECTION 02  ·  GALAXY THEME";
      case QUERY -> "SECTION 02  ·  QUERY PANEL";
      case EXPORT -> "SECTION 02  ·  SHARE A DECK";
      case CONTEXT -> "SECTION 02  ·  HOW WE WORKED";
    };
  }

  @Override
  public int getNumberOfSteps() {
    return 2;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.frameCount - last_frame > 2) {   // (re)entering the slide: start the animation again
      start_ms = p.millis();
      java.util.Arrays.fill(reveal, 0);
      dark = 0;
      focus = 0;
      pinned = 0;
    }
    last_frame = p.frameCount;
    for (int i = 0; i < reveal.length; i++) reveal[i] += ((step >= i ? 1 : 0) - reveal[i]) * 0.10f;
    float intro = ease(Math.min(1, (p.millis() - start_ms) / 700f));

    p.theme.header(p, kicker, getTitle());
    switch (kind) {
      case GALAXY -> drawGalaxy(p, step, intro);
      case QUERY -> drawQuery(p, step, intro);
      case EXPORT -> drawExport(p, step, intro);
      case CONTEXT -> drawContext(p, step, intro);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }

  // ---------------------------------------------------------------- GALAXY

  private void drawGalaxy(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    float target = switch (step) {
      case 0 -> 0;
      case 1 -> 1;
      default -> ((p.millis() - start_ms) / 1700) % 2 == 0 ? 0 : 1;   // flip, to show the one-flag switch
    };
    dark += (target - dark) * 0.09f;

    // Three slide cards, fanned, each a little mock slide that wears whichever look is current
    float cw = 340, ch = 196;
    for (int i = 0; i < 3; i++) {
      float t = ease(Math.min(1, Math.max(0, (p.millis() - start_ms - i * 140) / 600f)));
      float x = 80 + i * 150 + (1 - t) * -60, y = 262 + i * 56 + 6 * PApplet.sin(p.millis() / 700f + i);
      int bg = p.lerpColor(0xFFFFFFFF, 0xFF011520, dark);
      int ink = p.lerpColor(0xFF1C2D38, 0xFFFFFFFF, dark);
      int bar = p.lerpColor(0xFFB8C4C2, 0xFF3D4F58, dark);
      int hi = p.lerpColor(0xFF00684A, accent, dark);
      p.noStroke();
      p.fill(0, 0, 0, 110 * t);
      p.rect(x + 6, y + 10, cw, ch, 12);
      p.fill(bg, 255 * t);
      p.stroke(p.lerpColor(0xFFC1C7C6, 0xFF1C2D38, dark), 255 * t);
      p.strokeWeight(1.5f);
      p.rect(x, y, cw, ch, 12);
      p.noStroke();
      if (dark > 0.02f) {
        p.fill(accent, 40 * dark * t);   // the backdrop: a soft glow in the corner
        p.circle(x + cw - 40, y + 30, 150 * dark);
      }
      p.fill(hi, 255 * t);
      p.rect(x + 24, y + 26, 70, 7, 3);
      p.fill(ink, 255 * t);
      p.rect(x + 24, y + 46, 220 - i * 30, 22, 4);
      p.fill(bar, 255 * t);
      for (int l = 0; l < 3; l++) p.rect(x + 24, y + 88 + l * 22, 280 - l * 46, 9, 4);
      p.fill(hi, 255 * t);
      p.rect(x + 24, y + ch - 32, 36, 8, 3);
    }

    // The theme the cards are wearing
    String mode = dark > 0.5f ? "dark" : "light";
    p.theme.monoFont(p, 20);
    float chip_w = p.textWidth("PROCESSCENE_THEME=light") + 36;
    p.noStroke();
    p.fill(p.theme.color_by_name("panel"), 255 * intro);
    p.stroke(p.theme.color_by_name("line"), 255 * intro);
    p.rect(80, 600 + 0, chip_w, 44, 10);
    p.noStroke();
    p.fill(accent, 255 * intro);
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    p.text("PROCESSCENE_THEME=" + mode, 98, 622);

    // Palette, from the theme itself
    String[] names = {"accent", "amber", "muted", "line", "panel", "token_fill"};
    for (int i = 0; i < names.length; i++) {
      float s = ease(Math.min(1, reveal[1] * 1.4f - i * 0.08f));
      p.fill(p.theme.color_by_name(names[i]), 255 * Math.max(0, s));
      p.stroke(p.theme.color_by_name("line"), 200 * Math.max(0, s));
      p.rect(80 + i * 64, 668, 52, 52, 10);
    }
    p.noStroke();
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("muted"), 255 * reveal[1]);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text("p.theme.color_by_name(...)", 80, 752);

    captions(p, CAPTIONS_GALAXY, step, 940, 262, 480, intro);
  }

  // ---------------------------------------------------------------- QUERY

  private void drawQuery(ProcessCene p, int step, float intro) {
    focus += ((step >= 1 ? 1 : 0) - focus) * 0.10f;
    pinned += ((step >= 2 ? 1 : 0) - pinned) * 0.10f;
    int accent = p.theme.color_by_name("accent");

    // The panel grows a little when focused; it grows about its top left corner
    float px = 80, py = 236, pw = 800, ph = 452;
    float scale = 1 + 0.06f * focus;
    p.pushMatrix();
    p.translate(px, py);
    p.scale(scale);
    p.noStroke();
    if (focus > 0.02f) {
      p.fill(accent, 22 * focus);
      p.rect(-10, -10, pw + 20, ph + 20, 22);
    }
    p.fill(p.theme.color_by_name("panel"), 255 * intro);
    p.stroke(accent, (70 + 185 * focus) * intro);
    p.strokeWeight(1.5f + 1.5f * focus);
    p.rect(0, 0, pw, ph, 14);
    p.noStroke();

    // Title strip
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("muted"), 255 * intro);
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    p.text("db.movies.aggregate([", 26, 28);
    if (pinned > 0.02f) {
      p.fill(p.theme.color_by_name("amber"), 255 * pinned);
      p.textAlign(PApplet.RIGHT, PApplet.CENTER);
      p.text("PINNED  ·  q", pw - 26, 28);
    }

    // The query, typed out character by character, colour-coded as it goes
    p.theme.monoFont(p, 19);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    float cw = p.textWidth("M");
    int typed = (int) Math.max(0, (p.millis() - start_ms - 500) / 9f);
    int left = typed;
    for (int l = 0; l < QUERY.length && left > 0; l++) {
      String line = QUERY[l];
      int n = Math.min(line.length(), left);
      left -= line.length() + 1;
      float x = 26, y = 66 + l * 26;
      for (Seg s : tokens(p, line.substring(0, n))) {
        p.fill(s.color);
        p.text(s.text, x, y);
        x += cw * s.text.length();
      }
    }
    if (typed < totalChars() && (p.millis() / 400) % 2 == 0) {   // blinking cursor while typing
      p.fill(accent);
      p.rect(26 + cw * lastLineLen(typed), 66 + lineAt(typed) * 26 - 18, 3, 22);
    }
    p.popMatrix();

    // Legend: what each colour means
    p.theme.monoFont(p, 15);
    String[] legend = {"operator", "option", "string", "number"};
    int[] colors = {accent, BLUE, LIME, p.theme.color_by_name("amber")};
    float lx = 80;
    for (int i = 0; i < legend.length; i++) {
      p.fill(colors[i], 255 * reveal[1]);
      p.circle(lx + 6, 750, 11);
      p.fill(p.theme.color_by_name("muted"), 255 * reveal[1]);
      p.text(legend[i], lx + 20, 755);
      lx += 40 + p.textWidth(legend[i]) + 26;
    }

    captions(p, CAPTIONS_QUERY, step, 940, 262, 480, intro);
  }

  private static final int BLUE = 0xFF5CC6FF, LIME = 0xFFB1FF05;

  private static class Seg {
    final String text;
    final int color;
    Seg(String text, int color) {
      this.text = text;
      this.color = color;
    }
  }

  /** Split one line of the query into coloured pieces. */
  private List<Seg> tokens(ProcessCene p, String line) {
    List<Seg> out = new ArrayList<>();
    int plain = p.theme.foreground, accent = p.theme.color_by_name("accent"), amber = p.theme.color_by_name("amber");
    int i = 0;
    while (i < line.length()) {
      char c = line.charAt(i);
      int j = i + 1;
      int color = p.theme.color_by_name("muted");
      if (c == '\'') {
        while (j < line.length() && line.charAt(j) != '\'') j++;
        j = Math.min(line.length(), j + 1);
        color = LIME;
      } else if (Character.isDigit(c)) {
        while (j < line.length() && Character.isDigit(line.charAt(j))) j++;
        color = amber;
      } else if (Character.isLetter(c) || c == '$') {
        while (j < line.length() && (Character.isLetterOrDigit(line.charAt(j)) || line.charAt(j) == '$')) j++;
        String word = line.substring(i, j);
        boolean key = j < line.length() && line.charAt(j) == ':';
        color = key ? (OPERATORS.contains(word) ? accent : BLUE) : plain;
      }
      out.add(new Seg(line.substring(i, j), color));
      i = j;
    }
    return out;
  }

  private static int totalChars() {
    int n = 0;
    for (String l : QUERY) n += l.length() + 1;
    return n;
  }

  private static int lineAt(int typed) {
    int left = typed;
    for (int l = 0; l < QUERY.length; l++) {
      if (left <= QUERY[l].length()) return l;
      left -= QUERY[l].length() + 1;
    }
    return QUERY.length - 1;
  }

  private static int lastLineLen(int typed) {
    int left = typed;
    for (String s : QUERY) {
      if (left <= s.length()) return left;
      left -= s.length() + 1;
    }
    return 0;
  }

  // ---------------------------------------------------------------- EXPORT

  private void drawExport(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    float now = (p.millis() - start_ms) / 1000f;

    // Three stops: the deck, the recording, the player
    float[] cx = {80, 330, 600};
    float bw = 200, bh = 150, by = 300;
    String[] label = {"your deck", "recording", "player + ZIP"};
    for (int i = 0; i < 3; i++) {
      float t = ease(Math.min(1, Math.max(0, now * 1.4f - i * 0.25f)));
      boolean on = i <= step;
      p.noStroke();
      p.fill(p.theme.color_by_name("panel"), 255 * t);
      p.stroke(on ? accent : p.theme.color_by_name("line"), 255 * t);
      p.strokeWeight(on ? 2.5f : 1.5f);
      p.rect(cx[i], by + (1 - t) * 20, bw, bh, 14);
      p.noStroke();
      p.theme.monoFont(p, 15);
      p.fill(on ? accent : muted, 255 * t);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text(label[i], cx[i] + bw / 2, by + bh + 30);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    // Box 1: a slide
    miniSlide(p, cx[0] + 24, by + 24, 152, 96, accent, 255 * intro);

    // Box 2: the filmstrip, one frame per step, filling up while recording
    int frames = (int) PApplet.constrain(reveal[0] * 8 + reveal[1] * 8 - 0, 0, 12);
    int shown = step == 0 ? Math.min(frames, 3) : Math.min(12, (int) ((now * 6) % 13));
    for (int f = 0; f < 12; f++) {
      float fx = cx[1] + 18 + (f % 4) * 42, fy = by + 22 + (f / 4) * 38;
      boolean on = f < (step >= 1 ? shown : Math.min(frames, 3));
      p.fill(on ? accent : p.theme.color_by_name("token_fill"), on ? 200 : 255);
      p.rect(fx, fy, 34, 26, 4);
    }

    // Box 3: the player card, with a play triangle
    p.fill(p.theme.color_by_name("token_fill"));
    p.rect(cx[2] + 24, by + 24, 152, 96, 8);
    p.fill(accent, 255 * (0.4f + 0.6f * reveal[2]));
    p.triangle(cx[2] + 88, by + 50, cx[2] + 88, by + 94, cx[2] + 124, by + 72);

    // Dots travelling along the arrows between the boxes
    for (int a = 0; a < 2; a++) {
      float x0 = cx[a] + bw + 8, x1 = cx[a + 1] - 8, y = by + bh / 2;
      p.stroke(a < step + 1 ? accent : p.theme.color_by_name("line"), 200 * intro);
      p.strokeWeight(2);
      p.line(x0, y, x1, y);
      p.noStroke();
      if (a < step + 1) {
        for (int d = 0; d < 3; d++) {
          float u = ((p.millis() / 900f) + d / 3f) % 1;
          p.fill(accent, 255 * (1 - Math.abs(u - 0.5f) * 1.2f));
          p.circle(PApplet.lerp(x0, x1, u), y, 9);
        }
      }
    }

    // The folder it writes
    float fy0 = 506;
    p.fill(p.theme.color_by_name("panel"), 255 * reveal[2]);
    p.stroke(p.theme.color_by_name("line"), 255 * reveal[2]);
    p.strokeWeight(1.5f);
    p.rect(80, fy0, 780, 214, 14);
    p.noStroke();
    p.theme.monoFont(p, 18);
    String[][] files = {
        {"Demo-20261215/", "the player: open index.html anywhere"},
        {"  frames/", "each step's animation + a still"},
        {"Demo-20261215.zip", "about 11 MB for 64 steps"}};
    for (int i = 0; i < files.length; i++) {
      float s = ease(Math.min(1, Math.max(0, reveal[2] * 1.6f - i * 0.3f)));
      p.fill(i == 0 ? accent : p.theme.foreground, 255 * s);
      p.text(files[i][0], 106, fy0 + 48 + i * 40 + (1 - s) * 10);
      p.fill(muted, 255 * s);
      p.text("# " + files[i][1], 340, fy0 + 48 + i * 40 + (1 - s) * 10);
    }
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("amber"), 255 * reveal[2]);
    p.text("PROCESSCENE_EXPORT=<dir>  for unattended exports", 106, fy0 + 188);

    captions(p, CAPTIONS_EXPORT, step, 940, 262, 480, intro);
  }

  // ---------------------------------------------------------------- CONTEXT

  private void drawContext(ProcessCene p, int step, float intro) {
    int accent = p.theme.color_by_name("accent");
    int muted = p.theme.color_by_name("muted");
    float now = (p.millis() - start_ms) / 1000f;
    float px = 80, py = 250, pw = 800, row = 38;

    p.noStroke();
    p.fill(p.theme.color_by_name("panel"), 255 * intro);
    p.stroke(p.theme.color_by_name("line"), 255 * intro);
    p.strokeWeight(1.5f);
    p.rect(px, py, pw, 40 + TREE.length * row + 20, 14);
    p.noStroke();
    p.theme.monoFont(p, 20);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    for (int i = 0; i < TREE.length; i++) {
      int indent = (Integer) TREE[i][0];
      String name = (String) TREE[i][1], comment = (String) TREE[i][2];
      char tag = (Character) TREE[i][3];
      boolean read_first = (Boolean) TREE[i][4];
      float t = ease(Math.min(1, Math.max(0, now * 3 - i * 0.25f)));   // files appear one after another
      boolean lit = switch (step) {
        case 0 -> true;
        case 1 -> tag == 'P';
        default -> read_first;
      };
      float a = 255 * t * (lit ? 1 : 0.28f);
      float x = px + 28 + indent * 34, y = py + 52 + i * row + (1 - t) * 10;
      boolean dir = name.endsWith("/");
      p.fill(dir || lit && step > 0 ? accent : p.theme.foreground, a);
      p.text(name, x, y);
      p.fill(muted, a);
      if (!comment.isEmpty()) p.text("# " + comment, px + 330, y);
      if (step == 2 && read_first && t > 0.9f) {   // the "read first" order
        p.fill(p.theme.color_by_name("amber"), 255 * reveal[2]);
        p.text(i == 1 ? "1" : "2", px + pw - 40, y);
      }
    }
    if (step == 2) {
      p.theme.monoFont(p, 15);
      p.fill(p.theme.color_by_name("amber"), 255 * reveal[2]);
      p.text("read first, in this order", px + pw - 270, py + 40 + TREE.length * row + 8);
    }
    captions(p, CAPTIONS_CONTEXT, step, 940, 262, 480, intro);
  }

  private void miniSlide(ProcessCene p, float x, float y, float w, float h, int accent, float alpha) {
    p.fill(0xFF011520, alpha);
    p.stroke(p.theme.color_by_name("axis"), alpha);
    p.strokeWeight(1);
    p.rect(x, y, w, h, 6);
    p.noStroke();
    p.fill(accent, alpha);
    p.rect(x + 12, y + 14, 40, 5, 2);
    p.fill(p.theme.foreground, alpha);
    p.rect(x + 12, y + 28, 100, 12, 3);
    p.fill(p.theme.color_by_name("muted"), alpha);
    for (int l = 0; l < 3; l++) p.rect(x + 12, y + 52 + l * 12, 120 - l * 20, 5, 2);
  }

  // ---------------------------------------------------------------- helpers

  /** The three captions on the right: the one for this step is bright, with a marker; the others stay dim. */
  private void captions(ProcessCene p, String[][] items, int step, float x, float y, float w, float intro) {
    int accent = p.theme.color_by_name("accent");
    for (int i = 0; i < items.length; i++) {
      boolean on = i == step;
      float seen = ease(Math.min(1, reveal[i] * 1.5f));
      float cy = y + i * 118;
      p.noStroke();
      p.fill(accent, (on ? 255 : 70) * intro);
      p.rect(x, cy - 4, 5, 78, 3);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.theme.bodyFont(p, 32);
      p.fill(on ? p.theme.foreground : p.theme.color_by_name("muted"), (on ? 255 : 150) * intro);
      p.text(items[i][0], x + 24, cy + 30);
      p.theme.bodyFont(p, 19);
      p.fill(p.theme.color_by_name("muted"), (on ? 255 : 110) * intro * (0.4f + 0.6f * seen));
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(items[i][1], x + 24, cy + 42, w - 24, 50);
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
  }

  private static float ease(float t) {
    return 1 - (1 - t) * (1 - t) * (1 - t);
  }
}
