package org.processcene.core;

import processing.core.PApplet;
import processing.event.KeyEvent;

/**
 * The in-app menu (Esc) and its key-binding settings screen. It is an overlay owned by ProcessCene,
 * not a Slide, so it never shows up on the table of contents or disturbs the current slide. While it
 * is open it consumes every key; ProcessCene stops sending keys to the deck.
 *
 * Menu: Up/Down + Enter. Key bindings screen: Up/Down pick an action, Left/Right pick one of its key
 * slots, Enter then press the new key, Backspace clears the slot. Esc goes back / closes.
 */
public class SettingsMenu {
  private enum Mode { CLOSED, MENU, KEYS, CAPTURE }

  private static final String[] MENU_ITEMS = {"Key bindings", "Export to HTML", "Resume presentation", "Quit"};

  private final KeyMap keys;
  private Mode mode = Mode.CLOSED;
  private int menu_index = 0;
  private int row = 0;   // 0..actions-1, then one extra row for "Reset to defaults"
  private int slot = 0;
  private String message = "";

  public SettingsMenu(KeyMap keys) {
    this.keys = keys;
  }

  public boolean isOpen() {
    return mode != Mode.CLOSED;
  }

  public void open() {
    mode = Mode.MENU;
    menu_index = 0;
    message = "";
  }

  /** Straight to the key bindings screen (used by the PROCESSCENE_MENU_SHOT screenshot mode). */
  public void openKeys() {
    mode = Mode.KEYS;
    row = 0;
    slot = 0;
    message = "";
  }

  public void close() {
    mode = Mode.CLOSED;
    message = "";
  }

  /** Esc: step back one level. */
  public void back() {
    switch (mode) {
      case CAPTURE: mode = Mode.KEYS; message = ""; break;
      case KEYS: mode = Mode.MENU; message = ""; break;
      default: close(); break;
    }
  }

  private int rowCount() {
    return KeyMap.Action.values().length + 1;
  }

  /** Handle a keyPressed while the menu is open. Non-character keys (arrows, Page Up...) arrive here. */
  public void keyPressed(ProcessCene p, KeyEvent event) {
    char k = event.getKey();
    boolean coded = (k == PApplet.CODED);
    int code = event.getKeyCode();

    if (!coded && k == 27) {
      back();
      return;
    }

    if (mode == Mode.CAPTURE) {
      if (coded) {
        String token = KeyMap.tokenForCode(code);
        if (token != null) bindCaptured(token);
      } else if (k == PApplet.BACKSPACE || k == PApplet.DELETE) {
        keys.clear(KeyMap.Action.values()[row], slot);
        message = "Cleared";
        mode = Mode.KEYS;
      }
      // typed characters are bound in keyTyped
      return;
    }

    boolean enter = !coded && (k == PApplet.ENTER || k == PApplet.RETURN);
    int up_down = coded ? (code == KeyMap.VK_UP ? -1 : code == KeyMap.VK_DOWN ? 1 : 0) : 0;
    int left_right = coded ? (code == KeyMap.VK_LEFT ? -1 : code == KeyMap.VK_RIGHT ? 1 : 0) : 0;

    if (mode == Mode.MENU) {
      // TODO(Afi?): a keyboard shortcut to quit from the menu, e.g. "q" (and maybe a first letter for each
      //  item: "k" Key bindings, "r" Resume). Today Quit is only reachable by arrowing down to it + Enter.
      //  Only in MENU mode: in CAPTURE mode "q" must stay bindable.
      menu_index = Math.floorMod(menu_index + up_down, MENU_ITEMS.length);
      if (enter) {
        switch (menu_index) {
          case 0: mode = Mode.KEYS; row = 0; slot = 0; message = ""; break;
          case 1: p.chooseHtmlExportFolder(); break;
          case 2: close(); break;
          default: p.exit(); break;
        }
      }
    } else if (mode == Mode.KEYS) {
      row = Math.floorMod(row + up_down, rowCount());
      slot = Math.floorMod(slot + left_right, KeyMap.SLOTS);
      if (up_down != 0) message = "";
      if (enter) {
        if (row == rowCount() - 1) {
          keys.reset();
          message = "Restored the default keys";
        } else {
          mode = Mode.CAPTURE;
          message = "";
        }
      } else if (!coded && (k == PApplet.BACKSPACE || k == PApplet.DELETE) && row < rowCount() - 1) {
        keys.clear(KeyMap.Action.values()[row], slot);
        message = "Cleared";
      }
    }
  }

  /** Handle a keyTyped while the menu is open: this is where the new key is captured. */
  public void keyTyped(KeyEvent event) {
    if (mode != Mode.CAPTURE) return;
    String token = KeyMap.tokenForChar(event.getKey());
    if (token != null) bindCaptured(token);
  }

  private void bindCaptured(String token) {
    KeyMap.Action action = KeyMap.Action.values()[row];
    try {
      KeyMap.Action taken_from = keys.bind(action, slot, token);
      message = taken_from == null
          ? action.label + ": " + KeyMap.display(token)
          : KeyMap.display(token) + " moved here from \"" + taken_from.label + "\"";
      mode = Mode.KEYS;
    } catch (IllegalArgumentException e) {
      message = e.getMessage() + ". Press another key, or Esc to cancel.";
    }
  }

  // ---- discoverability hint ----

  /**
   * A small "Esc  menu" chip in the top-right corner. ProcessCene shows it on the home slide only, so
   * people can find the menu without it getting in the way of the rest of the presentation.
   */
  public void drawHint(ProcessCene p) {
    if (mode != Mode.CLOSED) return;
    Theme t = p.theme;
    p.push();
    p.noStroke();
    t.monoFont(p, 15);
    float cw = p.textWidth("Esc") + 22;
    t.bodyFont(p, 15);
    float lw = p.textWidth("menu");
    float h = 24, gap = 10;
    float x = p.width - 24 - (cw + gap + lw);
    float y = 20;

    p.fill(mix(p, 0.30));
    p.rect(x, y + 3, cw, h, 6);
    p.fill(mix(p, 0.15));
    p.rect(x, y, cw, h, 6);
    p.fill(t.foreground);
    t.monoFont(p, 15);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("Esc", x + cw / 2, y + h / 2 - 1);

    p.fill(mix(p, 0.62));
    t.bodyFont(p, 15);
    p.textAlign(PApplet.LEFT, PApplet.CENTER);
    p.text("menu", x + cw + gap, y + h / 2 - 1);
    p.pop();
  }

  // ---- drawing ----
  // A card centred over a dimmed deck. Greys are mixes of the theme's own background and foreground,
  // so the screen works on the dark and the light theme; the theme's "accent" marks the selection.

  private static final String[] GROUP_TITLES = {"Moving through the deck", "Within a slide", "Shortcuts"};
  private static final int[] GROUP_STARTS = {0, 4, 8}; // indexes into KeyMap.Action.values()

  private static final float KEYS_W = 820, KEYS_H = 810;  // + Fullscreen row (#11), + Reset timer row
  private static final float MENU_W = 820, MENU_H = 498;  // + Export to HTML item (#10)
  private static final float PAD = 40;
  private static final float ROW_H = 30, GROUP_H = 28, CAP_H = 24;

  private int mix(ProcessCene p, double amount) {
    return p.lerpColor(p.theme.background, p.theme.foreground, (float) amount);
  }

  private int accent(ProcessCene p) {
    return p.theme.color_by_name("accent");
  }

  /** Text colour that reads on top of the accent. */
  private int onAccent(ProcessCene p) {
    return p.brightness(accent(p)) > 140 ? p.color(0, 30, 43) : p.color(255);
  }

  public void draw(ProcessCene p) {
    if (mode == Mode.CLOSED) return;
    Theme t = p.theme;
    boolean menu = (mode == Mode.MENU);
    float w = menu ? MENU_W : KEYS_W;
    float h = menu ? MENU_H : KEYS_H;

    p.push();
    p.noStroke();
    p.fill(t.background, 225);
    p.rect(0, 0, p.width, p.height);

    // Shrink to fit small windows; never grow past the design size
    float scale = Math.min(1f, Math.min((p.width - 40) / w, (p.height - 40) / h));
    p.translate((p.width - w * scale) / 2, (p.height - h * scale) / 2);
    p.scale(scale);

    // card: soft shadow, filled face, hairline border
    p.fill(0, 70);
    p.rect(0, 14, w, h, 16);
    p.fill(t.background);
    p.rect(0, 0, w, h, 16);
    p.fill(mix(p, 0.06));
    p.stroke(mix(p, 0.20));
    p.strokeWeight(1);
    p.rect(0, 0, w, h, 16);
    p.noStroke();

    if (menu) {
      drawMenu(p, w, h);
    } else {
      drawKeys(p, w, h);
    }
    p.pop();
  }

  private void header(ProcessCene p, String kicker, String title, String subtitle) {
    Theme t = p.theme;
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.fill(accent(p));
    t.bodyFont(p, 14);
    p.text(kicker, PAD, 48);
    p.fill(t.foreground);
    t.bodyFont(p, 38);
    p.text(title, PAD, 94);
    p.fill(mix(p, 0.62));
    t.bodyFont(p, 18);
    p.text(subtitle, PAD, 124);
  }

  private void footer(ProcessCene p, float w, float h, String hints) {
    p.stroke(mix(p, 0.16));
    p.strokeWeight(1);
    p.line(PAD, h - 58, w - PAD, h - 58);
    p.noStroke();
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.fill(mix(p, 0.58));
    p.theme.bodyFont(p, 16);
    p.text(hints, PAD, h - 26);
  }

  private void drawMenu(ProcessCene p, float w, float h) {
    Theme t = p.theme;
    header(p, "PROCESSCENE", "Menu", "Presentation controls");

    float row_h = 60;
    float y = 160;
    for (int i = 0; i < MENU_ITEMS.length; i++) {
      boolean selected = (i == menu_index);
      float ry = y + i * (row_h + 8);
      if (selected) {
        p.fill(accent(p));
        p.rect(PAD - 12, ry, w - 2 * (PAD - 12), row_h, 10);
      } else {
        p.fill(mix(p, 0.08));
        p.rect(PAD - 12, ry, w - 2 * (PAD - 12), row_h, 10);
      }
      p.fill(selected ? onAccent(p) : t.foreground);
      t.bodyFont(p, 24);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(MENU_ITEMS[i], PAD + 8, ry + row_h / 2 - 2);
    }
    footer(p, w, h, "↑ ↓  choose      Enter  select      Esc  close");
  }

  private void drawKeys(ProcessCene p, float w, float h) {
    Theme t = p.theme;
    KeyMap.Action[] actions = KeyMap.Action.values();
    header(p, "SETTINGS", "Key bindings", "Pick an action, then press the key you want for it.");

    float cell_w = 130;
    float slots_x = w - PAD - KeyMap.SLOTS * cell_w;

    // column headings
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.fill(mix(p, 0.48));
    t.bodyFont(p, 13);
    String[] cols = {"PRIMARY", "ALTERNATE", "ALTERNATE"};
    for (int s = 0; s < KeyMap.SLOTS; s++) {
      p.text(cols[s], slots_x + s * cell_w, 158);
    }

    float y = 172;
    int group = 0;
    for (int i = 0; i < actions.length; i++) {
      if (group < GROUP_STARTS.length && i == GROUP_STARTS[group]) {
        p.fill(mix(p, 0.50));
        t.bodyFont(p, 14);
        p.textAlign(PApplet.LEFT, PApplet.BASELINE);
        p.text(GROUP_TITLES[group].toUpperCase(), PAD, y + 19);
        p.stroke(mix(p, 0.12));
        p.strokeWeight(1);
        p.line(PAD + p.textWidth(GROUP_TITLES[group].toUpperCase()) + 14, y + 14, w - PAD, y + 14);
        p.noStroke();
        y += GROUP_H;
        group++;
      }

      boolean on_row = (i == row);
      if (on_row) {
        p.fill(accent(p), 30);
        p.rect(PAD - 14, y, w - 2 * (PAD - 14), ROW_H, 8);
      }

      p.fill(on_row ? t.foreground : mix(p, 0.86));
      t.bodyFont(p, 18);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(actions[i].label, PAD, y + ROW_H / 2 - 1);

      for (int s = 0; s < KeyMap.SLOTS; s++) {
        boolean selected = on_row && s == slot;
        keycap(p, slots_x + s * cell_w, y + (ROW_H - CAP_H) / 2,
            KeyMap.display(keys.get(actions[i], s)), selected, selected && mode == Mode.CAPTURE);
      }
      y += ROW_H;
    }

    // reset-to-defaults button
    y += 14;
    boolean on_reset = (row == rowCount() - 1);
    float bw = 220, bh = 34;
    if (on_reset) {
      p.fill(accent(p));
      p.rect(PAD, y, bw, bh, 8);
    } else {
      p.noFill();
      p.stroke(mix(p, 0.26));
      p.strokeWeight(1);
      p.rect(PAD, y, bw, bh, 8);
      p.noStroke();
    }
    p.fill(on_reset ? onAccent(p) : mix(p, 0.80));
    t.bodyFont(p, 17);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("Reset all to defaults", PAD + bw / 2, y + bh / 2 - 1);

    // status line, right of the reset button
    if (!message.isEmpty()) {
      p.fill(accent(p));
      t.bodyFont(p, 17);
      p.textAlign(PApplet.LEFT, PApplet.CENTER);
      p.text(message, PAD + bw + 24, y + bh / 2 - 1);
    }

    footer(p, w, h, mode == Mode.CAPTURE
        ? "Press the new key      Esc  cancel"
        : "↑ ↓  action      ← →  key slot      Enter  change      Backspace  clear      Esc  back");
  }

  /** One key, drawn as a key: a face with a darker lower edge. Empty slots are a faint outline. */
  private void keycap(ProcessCene p, float x, float y, String label, boolean selected, boolean capturing) {
    Theme t = p.theme;
    boolean empty = label.isEmpty();
    String text = capturing ? "press key" : label;
    // Single punctuation marks (' , . - = [ ] \) are tiny at text size, so draw them larger
    boolean mark = !capturing && label.length() == 1 && !Character.isLetterOrDigit(label.charAt(0));
    float cap_font = mark ? 24 : 17;
    t.monoFont(p, cap_font);
    float cw = empty && !capturing ? 46 : Math.max(46, p.textWidth(text) + 26);
    cw = Math.min(cw, 122);

    if (empty && !capturing) {
      p.noFill();
      if (selected) {
        p.stroke(accent(p));
        p.strokeWeight(2);
      } else {
        p.stroke(mix(p, 0.09));
        p.strokeWeight(1);
      }
      p.rect(x, y, cw, CAP_H, 6);
      p.noStroke();
      return;
    }

    int face;
    int edge;
    int ink;
    if (capturing) {
      float pulse = 0.55f + 0.45f * (float) Math.sin(p.frameCount * 0.35);
      p.noFill();
      p.stroke(accent(p), 120 + 135 * pulse);
      p.strokeWeight(2);
      p.rect(x, y, cw, CAP_H, 6);
      p.noStroke();
      p.fill(accent(p), 60 + 60 * pulse);
      p.textAlign(PApplet.CENTER, PApplet.CENTER);
      p.fill(accent(p));
      p.text(text, x + cw / 2, y + CAP_H / 2 - 1);
      return;
    } else if (selected) {
      face = accent(p);
      edge = p.lerpColor(accent(p), p.theme.background, 0.55f);
      ink = onAccent(p);
    } else {
      face = mix(p, 0.15);
      edge = mix(p, 0.30);
      ink = t.foreground;
    }
    p.fill(edge);
    p.rect(x, y + 3, cw, CAP_H, 6);
    p.fill(face);
    p.rect(x, y, cw, CAP_H, 6);
    p.fill(ink);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text(text, x + cw / 2, y + CAP_H / 2 - 1);
  }
}
