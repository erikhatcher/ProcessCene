package org.processcene.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Which keys do what. Each {@link Action} has up to {@link #SLOTS} keys bound to it.
 *
 * A key is a token string: a single typed character ("]"), or one of the names SPACE, LEFT, RIGHT, UP,
 * DOWN, PAGE_UP, PAGE_DOWN, HOME, END. Typed characters arrive through keyTyped, named keys through
 * keyPressed (see ProcessCene). Esc always opens/closes the menu and can't be rebound, and 1-9 always
 * jump to a slide, so neither can be assigned here; that keeps the user from locking themselves out.
 *
 * Bindings persist to ~/.processcene/keys.properties (override with -Dprocesscene.keys=/path).
 */
public class KeyMap {
  public static final int SLOTS = 3;

  public enum Action {
    NEXT("Next (step, variation, slide)"),
    PREV("Back (step, variation, slide)"),
    NEXT_SLIDE("Next slide"),
    PREV_SLIDE("Previous slide"),
    NEXT_STEP("Next step"),
    PREV_STEP("Previous step"),
    NEXT_VARIATION("Next variation"),
    PREV_VARIATION("Previous variation"),
    FIRST_SLIDE("First slide"),
    TOC("Table of contents"),
    TOGGLE_FOOTER("Toggle footer"),
    MENU("Open menu"),
    FULLSCREEN("Toggle fullscreen"),
    RESET_TIMER("Reset timer");

    public final String label;

    Action(String label) {
      this.label = label;
    }
  }

  // Java AWT virtual key codes, which Processing reports in keyCode for these keys
  public static final int VK_PAGE_UP = 33;
  public static final int VK_PAGE_DOWN = 34;
  public static final int VK_END = 35;
  public static final int VK_HOME = 36;
  public static final int VK_LEFT = 37;
  public static final int VK_UP = 38;
  public static final int VK_RIGHT = 39;
  public static final int VK_DOWN = 40;
  public static final int VK_F11 = 122;

  private final Map<Action, String[]> bindings = new EnumMap<>(Action.class);
  private final Path file;

  /** Defaults, then whatever the user saved. */
  public static KeyMap load() {
    KeyMap map = new KeyMap(defaultFile());
    map.read();
    return map;
  }

  /** Defaults only, never touching disk. */
  public static KeyMap defaults() {
    return new KeyMap(null);
  }

  public KeyMap(Path file) {
    this.file = file;
    resetToDefaults();
  }

  private static Path defaultFile() {
    String override = System.getProperty("processcene.keys");
    if (override != null && !override.isBlank()) return Path.of(override);
    return Path.of(System.getProperty("user.home"), ".processcene", "keys.properties");
  }

  public final void resetToDefaults() {
    for (Action a : Action.values()) bindings.put(a, new String[SLOTS]);
    set(Action.NEXT, "SPACE", "RIGHT", "PAGE_DOWN");
    set(Action.PREV, "LEFT", "PAGE_UP");
    set(Action.NEXT_SLIDE, "\\");
    set(Action.PREV_SLIDE, "]");
    set(Action.NEXT_STEP, ">", ".", "[");
    set(Action.PREV_STEP, "<", ",", "'");
    set(Action.NEXT_VARIATION, "=");
    set(Action.PREV_VARIATION, "-");
    set(Action.FIRST_SLIDE, "0");
    set(Action.TOC, "t");
    set(Action.TOGGLE_FOOTER, "f");
    set(Action.MENU, "?");
    set(Action.FULLSCREEN, "F11", "F");
    set(Action.RESET_TIMER, "T");
  }

  private void set(Action a, String... keys) {
    String[] slots = bindings.get(a);
    for (int i = 0; i < keys.length; i++) slots[i] = keys[i];
  }

  // ---- token <-> key conversion ----

  /** Token for a typed character, or null if it isn't bindable (control characters, DEL). */
  public static String tokenForChar(char c) {
    if (c == ' ') return "SPACE";
    if (c < 32 || c == 127 || c == 0xFFFF) return null;
    return String.valueOf(c);
  }

  /** Token for a non-character key given Processing's keyCode, or null for keys we don't map (Shift etc.). */
  public static String tokenForCode(int key_code) {
    switch (key_code) {
      case VK_LEFT: return "LEFT";
      case VK_RIGHT: return "RIGHT";
      case VK_UP: return "UP";
      case VK_DOWN: return "DOWN";
      case VK_F11: return "F11";
      case VK_PAGE_UP: return "PAGE_UP";
      case VK_PAGE_DOWN: return "PAGE_DOWN";
      case VK_HOME: return "HOME";
      case VK_END: return "END";
      default: return null;
    }
  }

  /** What to show the user for a token. */
  public static String display(String token) {
    if (token == null) return "";
    switch (token) {
      case "SPACE": return "Space";
      case "LEFT": return "←";
      case "RIGHT": return "→";
      case "UP": return "↑";
      case "DOWN": return "↓";
      case "PAGE_UP": return "Page Up";
      case "PAGE_DOWN": return "Page Down";
      case "HOME": return "Home";
      case "END": return "End";
      case "'": return "Apostrophe"; // a bare ' is a tiny tick and easy to miss
      case "\"": return "Quote";
      default: return token;
    }
  }

  /** Digits 1-9 jump to a slide and can't be reassigned. */
  public static boolean isReserved(String token) {
    return token != null && token.length() == 1 && token.charAt(0) >= '1' && token.charAt(0) <= '9';
  }

  // ---- lookup and editing ----

  /** The action bound to this key, or null. */
  public Action actionFor(String token) {
    if (token == null) return null;
    for (Action a : Action.values()) {
      for (String t : bindings.get(a)) {
        if (token.equals(t)) return a;
      }
    }
    return null;
  }

  public String get(Action a, int slot) {
    return bindings.get(a)[slot];
  }

  /**
   * Bind a key to a slot. A key that was bound to a different action is taken from it (a key can
   * only do one thing).
   *
   * @return the action the key was taken from, or null
   * @throws IllegalArgumentException if the key is reserved
   */
  public Action bind(Action a, int slot, String token) {
    if (isReserved(token)) {
      throw new IllegalArgumentException("1-9 are reserved for jumping to a slide");
    }
    Action taken_from = null;
    for (Action other : Action.values()) {
      String[] slots = bindings.get(other);
      for (int i = 0; i < SLOTS; i++) {
        if (token.equals(slots[i]) && !(other == a && i == slot)) {
          slots[i] = null;
          if (other != a) taken_from = other;
        }
      }
    }
    bindings.get(a)[slot] = token;
    save();
    return taken_from;
  }

  public void clear(Action a, int slot) {
    bindings.get(a)[slot] = null;
    save();
  }

  public void reset() {
    resetToDefaults();
    save();
  }

  /** "Space / → / Page Down" style summary of an action's keys, for hints. */
  public String describe(Action a) {
    StringBuilder sb = new StringBuilder();
    for (String t : bindings.get(a)) {
      if (t == null) continue;
      if (sb.length() > 0) sb.append(" / ");
      sb.append(display(t));
    }
    return sb.toString();
  }

  // ---- persistence ----

  private void read() {
    if (file == null || !Files.isRegularFile(file)) return;
    Properties props = new Properties();
    try (InputStream in = Files.newInputStream(file)) {
      props.load(in);
    } catch (IOException e) {
      System.err.println("Couldn't read " + file + ": " + e.getMessage() + " (using default keys)");
      return;
    }
    for (Action a : Action.values()) {
      // A saved action replaces its defaults entirely, so a cleared slot stays cleared
      boolean saved = false;
      String[] slots = new String[SLOTS];
      for (int i = 0; i < SLOTS; i++) {
        String v = props.getProperty(a.name() + "." + (i + 1));
        if (v != null) saved = true;
        slots[i] = (v == null || v.isEmpty() || isReserved(v)) ? null : v;
      }
      if (saved) bindings.put(a, slots);
    }
  }

  private void save() {
    if (file == null) return;
    Properties props = new Properties();
    for (Action a : Action.values()) {
      for (int i = 0; i < SLOTS; i++) {
        String t = bindings.get(a)[i];
        props.setProperty(a.name() + "." + (i + 1), t == null ? "" : t);
      }
    }
    try {
      if (file.getParent() != null) Files.createDirectories(file.getParent());
      try (OutputStream out = Files.newOutputStream(file)) {
        props.store(out, "ProcessCene key bindings (edit in the in-app menu: Esc)");
      }
    } catch (IOException e) {
      System.err.println("Couldn't save " + file + ": " + e.getMessage());
    }
  }
}
