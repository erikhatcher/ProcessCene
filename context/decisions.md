# Decisions

Append-only. Newest first. Format: date, decision, reason.

## 2026-12-17: Pavel's talk slides are self-contained animations, not screenshots of the features
`PavelSlide` (Galaxy theme, query panel, Export to HTML) draws its own pictures with the theme's colours and
fonts, so the section runs with no MongoDB, Solr or recorded images, and follows whichever theme is active.
Reason: the section must work on a laptop with no services. Cost: the query panel shown is a copy of the
styling in `AtlasTopDocsSlide`, not the live panel; the live one still follows after the three slides.

## 2026-12-17: Diego's talk slides draw their own diagrams, and tag where each learning came from (Diego)
`DiegoSlide` (Docker stack and display pipeline, learnings) is drawn with the theme's colours and fonts, like
`PavelSlide`, so it needs no Docker, MongoDB or Solr on the presenting laptop. Each learning on the slide names its
source (a teammate from the notes doc, or "this build"). Reason: the slide should not credit a teammate with
something they didn't say. Cost: the diagram is a drawing, so it must be updated by hand if the compose stack changes.

## 2026-12-16: Scale a fixed 1500x820 canvas to the window instead of re-laying out every slide
`ProcessCene.draw()` scales the deck to fit, with bars if the window is another shape. While a slide draws
it sees `width`/`height`/`mouseX`/`mouseY` of the canvas, so no slide needed changes. Reason: 24 files read
the window size and some use fixed positions; re-laying out each one is a big, risky job. Cost: bars on
screens that are not the same shape. A true responsive layout can come later, slide by slide.

## 2026-12-16: Dark theme code font is Source Code Pro Medium, labels brighter
`MongoDarkTheme` loads `fonts/SourceCodePro-Medium.ttf` and `MUTED`/`"axis"` are brighter. Reason: the
bundled `SourceCodePro.ttf` is a variable font and Java renders its default instance, ExtraLight, so
code and labels were hard to read. Text sizes stay as they were: scaling them up would mean re-fitting
every hand-placed slide.

## 2026-12-15: mongot runs in the JVM, but stays optional and out of git
`bin/install mongot` builds mongot from github.com/mongodb/mongot with Bazel into
`.install/mongot/mongot.jar` (git-ignored); `build.gradle` compiles `src/mongot/java`
(`org.processcene.mongodb.mongot`: `MongoT`, `MongoTAdapter`, `MongoTOverviewPresentation`) only when
the jar is there. When it is, Lucene is pinned to mongot's 10.4.0 (MongoDB's fork, 10.4.0-5, for core,
codecs, backward-codecs, join) and the driver to 5.8.0, so the classes duplicated in the jar are
identical. Reason: mongot is SSPL and ProcessCene is Apache-2.0, so we don't redistribute it; and
`MongoTAdapter` stays separate from `MongoDBSearchAdapter` to keep the in-JVM and over-the-wire
capabilities distinct.

## 2026-12-15: Dev environment as a devcontainer, all files in `.devcontainer/` (Diego)
Compose stack: `app` (JDK 21 + Xvfb/openbox/x11vnc/noVNC, window at http://localhost:6080/vnc.html),
`mongod` + `mongot` (MongoDB Community with Search, single-node replica set), `solr`. Mongo and Solr are
separate services, not inside the Java container. Display is our own entrypoint, not the `desktop-lite`
feature, so plain `docker compose -f .devcontainer/docker-compose.yml up` works too. Solr URL is now
configurable through `SOLR_URL` (`SolrConfig`), default unchanged. Reason: one reproducible setup for the
team without installing a JDK, Mongo or Solr, and a desktop UI that works on any host. Native
`./gradlew run` is unchanged.
Data loads automatically on `up`, for Mongo and Solr: a one-shot `sample-data` service downloads MongoDB's official
`sampledata.archive` (398 MB, cached in git-ignored `.devcontainer/sample-data/`), restores `sample_mflix` with
`mongorestore`, creates the `default` and `movies_index` search indexes, exports the movies as Solr JSON and downloads
GeoNames cities1000 (CC BY 4.0); a one-shot `solr-init` then loads the Solr `movies`, `tagger` and `geonames` cores
(tagger names come from `src/main/solr/*-tagger.json`). Both skip work already done, so later starts are quick. Chosen
over an opt-in command because a fresh clone should show real slides with no extra step; cost: the first start
downloads about 400 MB and takes a few minutes, and without network both databases stay empty. `app` does not wait for
the loaders.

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
