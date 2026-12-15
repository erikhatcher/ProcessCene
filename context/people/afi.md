# Afi

**Current focus:** in-app menu with a key bindings settings screen (branch `afi/settings-menu`).

## Log
### 2026-12-15
- Built the Esc menu and a key bindings settings screen: pick an action, press a new key, saved to
  `~/.processcene/keys.properties`. New classes `core/KeyMap` and `core/SettingsMenu`; `ProcessCene`
  dispatches keys through `KeyMap` instead of a hard-coded switch.
- Arrow keys and Page Up/Down are bound by default; added a Back action; `>` `.` and `<` `,` also move
  between steps (old `[` and `'` kept).
- Fixed the `t` key: it jumped to slide 1, which is no longer the table of contents. It now finds the
  table of contents slide.
- Added an "Esc menu" hint on the home slide, `KeyMapTest`, and a `PROCESSCENE_MENU_SHOT` screenshot mode.
- Opened a PR into `Hackathon`.

### 2026-12-10
- Installed JDK 21 (Homebrew `openjdk@21`, keg-only; run with `JAVA_HOME=/opt/homebrew/opt/openjdk@21`).
- Ran `AtlasDemo` against Atlas (`ATLAS_URI` set in the environment, not committed).
- Added my people file to `context/`.

## Open questions
- Page Up/Down and Home/End rely on the standard Java key codes. Not yet tried on a presentation clicker.
- Which ideas from the hackathon notes should I take next?
