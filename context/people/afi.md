# Afi

**Current focus:** screen resolution and fullscreen (branch `afi/screen-resolution`).

## Log
### 2026-12-16
- Screen resolution: the window was a fixed 1500x820 with no resize or fullscreen. Slides still draw on a
  1500x820 canvas, now scaled to fit the window (bars if the shape differs); `ProcessCene.draw()` does
  the scaling and maps the mouse into canvas coordinates.
- The window opens as large as the screen allows and is resizable. `F` (Shift+f) or `F11` toggles
  fullscreen (macOS native fullscreen, maximize as the fallback); new "Toggle fullscreen" row in Key bindings.
- The title-slide blueprint grid now runs past the canvas edges, so it fills the bars.
- Slide `init()` runs at the canvas size, so layouts match what `draw()` shows.
- Tried moving the footer to the true window bottom; it looked too low, so I reverted it.
- Fullscreen spacing: a line of space above the slides, and the footer (steps, logo, "build anything")
  five lines below them; slides shrink up to 8% to make room (`TOP_LINES`, `FOOTER_LINES`).
- Fixed a stale-size bug: the window size is now read from the renderer (`g.width`/`g.height`), because
  a fullscreen resize can land mid-frame.
- Screenshot hooks: `PROCESSCENE_SHOT_FULLSCREEN=1` and `PROCESSCENE_SHOT_SLIDE=<n>` capture real
  fullscreen; screenshots are in `docs/screenshots/`.
- Tested by hand on the `sample_mflix` search deck (live Atlas): hover and navigation in fullscreen, no failures.
- Opened PR #11 into `Hackathon`; merged `Hackathon` into the branch to clear a conflict (`bin/processcene`,
  `context/decisions.md`).
- Fullscreen tested on Ubuntu (works). Not tested yet: light theme in fullscreen, Windows, an external display.
- PR #11 merged by Diego.
- Afi's Finesse (section 04 of the team talk): three animated slides in `hackathon/FinesseSlide`
  (fullscreen on any screen, key bindings with a live rebind, one canvas scaled to any shape), wired into
  `HackathonPresentation.afi()`. Press `a` in the team deck to jump to them. PR #14.
- Small shared fix in `ProcessCene.draw()`: after a slide throws, the next frame pops its leftover pushes, so
  one broken slide (Atlas down) can't break the slides after it. Flagged to Erik in the PR.
- More Finesse slides (PR #17): before/after, a grouped full key list read live from the key map, and a cue card
  with the four keys pressed in the live demo. Tile counts now come from `KeyMap` (14 actions, 3 keys each).
- The team deck needs a `MONGODB_URI` to start (Pavel's section builds an adapter); I used a dummy local
  one to look at my own slides.

### 2026-12-15
- Built the Esc menu and a key bindings settings screen: pick an action, press a new key, saved to
  `~/.processcene/keys.properties`. New classes `core/KeyMap` and `core/SettingsMenu`; `ProcessCene`
  dispatches keys through `KeyMap` instead of a hard-coded switch.
- Arrow keys and Page Up/Down are bound by default; added a Back action; `>` `.` and `<` `,` also move
  between steps (old `[` and `'` kept).
- Fixed the `t` key: it jumped to slide 1, which is no longer the table of contents. It now finds the
  table of contents slide.
- Added an "Esc menu" hint on the home slide, `KeyMapTest`, and a `PROCESSCENE_MENU_SHOT` screenshot mode.
- Opened PR #9 into `Hackathon` (merged).

### 2026-12-10
- Installed JDK 21 (Homebrew `openjdk@21`, keg-only; run with `JAVA_HOME=/opt/homebrew/opt/openjdk@21`).
- Ran `AtlasDemo` against Atlas (`ATLAS_URI` set in the environment, not committed).
- Added my people file to `context/`.

## Open questions
- Page Up/Down and Home/End rely on the standard Java key codes. Not yet tried on a presentation clicker.
- Which ideas from the hackathon notes should I take next?
- Atlas query panel (`AtlasTopDocsSlide`, Pavel) has a fixed minimum height, so it looks empty in tall
  windows. Ask Pavel before changing it.
