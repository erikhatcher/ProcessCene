# Decisions

Append-only. Newest first. Format: date, decision, reason.

## 2026-12-15 — Choose the parent folder for HTML exports
The Esc menu opens a folder picker. The selected folder holds both the timestamped player folder
and its matching ZIP, so presenters can find both together.

## 2026-12-15: Esc opens an in-app menu instead of quitting
Esc opens a menu (Key bindings, Resume, Quit) and `?` does the same. Quit moved into the menu.
Reason: one obvious place to find settings, and Esc is the key people try first. Cost: Esc no longer
closes the window straight away.

## 2026-12-15: Key bindings live in `KeyMap`, saved per user
Each action has up to three keys, saved to `~/.processcene/keys.properties` (not in the repo, so
presenters can differ). Esc and `1`-`9` can't be reassigned, so nobody gets locked out. Defaults keep
every old key and add arrows, Page Up/Down, `<` `>` `,` `.`. A key can do only one thing: binding one
that is in use moves it. Saved bindings win over new defaults until the user hits "Reset all to defaults".

## 2026-12-11: Connection string env var is `MONGODB_URI`
Decks read `MONGODB_URI`, falling back to `ATLAS_URI` so existing shells keep working
(`MongoDBSearchAdapter.uriFromEnv()`). We say "MongoDB" rather than "Atlas" in new code
and docs. Rename your export to `MONGODB_URI` when convenient.

## 2026-12-11: Dark Atlas Galaxy theme is the default for every deck
`ProcessCene` resolves the theme in one place, so decks get the new look without edits. `-Ptheme=light`
restores the classic look and `-Ptheme=deck` keeps a deck's own choice. Reason: restyling decks one by one
would leave a mixed look until the last slide is done, and the light theme stays available as a fallback.

## 2026-12-10: Afi Gbadago joins the team
Added to the team list and the `status.md` table, with her own `people/afi.md`.
All team members now have write access to the repo.

## 2026-12-10: Keep team context in `context/`
One shared folder with a personal file per person, so nobody edits the same file.
`CLAUDE.md` only points to it, so Claude sessions start with the same picture.

## 2026-12-10: Use JDK 21, not 25
`build.gradle` pins a Java 21 toolchain. We kept it as is instead of editing it to 25,
so the repo matches upstream. The README's "tested on JDK 17" note is out of date.
