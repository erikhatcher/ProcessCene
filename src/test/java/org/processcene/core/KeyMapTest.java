package org.processcene.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class KeyMapTest {

  @Test
  void defaultsKeepTheOriginalBindings() {
    KeyMap m = KeyMap.defaults();
    assertEquals(KeyMap.Action.NEXT, m.actionFor("SPACE"));
    assertEquals(KeyMap.Action.NEXT_SLIDE, m.actionFor("\\"));
    assertEquals(KeyMap.Action.PREV_SLIDE, m.actionFor("]"));
    assertEquals(KeyMap.Action.NEXT_STEP, m.actionFor("["));
    assertEquals(KeyMap.Action.PREV_STEP, m.actionFor("'"));
    assertEquals(KeyMap.Action.NEXT_STEP, m.actionFor(">"));
    assertEquals(KeyMap.Action.NEXT_STEP, m.actionFor("."));
    assertEquals(KeyMap.Action.PREV_STEP, m.actionFor("<"));
    assertEquals(KeyMap.Action.PREV_STEP, m.actionFor(","));
    assertEquals(KeyMap.Action.NEXT_VARIATION, m.actionFor("="));
    assertEquals(KeyMap.Action.PREV_VARIATION, m.actionFor("-"));
    assertEquals(KeyMap.Action.TOGGLE_FOOTER, m.actionFor("f"));
    assertEquals(KeyMap.Action.FIRST_SLIDE, m.actionFor("0"));
    assertEquals(KeyMap.Action.TOC, m.actionFor("t"));
  }

  @Test
  void fullscreenIsBoundToF11AndShiftF() {
    KeyMap m = KeyMap.defaults();
    assertEquals(KeyMap.Action.FULLSCREEN, m.actionFor("F11"));
    assertEquals(KeyMap.Action.FULLSCREEN, m.actionFor("F"));
    assertEquals(KeyMap.Action.TOGGLE_FOOTER, m.actionFor("f")); // lowercase f still toggles the footer
    assertEquals("F11", KeyMap.tokenForCode(KeyMap.VK_F11));
    assertEquals("F", KeyMap.tokenForChar('F'));
  }

  @Test
  void arrowsAndPageKeysAreBoundByDefault() {
    KeyMap m = KeyMap.defaults();
    assertEquals(KeyMap.Action.NEXT, m.actionFor("RIGHT"));
    assertEquals(KeyMap.Action.NEXT, m.actionFor("PAGE_DOWN"));
    assertEquals(KeyMap.Action.PREV, m.actionFor("LEFT"));
    assertEquals(KeyMap.Action.PREV, m.actionFor("PAGE_UP"));
  }

  @Test
  void bindingAKeyTakesItFromItsPreviousAction() {
    KeyMap m = KeyMap.defaults();
    KeyMap.Action taken_from = m.bind(KeyMap.Action.NEXT_SLIDE, 1, "f");
    assertEquals(KeyMap.Action.TOGGLE_FOOTER, taken_from);
    assertEquals(KeyMap.Action.NEXT_SLIDE, m.actionFor("f"));
    assertNull(m.get(KeyMap.Action.TOGGLE_FOOTER, 0));
  }

  @Test
  void rebindingTheSameSlotIsNotAConflict() {
    KeyMap m = KeyMap.defaults();
    assertNull(m.bind(KeyMap.Action.NEXT_SLIDE, 0, "\\"));
    assertEquals(KeyMap.Action.NEXT_SLIDE, m.actionFor("\\"));
  }

  @Test
  void digitsAreReserved() {
    KeyMap m = KeyMap.defaults();
    assertThrows(IllegalArgumentException.class, () -> m.bind(KeyMap.Action.NEXT, 0, "5"));
    assertEquals(KeyMap.Action.NEXT, m.actionFor("SPACE"));
  }

  @Test
  void tokens() {
    assertEquals("SPACE", KeyMap.tokenForChar(' '));
    assertEquals("]", KeyMap.tokenForChar(']'));
    assertNull(KeyMap.tokenForChar('\n'));
    assertNull(KeyMap.tokenForChar((char) 127));
    assertEquals("PAGE_UP", KeyMap.tokenForCode(KeyMap.VK_PAGE_UP));
    assertNull(KeyMap.tokenForCode(16)); // Shift
  }

  @Test
  void bindingsPersistIncludingClearedSlots(@TempDir Path dir) {
    Path file = dir.resolve("sub/keys.properties");
    KeyMap a = new KeyMap(file);
    a.bind(KeyMap.Action.NEXT_STEP, 0, "n");
    a.clear(KeyMap.Action.NEXT, 2); // Page Down no longer advances

    KeyMap b = new KeyMap(file);
    // read() is private; load through the same path the app uses
    System.setProperty("processcene.keys", file.toString());
    try {
      b = KeyMap.load();
    } finally {
      System.clearProperty("processcene.keys");
    }
    assertEquals(KeyMap.Action.NEXT_STEP, b.actionFor("n"));
    assertNull(b.actionFor(">")); // slot 0 was replaced by "n"
    assertEquals(KeyMap.Action.NEXT_STEP, b.actionFor("[")); // the other slots are untouched
    assertNull(b.actionFor("PAGE_DOWN"));
    assertEquals(KeyMap.Action.NEXT, b.actionFor("SPACE"));
  }

  @Test
  void resetRestoresDefaults(@TempDir Path dir) {
    KeyMap m = new KeyMap(dir.resolve("keys.properties"));
    m.bind(KeyMap.Action.NEXT, 0, "n");
    m.reset();
    assertEquals(KeyMap.Action.NEXT, m.actionFor("SPACE"));
    assertNull(m.actionFor("n"));
  }
}
