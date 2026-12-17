package org.processcene.core;

import processing.core.PApplet;

/**
 * How long the talk has been running, shown in the lower-left of the footer (so the footer key hides it too).
 * It starts on the first forward move through the deck (next step, variation or slide), not at launch, so the
 * time spent waiting on the title slide doesn't count. The reset key puts it back to 0:00, waiting for the next
 * forward move. Just after each full minute it blinks a few times, so the presenter notices the time.
 */
public class PresentationTimer {
  private static final int BLINK_MILLIS = 1500;  // how long the blinking lasts after each minute mark
  private static final int BLINKS = 4;           // off/on blinks within that window

  private long started_at = -1;  // System.currentTimeMillis() at the first forward move; -1 while waiting

  /** Start counting, unless already running. */
  public void start() {
    if (started_at < 0) started_at = System.currentTimeMillis();
  }

  /** Back to 0:00; counting starts again on the next forward move. */
  public void reset() {
    started_at = -1;
  }

  public boolean isRunning() {
    return started_at >= 0;
  }

  public long elapsedMillis() {
    return isRunning() ? System.currentTimeMillis() - started_at : 0;
  }

  /** m:ss, or h:mm:ss past an hour. */
  public String text() {
    long s = elapsedMillis() / 1000;
    long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
    return h > 0 ? String.format("%d:%02d:%02d", h, m, sec) : String.format("%d:%02d", m, sec);
  }

  /** True while the time should be hidden: the "off" half of each blink, just after each full minute. */
  public boolean blinkedOff() {
    long e = elapsedMillis();
    if (e < 60_000) return false;
    long into_minute = e % 60_000;
    if (into_minute >= BLINK_MILLIS) return false;
    long period = BLINK_MILLIS / BLINKS;
    return into_minute % period < period / 2;  // each blink: off first, then back on
  }

  /** Plain text at (x, baseline y) in the current font: the footer of the original (light) look. */
  public void drawPlain(PApplet p, float x, float y, int color) {
    if (blinkedOff()) return;
    p.push();
    p.fill(color);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(text(), x, y);
    p.pop();
  }
}
