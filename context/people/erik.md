# Erik

**Current focus:** the team talk (`HackathonPresentation`, intro and outro, the presentation timer) for 2026-12-17. Before
that: the Lucene slides (`LuceneOverviewPresentation`, `AllAnalyzersSlide`, `InvertedIndexSlide`,
`FieldStorageSlide`). Before that: the Solr Tagger
(`bin/install solr.tagger`, `SolrTaggerSlide`), and local MongoDB Community + Search and Solr
installs (`bin/install`) with overview decks (`bin/processcene mdb`, `bin/processcene solr`).

## Log
### 2026-12-17
- Presentation timer (`core/PresentationTimer`), done from yesterday's TODO: elapsed time in the footer's
  lower-left (a chip in the dark footer, plain text in the original/retro footer). Starts on the first forward
  move (next step/variation/slide), blinks 4 times over 1.5 s after each full minute (a soft glow was too
  subtle). `T` (new `RESET_TIMER` key action) puts it back to 0:00 until the next forward move; `t` was taken
  by the table of contents, and a global `r` would have stolen SetupDeck's refresh. `f` hides it with the
  footer; never in HTML exports (dee187c).
- Faster deck start (d3f3591): `AsYouTypeSlide` ran one `$search` per prefix per side during setup (30 for
  "the purple rain", 2.8–3.8 s); each side now loads in its own background thread ("Searching…" until a
  prefix arrives). The retro `TopDocsSlide` prefetches its six queries in `init()`, and `draw()` shares them
  through `ConcurrentHashMap.computeIfAbsent`, so a query never runs twice. Still slow: the constructor's three
  `MongoClient`s and two loads of all 21,349 movies (~2.5 s), parked for a `MongoDBBaseSlide` with a shared
  client.
- Intro order: the retro slides now come before the About slide (78d7bd7).
- Retro Vectors made to teach the difference (200b56c): the query (0.32, 0.32) is nearest doc 2 (0.6, 0.05) by
  Euclidean distance (0.39 vs 0.57) but nearest doc 1 (0.53, 0.85) by cosine (13° vs 40°). The old slide
  searched with k = 2 over two documents, so both always lit up; new `VectorSearchSlide.k(int)` (default 2,
  Demo unchanged), k = 1 on the retro slide, so only the winner lights up in each variation.
- Merged Pavel's PR #15 (85b259e): four `PavelSlide`s (Galaxy theme, query panel, Export to HTML, `context/`).
  Review nits for @Pash10g on the PR: "Atlas" in an on-screen caption, "three" slides where there are four,
  the focused query panel nearly touching the captions, hardcoded colors.
- Merged Diego's PR #16 (7bb1c37): `DiegoSlide` "Run it all in Docker" (the compose stack; Xvfb → x11vnc →
  noVNC puts the window in a browser) and "What we learned building with Claude" (moved to the outro, after
  "What we built"). Two learnings are credited to me ("picked up our print-debugging tricks", "leaving // TODO:
  markers"); Diego asked for them to be checked.
- "What we built" filled in (a4bf454): new `WhatWeBuiltSlide`, four cards dealt in one per step (Run it
  anywhere, Present it, Share it, See search), each item tagged with its builders' initials, a legend below.
- `GalaxyTitleSlide` with a blank second headline line: its gap closes and the block re-centres (1d97f1a).
- Outro starts Solr live (23dfc70): `SetupDeck.taskSlide(target)` exposes one target's install slide to any
  deck (an unknown target throws there; `bin/processcene setup bogus` still exits with the message). After
  the setup overview: the Apache Solr slide (Enter runs `bin/install solr`, which restarts a stopped
  container with its collections), then `SolrTaggerSlide` on geonames, which now tags again on entry if it
  failed at startup, and on `r`. Plan: `docker stop solr` (not `rm`) before the talk.
- `bin/hackathon preflight` (b644e0d): starts Solr if needed, captures the deck (`PROCESSCENE_CAPTURE`: 86
  screenshots + `tour.mp4`) and exports it to HTML (`PROCESSCENE_EXPORT`: 86 steps, 1,587 frames), into
  `context/notes/hackathon_presentation/` (git-ignored: ~290 MB a run, the zip alone 97 MB), then stops Solr
  (a `trap`, so also on failure). First run clean.
- Tour/capture mode retired (f5294d3), done from the "one export mechanism" TODO: the HTML export is the only
  walker. `HtmlExporter` also writes `movie.ffconcat` (each saved frame held until the next, as recorded; each
  step's still held `PROCESSCENE_MOVIE_STILL_SECONDS`, default 1), and `bin/processcene` stitches it into
  `<dir>.mp4` with ffmpeg. `PROCESSCENE_TOUR`/`PROCESSCENE_CAPTURE` and the hover switches tied to them are
  gone. `bin/hackathon preflight` now does one export (+ zip + mp4) into `context/notes/export/` (git-ignored),
  and waits up to 30 s for Solr's geonames collection to load (it warned falsely while the core was loading).
- Faster exports: each step logs why it ended (settled, or capped) and how long it took, plus a summary of the
  slowest steps. Cap 7 s -> 4 s (looping animations only lose more of the same loop). A change confined to at
  most 60 of the 12,300 grid cells, measured against the screen at the last big change, no longer holds off
  settling (a pulse, a blinking cursor; still recorded), while typing or a fade adds up past it. Full deck:
  115 steps recorded in 3.5 min, 19 capped (title/splash animations, falling Top Docs), most others ~1 s.
- Deck additions: the dark-theme Vector search after Field Storage (same vectors as the retro one, via
  `vectorSearch(title)`); Movie Facets, fixed (it ran over `entities`, which has no `movies_index`, so nothing
  matched and `FacetsSlide` hit a null `meta`; now its own one-doc movies adapter, `text` across cast, title
  and plot, and a "no facets" message instead of a crash); three index-options playgrounds and their summary
  after the Solr Tagger (`IndexOptionsPresentation.addSlides(deck, names...)`; the summary counts the
  playgrounds shown, "three ways"). Mine too: `SimilaritySlide` in the intro, `oldSlides()` removed.
- Deck polish (5edc796): branch stats count merged PRs as distinct PR numbers in merge subjects (12, not 20
  merge commits) and use each person's What we built color (shared `PERSON_COLORS`); What we built
  re-derived from all 173 commits (adds bin/processcene and Euclidean vs. cosine, simpler wording); title
  subtitle names Solr; team blurbs refreshed.
- Review of the full deck (export): 115 steps for a 10-minute slot, the intro 52 of them (as you type 12, two
  vector slides 8 each, Field Storage 8, retro Top Docs 7), Pavel 21, Afi 19, outro 17, Diego 4. Cuts are the
  next job (see Before the talk).
- Afi's One canvas had a dead third press (11020dc): d3b8675 dropped its closing line but not its step, so
  step 2 drew nothing new. `getNumberOfSteps()` is the last step index (0..N inclusive); One canvas is now 1,
  like Before and after. Tell Afi, in case the line comes back. Tip: in an export log, a step that settles in
  ~0.9 s with a couple of frames is usually a press that changes nothing.
- My deck edits (11020dc): the movies galaxy and Top Docs open Pavel's section, before his four slides;
  Diego's learnings after the branch stats; splash and Thank you text.
- `VectorSearchSlide.finalOnly()` (ff31519): each similarity is one press showing its finished picture
  (`getNumberOfSteps()` 0, `draw()` renders the last step; Demo still steps through). Both hackathon vector
  slides use it via `vectorSearch(...)`: 16 presses down to 4.
- "And so much more" (3aa2339), after the branch stats: new `FeatureCloudSlide`, a word cloud of 36 more things
  from the branch's commits, pills in each builder's color (sized 1-3) drifting and bouncing off the edges,
  each other and a procedural MongoDB leaf that breathes inside three orbiting rings and sheds sparkles;
  constellation lines between neighbors; a burst out of the leaf on entry; hover one to stop it and see who
  built it. Seeded (17), untangled before the first frame, four collision passes a frame. Blurbs in
  `andSoMuchMore()`; `people()`/`initialsColors()` now shared with What we built. Also mine: `LoveLuceneSlide`
  after the intro splash (untitled, so it shows as its class name in the contents and exports).
- PRs and issues: none open on PRs, nothing unmerged worth taking (`fix-analyzer-names` is closed PR #7).
  Issue #1 (configurable keys, AZERTY) is done in practice by Afi's Esc menu (PR #9): comment now, close when
  `Hackathon` merges to `main`. #13 stays open for the proper `Theme` fix; #2 is for later. About ten merged
  teammate branches could be deleted after the talk (ask them first).
- Install/distribution ideas written up in `context/notes/install-ideas.md` (3dfd79a): release zip from a tag,
  JBang (fetches Java itself), a ghcr.io Docker image with noVNC, a Codespaces button, later Homebrew and
  jpackage; first step is merging `Hackathon` into `main`. Note left for Diego.
- Preflight after today's cuts: clean. 106 steps across 47 slides, recorded in 3.4 min (21 capped: splashes,
  titles, About, Fullscreen, the cloud). Intro 42 (was 52), Pavel 21, Afi 18, outro 19, Diego 4, title and
  agenda 2. The geonames wait worked (no false warning; the tagger tagged Charlottesville). Fallback in
  `context/notes/export/2026-12-17_09-23-28` (player 104 MB, zip 81 MB, mp4 46 MB / 5:12); older exports
  deleted.
- "Show me the code" (580a819), after About ProcessCene: the smallest possible deck, shown and then run.
  New `org.processcene.example.HelloPresentation` (a bullet list of the args, then a `MySlide` per arg; runs
  as `bin/processcene hello <text>...`) and `MySlide` (its text rides a scrolling sine wave, each letter
  tilted along the curve, wrapping off-screen). New `ShowMeTheCodeSlide` puts both real sources side by side
  (`build.gradle` copies them into the jar), syntax-colored, with a wire from `add(new MySlide(s))` to the
  class. A source can hide its details on the slide: from a comment containing "ShowMeTheCodeSlide hides" to
  `// end of details` (MySlide's `sineWave()` shows as its signature and one comment). Then my Hello bullets
  slide and `MySlide` live, on the deck's text. +3 slides, +4 presses in the intro. Never settles, so the
  export spends its full 4 s on MySlide. Three full deck runs: clean.
- Preflight at 10:08: clean, 110 steps across 50 slides in 3.6 min (22 capped). Intro 46, Pavel 21, Afi 18,
  outro 19, Diego 4, title and agenda 2. Fallback in `context/notes/export/2026-12-17_10-08-21` (player
  107 MB, zip 80 MB, mp4 47 MB / 5:26); the 09:23 export deleted.

### 2026-12-16
- Retro slides in the hackathon intro, right after the About slide, as they looked before Hackathon week:
  Top Docs "purple rain" (all 21,349 movies, matches fly into a ranked list, the rest fall away, Matrix
  style; needs `MONGODB_URI`), the white-background Vectors slide, and ShowAndTell's "Analysis Overview"
  (then `AllyzersSlide`). New `core/RetroSlide` wraps any slide and swaps the original `MongoTheme` into
  `p.theme` around its init/draw/clicks/keys (plus the old footer), so the slides' own `brand_layout == false`
  paths draw them unmodified. `TopDocsSlide` clicks now use the canvas-scaled mouse position.
- Retro Top Docs falls at full speed again (3.5 → ~18 fps): `RetroSlide` draws the wrapped slide at
  density 1 into a 1500x820 offscreen buffer and blits it to the window with bilinear smoothing. At
  Retina density 2 plus the canvas scale, every one of the 21,349 icon `image()` calls was resampled
  (64df757). Brought back the formatted-explain overlay: hover a ranked document's icon (pin it with a
  click) (05f6c19).
- The intro uses one analysis text: the first command-line argument, else "purple rain". The retro
  Analysis Overview and the live analysis/inverted-index slides all use it (c3f16af).
- Moved `HackathonPresentation` into `org.processcene.hackathon` with the team's other hackathon-only slides
  (`bin/processcene hackathon` updated).
- Merged Afi's PR #14: "Afi's Finesse" (`FinesseSlide`: fullscreen, key bindings, one canvas) replaces
  the placeholder, plus a `ProcessCene.draw()` fix that pops matrices/styles a crashed slide left pushed
  (the 32-push limit otherwise took down every slide). Review nits for @AfiMaameDufie: the new block had
  orphaned the "Log a slide exception once" comment from `reportSlideError` (fixed in the merge), and
  `FinesseSlide` hardcodes a few colors (window fill, grid green, window buttons) instead of the theme's.
- Fixed Demo's Vectors slide crashing (`ServiceConfigurationError`) when `bin/install mongot` had been run:
  mongot.jar was on every deck's classpath, and its Lucene vector format (Java 21 preview features) only
  loads on Java 21 with `--enable-preview`. Now only `org.processcene.mongodb.mongot.*` decks get the jar,
  in `bin/processcene` and `./gradlew run`. Not yet re-run: the mongot deck itself.
- README rewritten as a short HOWTO: run, add services, pick a deck, present, share, make your own deck.
- `AboutProcessCene` → `AboutProcessCeneSlide`, redesigned (flower gone): the Processing 2021 logo draws
  itself on (native strokes from the SVG), the Lucene wordmark assembles from ~2,000 scattered particles
  (they scatter from the mouse and spring back, a hit), then PROCESS + CENE slide in and meet, with a
  tagline and version chips. Replays on entry. Added to the hackathon intro, right after the splash.
- `SetupDeck` works in either environment (step 1; step 2 is a TODO): status checks go to the services
  (Compose project label for Diego's stack, `MONGODB_URI`/`SOLR_URL` where there's no Docker), the GeoNames
  check counts docs on a core or a collection, and Enter shows the `docker compose` command instead of
  running `bin/install` over the stack. Toured with real Docker, no Docker, and a fake `docker` reporting
  the stack. `pavel()`'s movies slides only with `MONGODB_URI` (the deck crashed without it).
- `HackathonPresentation` razzle dazzle: Lucene analysis and an inverted index of movie titles in the
  intro (plus compound vs. autocomplete as you type, with `MONGODB_URI`); the movies galaxy and Top Docs
  "purple rain" moved to Pavel's section as his starting point; the live setup overview
  (`SetupDeck.overviewSlide()`, new; it now checks every task itself and fits its rows) in the outro.
- Merged Pavel's PR #10 (Export to HTML: Esc menu with a folder picker, or `PROCESSCENE_EXPORT=<dir>`)
  into `Hackathon` after #11 (Afi: scaled canvas, fullscreen) and #12 (Diego: devcontainer, `SOLR_URL`)
  landed. Conflicts in `ProcessCene.draw()` (export hooks moved into the scaled draw) and
  `SettingsMenu` (both panel heights kept). Checked with a real export, menu screenshots and a tour.
- Dropped the local `solr` container and its volume, then reran setup from scratch: Solr and the
  geonames tagger came back cleanly. Setup doesn't create a Solr `movies` collection, so the Solr
  overview on movies has no data until something loads it.
- TODO added: one export mechanism for the HTML export and `PROCESSCENE_CAPTURE`.
- `HackathonPresentation` is now the team's 10-minute talk for tomorrow: a galaxy title, an agenda,
  then five sections (Introduction, Pavel's Preso, Diego's Demo, Afi's Finesse, Outro), each its own
  method taking `texts_to_analyze` and opening with a `SectionSplashSlide` (new; five animations:
  WARP, RAIN, CONSTELLATION, WAVES, GALAXY). Intro has `TeamSlide`, a mission slide and
  `BranchStatsSlide` (live from git: `main..HEAD` commits per day by person, merges, shortstat);
  each teammate starts with a `PlaceholderSlide`. Keys `i` `p` `d` `a` `o` jump to the sections,
  via a new `ProcessCene.jumpKey(char, Slide)` (KeyMap bindings still win). The deck's earlier slides
  are parked in `oldSlides()` (call commented out for now).
- Dark theme legibility, for every deck: the code font was Source Code Pro *ExtraLight* (the
  variable font's default instance), now `SourceCodePro-Medium.ttf` (cut with fonttools
  `varLib.instancer`); `MUTED` and `"axis"` brighter. Tried a larger text size too and backed it out
  (re-fitting every slide); `IndexOptionsPresentation` keeps its two-line captions and auto-fit headers.
- `MongoTOverviewPresentation` matrix: hover a query name for its `$search` JSON, an error cell for
  mongot's full message. The compound row's errors: `equals` on `specs.color` needs it indexed as
  `token`, and three of the typeset mappings only index it as `string`.
- Quieted Lucene's "Java vector incubator API enabled" INFO line (JUL, in `ProcessCene`).
- IntelliJ now sees `mongot.jar`: the `mongot` sourceSet is wired through `mongotImplementation`
  dependencies instead of hand-set classpaths (reload the Gradle project).
- Added open items: components (chip, panel, code block, popup...) and a `MongoDBSearchBaseSlide`
  with a standard connection/index status.

### 2026-12-15
- Renamed `AllyzersSlide` to `AllAnalyzersSlide` (ba3ff37).
- QueryRunner's "documents" count was the number of docs returned, not matched. `SearchResponse`
  now has `num_found` (+ `matches()`) from every adapter: Lucene `totalHits`, Solr `numFound`,
  MongoDB `$$SEARCH_META` with `count: lowerBound` (exact up to 1000, shown as "1,000+" past it).
  Checked against `$searchMeta`: purple rain 98, keanu reeves 54, prince 187 (8f7d9ab).
- TODOs: make `FacetsSlide` generic (any adapter, any facet fields/types) (eb09ee4); a keyboard
  Quit in `SettingsMenu`, noted for Afi below (d4b94ef).
- `MongoDBSearchAdapter` handles `_id`s of any type (String or ObjectId): the avatar cross-ref is
  keyed on the raw `_id`, and hits that aren't among the loaded avatars are skipped.
- `AsYouTypeSlide` (now in `mongodb.search`) fleshed out: takes a `SearchEngineAdapter` (MongoDB for
  now) and a query, one step per typed character. Queries are ported function for function from
  `suggest.js` in my mongodb-developer/mongodb-search-as-you-type-suggest (examples/movies) against
  `sample_mflix.entities` on its "entities_index" (the repo's `entities_index_config.json`).
  "matr" returns the same ten as the repo's README. Shows highlight hits, type chips, and the
  article's score figure filled in from scoreDetails for the hovered (else top) suggestion:
  ( exact ×10 + lowercased ×5 + shingled ×7 + edge + english ×0.7 + phonetic ×0.5 ) × weight.
  "the matrix" → The Matrix: 5.00 + 35.39 + 8.38 + 2.41 + 3.63 = 54.81 × 17.4 = 953.77, the score.
  Its own deck: `AsYouTypePresentation`, one slide per query: `bin/processcene sayt matr "the matrix"`.
- `bin/processcene setup entities [uri] [--force]` (`Setup`, a Java port of the repo's `setup.js`):
  `$merge`s the cast/genres/titles pipelines over `sample_mflix.movies` into `entities` (58,405, in
  ~1.6 s), creates `entities_index`, and waits until it's queryable (~35 s). Pipelines and index
  definition are resources (`entities_pipelines.json`, `entities_index_config.json`). Leaves what
  exists alone; `--force` drops and rebuilds (it dropped my old "default" index on entities).
- Startup timing: the 3-6 s "aggregate.into array" loads were the connection (DNS/TLS/auth, each
  adapter has its own client, on purpose), not the data. The adapter now logs them separately,
  e.g. `sample_mflix.movies: connected: 480ms, loaded 21349 docs: 327ms`.
- Session transcripts exported to readable Markdown in `~/dev/ProcessCene-sessions/` (outside the
  repo; `python3 -I export.py` there regenerates them, credentials redacted), for a write-up of
  the hackathon work. Raised Claude Code's `cleanupPeriodDays` to 365 (`~/.claude/settings.json`,
  all projects) so the raw transcripts aren't deleted after the default 30 days.
- `bin/processcene sayt "Testing" "keanu"` ran clean; the new timing showed `connected: 3504ms,
  loaded 1 docs: 196ms`, so a slow start is the connection, which varies run to run (0.5-3.5 s).
- As-you-type, side by side: `AsYouTypeSlide` implementations by name, "compound" (suggest.js) or
  "autocomplete" (the operator alone on `name`, × weight). `(title, engine, implementation, query)` for
  one; `(title, engine_a, impl_a, engine_b, impl_b, query)` types into two boxes together, the score
  formula only on hover (over the other column), the same entity outlined in the other column. The
  `sayt` deck: compound, autocomplete, then side by side, per query. "the matrix": after the three
  Matrix films, compound has partial matches (Material, Martin), autocomplete heavy "The ..." titles.
- Autocomplete's score didn't add up: `name` is also indexed as a string, so MongoDB Search ORs in a
  lucene.standard match on it (`+$type:autocomplete/name:matrix $type:string/name:matrix` in
  scoreDetails). The formula now shows any score part not covered by the implementation's clauses as
  an amber "implicit" row: "matrix" → 7.15 + 4.72 implicit = 11.88 × 17.4 = 206.64.
- `BulletPointsSlide` (branded) flows bullets into balanced columns when they'd overflow the footer,
  with "..." for text too wide; the `mdb` overview's 9 index names now fit in two columns.
- TODOs: deck-ify `Setup` and fold in `bin/install` (setup with pretty status and output); a MongoDB
  export mode logging every pipeline/driver command, with or without responses (CommandListener in
  `MongoDBSearchAdapter.createClient`). Reformatted the `bin/processcene` usage (blank lines between decks).
- `HackathonPresentation` sets `MongoDarkTheme` explicitly (dc386b2).
- Smoke runs of every deck (hackathon, lucene, search, mdb, solr, sayt): all clean. Gotchas found:
  curly "smart" quotes on the command line split the text into words (retype with straight quotes);
  Surround needs explicit operators (`Doc OR one`), so a plain multi-word string is a parse error on
  the Query Parsing slide; the Solr Tagger only matches exact names, so "Charlotesville" got no tag
  while "Charlottesville" does (Solr and the tagger were fine all along).
- The split timing showed MongoDB connects of 0.7-3.7 s (likely DNS for the +srv lookup) and one
  slow data load (3.7 s vs. the usual ~0.3 s), so a slow start can be either.
- Pavel opened PR #10: Export to HTML (Esc menu, native folder picker, offline player + ZIP,
  `PROCESSCENE_EXPORT=<dir>`); merges cleanly with today's work, not yet reviewed.
- Second round of deck runs (mdb, lucene, hackathon, search, solr, sayt, Demo): all clean. Demo's two
  errors are its Query Parsing slide's deliberate bad queries (`"phrase query"~-1`, `(bad syntax`);
  Demo takes no command-line texts. Idea: the `mdb` overview loads all 21,349 movies as avatars it
  never uses (~0.5 s); a `$limit: 1` adapter, as in `sayt`, would skip that.
- Open items re-sorted into one list, with the code TODOs by file, and the team's hackathon ideas
  Google Doc merged in (grouped and deduped; what's already done is noted). Diego's
  `context/notes/demo-analyzer-bug.md` now says fixed (c59f3f2), with the cause.
- `SetupDeck` (`bin/processcene setup [target] [uri]`): setup as a deck. No target: an overview (Docker
  running? `MONGODB_URI` set? each task's status) and a slide per task; a target (`mdb-community`,
  `solr`, `solr.tagger`, `entities`) builds just that task's slide, one-off. Each task slide: status
  chip, elapsed time, a progress bar, "step i of n", and the live output. Enter runs, x stops (child
  processes too), r rechecks, F twice forces (entities only); nothing runs on its own, so tours are
  safe. The `bin/install` targets are shelled out with output piped in; `bin/install` now prints
  `[N/TOTAL] what` per step for the bar (curl/git meters fill in within a step), skips a clone or
  download that's already there, waits for Solr to answer, and restarts a stopped `solr` container
  (keeping its collections) instead of failing on the name. `Setup.entities` runs in-process through
  a `Setup.Progress` listener; `org.processcene.mongodb.search.Setup entities [uri] [--force]` is
  still the headless command. Restarted my stopped Solr with `bin/install solr`: movies and geonames
  intact. A real run of `bin/processcene setup solr.tagger` (Enter) went cleanly: progress bar,
  steps and output as designed.
- TODO (open items, MongoDB): ProcessCene for developers working with an AI tool against their own
  MongoDB Search ("Hey Claude, analyze and display my collection and index..."), as an MCP server
  and/or a skill.
- Index options, doc-centric: `IndexOptionsPresentation` (in the `mdb` overview, always) has a
  slide per mdb.link/typeset playground (`typeset_playgrounds.json`: the six definitions, notes and
  queries, plus their Wireless Widget document): document fields, the definition (hover a field to
  light its lines), indexed/stored bars, capability chips (T P H S E F R), a document size bar, and
  a summary slide "Index only what the use case demands". Sizes are a cost model, not measured.
- mongot in the JVM (decision logged): `bin/install mongot` (and a `setup mongot` task) builds
  mongot with bazelisk into `.install/mongot/mongot.jar`; `src/mongot/java` has `MongoT` (parse and
  validate definitions, index documents, index/query analysis, `$search` to Lucene `Query`, hits,
  explain, Lucene field and file introspection), `MongoTAdapter`, and `MongoTOverviewPresentation`
  (definitions parsed, the Lucene index built, analysis, query translation, a queries × mappings
  matrix). Lucene and the driver pinned to mongot's versions; classes compared identical.

### 2026-12-14
- Merged Pavel's PR #8 (mongosh-style, colour-coded `$search` panel on `AtlasTopDocsSlide`) after
  a search-deck tour against MongoDB. Tried PR #7 (`LuceneAnalyzer` accepting "Standard"/"English")
  locally, but its `LuceneAnalyzer` change broke things, so it's backed out; #7 is still open, unmerged.
- Deck consolidation: deleted `SearchOffsitePresentation`, `RedMonkPresentation` (+ `redmonk_icon.png`),
  `Season1`, `S1E2`, `config.json` and the workshop `Demos` (7bd37de). Their useful bits moved into
  `HackathonPresentation`: a `FacetsSlide` (year + genre facets for "keanu reeves", on `movies_index`)
  and a `QueryRunnerSlide` (dd89a8d).
- `FacetsSlide` queries once in `init()` and shows the error on the slide instead of re-querying and
  throwing every frame (it failed when the default index didn't map `genres` as `token`) (9b92ba2).
- `SolrTaggerSlide` with no strings shows "No text to tag" instead of IndexOutOfBounds (a206eb3).
- TODO in `MongoDarkTheme`: pull its brand-neutral methods up into `Theme` (343ab85).
- Slides with no title (e.g. `LoveLuceneSlide`, which doesn't need one) log their class name at
  init instead of "null" (06fd9da). CLAUDE.md's example decks now point at `Demo` and
  `HackathonPresentation` (1a3352c).
- `ShowAndTellPresentation` crashed on its inverted index slides (analyzers "Standard"/"English"
  don't exist): `LuceneAnalyzer.addAnalyzer(name, analyzer)` lets `InvertedIndexSlide` carry its own
  `lucene.english` without adding English to every deck that loops over the analyzers (9305894).
- Deck consolidation done: `Demo` gathered all of ShowAndTell's slides, grouped with their
  near-duplicates under `DUP-ISH` comments for de-duping by hand. Its MongoDB slides appear only
  with `MONGODB_URI` set, its Solr slides only when Solr answers on localhost:8983 (3edfd97). Then
  deleted `ShowAndTellPresentation` and `FundamentalsCene` (all their slides were in `Demo`).
- `opensearch.wildcard` chips stacked in one column with tofu boxes: the copied OpenSearch
  `WildcardFieldTokenizer` lacked `clearAttributes()`, so `end()`'s position increment of 0 leaked
  into the next analysis (added, with a comment); `AllyzersSlide` draws NUL padding as `\0` (3edfd97).

### 2026-12-12
- Deleted `AnalysisSlide` (replaced by `AllyzersSlide`) and `SearchTeamSolr`: redundant. The
  deletions went in with commit 91f548f, whose message only mentions the open-items change.

### 2026-12-11
- New `NGramTokenizer` analyzer in `LuceneAnalyzer`, listed before `StandardNGram`: the same
  2-15 lowercased grams, but from `NGramTokenizer` (letters/digits only), so each gram has its own
  offsets. On "Word up": `wo[0-2] wor[0-3] word[0-4] or[1-3] ...` vs. `StandardNGram`'s
  `wo[0-4] wor[0-4] ...`. Every deck that loops over the analyzers gets it too.
- `bin/processcene lucene <text>...` runs `LuceneOverviewPresentation`, which now also has a
  `FieldStorageSlide` for every string with each Lucene analyzer (so 3 strings give 9).
- Deprecated `AnalysisSlide` (use `AllyzersSlide`) and `ShowAndTellPresentation`, each with a
  TODO to remove it when Hackathon is merged back to main. `ShowAndTellPresentation`'s own
  `AnalysisSlide` was dropped, since an `AllyzersSlide` on the same text follows it.
- `InvertedIndexSlide` hover (dark theme). A term row: its occurrences light up in the document
  cards; details show UTF-8 bytes (hex), doc freq, total term freq, BM25 idf and the postings
  (`d1×1 d2×1`). A postings badge: that doc's freq, positions, offsets with their text, field
  length vs. average and the term's BM25 score, the last three read from Lucene's `explain()`
  (e.g. "two" in "two words": 0.2269, length 2 vs. avg 2.33). The title field now indexes
  offsets. Also: "+ N MORE TERMS NOT SHOWN" when the table runs into the footer, and
  `stepPerDocument(false)` for a single finished view instead of one step per document.
- `AllyzersSlide` hover (dark theme): hovering a token pill highlights it and its offsets in the
  "input" line, and pops up term, analyzer, offsets, position, position increment/length, type,
  term frequency and UTF-8 byte count. Hover is off in tour mode on both slides.
- Fixed `AnalysisSlide` highlighting for n-grams: `NGramTokenFilter` keeps each word's offsets on
  every gram, and later grams' faint boxes painted over the current one, so only a word's last
  gram showed. The current token is now drawn last. (`NGramTokenizer` would give each gram its
  own offsets.)
- New `org.processcene.lucene.LuceneOverviewPresentation`: the command-line strings as bullets,
  `AllyzersSlide` per string and an `InvertedIndexSlide` (one doc per string, `lucene.standard`),
  all sharing one `LuceneAnalyzer`. `InvertedIndexSlide` can now take that shared analyzer; its
  default analyzer name `"Standard"` didn't exist in `LuceneAnalyzer` (index -1), which was
  `Demo`'s "Index -1" slide error. It's `"lucene.standard"` now.
- `bin/processcene` uses any deck name it doesn't know as a class name, so new decks need no
  `case`: `bin/processcene org.processcene.lucene.LuceneOverviewPresentation "Testing one two" ...`.
  A typo now gets Java's "Could not find or load main class" rather than the usage text.
- `SolrTaggerSlide` redesigned for the dark theme: theme header (kicker shows collection, tag
  and matching-doc counts), the sentence with each tag boxed, step 0 a row per tag (match count,
  top matches by population with country), then one step per tag with a card per matching
  doc. Tagging moved to `init()`. The Solr logo only shows on the light theme (its dark
  lettering vanishes on Slate). In `HackathonPresentation` right after "Strings", tagging
  every command-line string against `geonames`.
- `SolrTagger` never throws and always returns a readable `error` string: Solr down, timeouts
  (new 5 s connect / 30 s request), a missing collection or `/tag` handler (Solr answers those
  with an HTML 404, which used to surface as a JSON parse error), and Solr's JSON
  `{"error": {"msg": ...}}` (which would have been a `ClassCastException` in the slide).
- `bin/install solr.tagger`: assumes Solr is already up (`bin/install solr`). Downloads GeoNames
  `cities1000` into `.install/solr.tagger/` with an `ATTRIBUTION.txt` (CC BY 4.0), creates a
  reusable `tagger` configset (FST50 `tag` field type, `name_tag` copyField, `/tag` handler),
  a single-shard `geonames` collection (172,384 docs), and optimizes to one segment. Takes
  ~15 s; skips if `geonames` exists. Any other collection can use the tagger with
  `collection.configName=tagger`. Supersedes `src/main/solr/geonames_setup.sh`.
- GeoNames has very short town names: "to" in "Flying from Paris to Raleigh" tags Tô (BF) and
  To (MM). A population floor or stopword filter at load time would cut those.
- `FieldStorageSlide` now takes `(title, text, TextAnalyzer, analyzer_key)` and shows the key as
  its headline (anonymous analyzers like `StandardNGram` used to show "custom Analyzer"). The
  Lucene analyzer is resolved in `init`; a non-`LuceneAnalyzer` (MongoDB/Solr analyzers only
  return token lists) or an unknown key shows an error on the slide instead of crashing.
  `HackathonPresentation` shares one `LuceneAnalyzer`, opens with a "Strings" bullet slide, and
  adds a title slide per string when given more than one.
- New `FieldStorageSlide` (`org.processcene.lucene`), pure Lucene, in `HackathonPresentation`
  once per string for each of `lucene.keyword`, `lucene.standard` and `StandardNGram`
  (`bin/processcene hackathon "<text>"`). Each of 8 variations indexes one doc into its own
  `ByteBuffersDirectory` (compound files off) with one more FieldType setting: docs only,
  stored, freqs, positions, offsets, norms, term vectors, term vector positions/offsets. Shows
  the FieldType code (changes highlighted), a grid with one square per byte on disk colored by
  kind of storage (codec headers/footers dimmed), the files that changed, and what the index
  recorded per term (bytes, docs, then freq/positions/offsets as each is turned on). The line
  above the headline shows the text and term counts (total and unique).
  Hovering a square 1.5 s shows file, offset, header/footer field and nearby bytes in hex/text.
- Learned from it (one doc): codec headers/footers are about half the bytes; stored-field files
  exist even when nothing is stored; a single-doc term is inlined in the term dictionary, so
  `.doc` is empty; freqs cost 1 byte; offsets go to `.pos`, and the new `.pay` file holds only
  its header/footer; norms store no per-doc data; term vectors are the biggest jump (~350 bytes);
  stored text is LZ4-compressed (a repeated "to be" is a back-reference).
- Set `pixelDensity(displayDensity())` in `ProcessCene.settings()`: same rendering, no startup
  warning. Known: the density is picked at launch, so a window opened on the Retina laptop and
  dragged to a density-1 display (external monitor, projector) looks grainy. Open it on the
  display you'll present on, or make that the main display.
- New `solr` deck: `bin/processcene solr <solr url> <collection> [facet field]`
  (`SolrOverviewPresentation`), the Solr counterpart of the `mdb` overview. Server slide:
  system info, health, collections, CLUSTERSTATUS (shards/replicas) and configsets. Collection
  slide: ping, numFound, a sample doc, Luke's field list, request handlers, segments and the top
  values of a string field (default: the string field in the most docs; for movies pass
  `genres_ss`, since the default picks two-valued `type_s`). Checked against local Solr.
- Loaded local Solr: `movies` collection (default configset) with all 21,349 movies exported
  from local MongoDB using the field mapping commented in `src/main/solr/offsite_setup.sh`
  (that comment's `directors` is missing its `$`; the export used `$directors`). The export is
  `.install/solr/movies.json`.
- `bin/install solr` runs the official `solr:latest` Docker image as container `solr` on
  http://localhost:8983/solr (skips if already running). That's Solr 10.1.0, which starts in
  SolrCloud mode. The `src/main/solr/*_setup.sh` scripts call
  `$SOLR_HOME/bin/solr create`, which becomes `docker exec solr solr create -c ...`.
- Local MongoDB Community + MongoDB Search: `bin/install mdb-community` clones
  mongodb/mongot into `.install/mdb-community/` (git-ignored), downloads the sample data and
  runs `make docker.up MODE=latest`. If mongod exits with a featureCompatibilityVersion
  error, old Docker volumes are the cause: `make docker.clear` in the clone, then up again.
- `bin/install` switches the quick start's `mongod.conf` from `requireTLS` to `preferTLS`, so
  the local URI is just `mongodb://localhost:27017` (no TLS options, no `directConnection`).
  TLS still works; `MongoDBSearchAdapter.createClient` also honors a `tlsCAFile=<path>` URI
  option (the Java driver ignores it) for TLS-only servers with a self-signed CA.
- The quick start creates no search indexes. Created a dynamic `default` index on local
  `sample_mflix.movies` by hand (it's lost with `make docker.clear`); the `mdb` and `search`
  decks both run against the local install.
- Merged Pavel's Galaxy theme PR #6 (one conflict: both of us added to `decisions.md`).
  Console slides (`ConsoleOutputSlideBase`) now use the branded layout: theme header, accent
  command line, output shrunk to fit above the footer.
- `bin/processcene` capture mode: `PROCESSCENE_CAPTURE=<dir>` tours the deck into
  `<dir>/<timestamp>/` and makes `tour.mp4` with ffmpeg (`PROCESSCENE_CAPTURE_SECONDS`, default 3).
- `AtlasDemo` takes `[uri] [database] [collection] [index]` and is the `search` deck in
  `bin/processcene`. `MongoDBSearchAdapter.index_name` targets a search index. At startup it
  checks the index exists and opens with a warning slide listing the available ones if not.
- `bin/processcene` now takes a deck name first and passes the rest through as the deck's
  arguments: `hackathon <text>...` (HackathonPresentation) and
  `mdb <uri> <database> <collection> <index>` (OverviewPresentation). The name-to-class
  map is a `case` (macOS bash 3.2 has no associative arrays). The hard-coded `TEXTS` are gone.
- Added `mongodb.search.OverviewPresentation`: one console-style slide that steps through
  ping, `db.version()`, collection info, `countDocuments`, `$collStats`, `findOne()`,
  `getIndexes()`, `$listSearchIndexes` for the named index, and its `latestDefinition`.
  It takes the URI as an argument and doesn't read `ATLAS_URI`. It works against
  `confluent-go` (`movies` / `default`) and a second cluster (`movies` / `fully_dynamic`).
  A missing index or a bad connection shows on the slide.
- `MongoDBSearchAdapter` got a `(uri, database, collection)` constructor; `client` is public.
  Dropped `tracking` from the `$search` stage.
- Known issue: the `(database, collection, doc_selector)` constructor passes `null`
  instead of `doc_selector`, so decks relying on a selector load the whole collection.

### 2026-12-10
- Started passing a MongoDB URI on the command line. Why: `AtlasDemo` with no `ATLAS_URI`
  crashes in `setup()` (`MongoDBSearchAdapter` constructor, `AtlasDemo.java:29`) with an
  NPE from `MongoClients.create(null)`. It should show an error instead. With the URI set,
  it reran cleanly against `confluent-go`: every `$search` query ran in ~130–165 ms.
- `bin/processcene` no longer runs through Gradle: it launches `java` directly on the
  `installDist` jars (build/install/ProcessCeneGradle/lib) and passes the strings as real
  arguments. It runs `./gradlew installDist` only when the build is missing or older than
  `src/main` / build files. Uses `$JAVA_HOME` or `java` on PATH (JDK 25 here).
- Fixed `ProcessCene.getFilePathFromResources` for jar-packaged resources: it returned
  `file:...jar!/...`, which `loadImage` can't open, so every deck crashed in `Theme.init`
  when run from the built jars. It now copies such resources to a temp file once; plain
  files (under `./gradlew run`) still return their own path.
- `TempTestPresentation` renamed to `HackathonPresentation`; it's the deck we'll grow from
  here. Its constructor takes `String[] texts_to_analyze` (a bullet slide listing them plus
  one `AllyzersSlide` each), and `main` passes the command-line `args` straight through.
- Added `bin/processcene`, which launches `HackathonPresentation` via `./gradlew run`
  (pinned JDK 21, same JVM flags), passing the strings to analyze as arguments. Works from
  any directory. Verified: each string arrives intact as its own argument and gets its own
  analysis slide.
- Added `ProcessCene.run(ProcessCene sketch, String[] args)`, which launches an
  already-constructed deck via `PApplet.runSketch`, so a deck's constructor can take the
  command-line arguments. `ProcessCene` now defaults `args` to an empty array (Processing
  leaves it null when no arguments follow the class name). `TempTestPresentation` uses
  it: `./gradlew run -PmainClass=org.processcene.HackathonPresentation --args="..."`
  launches and initializes all slides cleanly.
- Surveyed Processing 4.5.6 launch options. `PApplet.main(...)` treats arguments before the
  class name as Processing options (`--present`, `--display=N`, `--location=x,y`, ...) and
  stores those after it in `PApplet.args` (only once the sketch is constructed).
  `PApplet.runSketch(String[], PApplet)` takes a sketch we construct ourselves, so the
  constructor can receive arguments. Plan: a single `ProcessCene.run(Class, String[] args)`
  that splits Processing options from ours and constructs the deck with them.
- Started on command-line launching. Finding: command-line arguments never reach a deck.
  Gradle `run` sends none unless given `--args`; every deck's `main(String[] args)` ignores
  `args`; `ProcessCene.run(name)` calls `PApplet.main(new String[]{name})` with only the
  class name. Processing would put extra arguments in `PApplet.args`, but it sets that field
  *after* constructing the sketch and before `settings()`. The decks build their slides in
  the constructor, so they couldn't see arguments there even if they were passed through.
- Confirmed `sample_mflix` is available on the shared Atlas cluster (`confluent-go`).
  `movies` has the `default` search index (dynamic, `genres` stringFacet, `year` number);
  `embedded_movies`, `embedded_movies_256`, `embedded_movies_hf` and
  `haystack_embedded_movies` have vector indexes.
- Ran `AtlasDemo` against it with `ATLAS_URI` set: loaded all 21,646 movies, every
  `$search` slide query succeeded, no exceptions.
- Tried a local `mongodb/mongodb-atlas-local` container; the image pull failed and Docker
  Desktop stopped responding. Parked in favor of the Atlas cluster.
- Pulled the `context/` structure (PR #5).

## Open items (sorted 2026-12-15)

The one place to look: everything open, including what's only a `TODO` comment in the code
(listed by file at the end) and the ideas from the team's hackathon ideas Google Doc (merged in
2026-12-15). Team-wide next steps stay in `context/status.md`.

Done from the ideas doc: configurable key mappings (Afi, PR #9; GitHub issue #1 can be closed), an
easy-run CLI (`bin/processcene`), the Galaxy/theme merge (PR #6), the MongoDB theme on every deck
(`MongoDarkTheme` is the default), connection-string-driven decks (`MONGODB_URI`, `mdb`, `search`),
and as-you-type with a drawn search box and typing animation (`sayt`).

### As-you-type (current focus)
- More implementations to compare: autocomplete with fuzzy, `edgeGram` vs. `rightEdgeGram`/`nGram`
  tokenization, or Lucene/Solr suggesters (an adapter-agnostic `suggest()` would allow the latter).
- The `sayt` usage line could mention the three slides per query (compound, autocomplete, side by side).
- A light-theme check of `AsYouTypeSlide` (only seen in the dark theme so far).
- `SetupDeck`: watch a real run of the tasks not yet run from it (mdb-community, solr, entities;
  solr.tagger ran cleanly), including curl/git meters on a fresh download; add targets
  for other missing data, e.g. the `tagger` collection `Demo`'s "Solr Tagger on Movies" needs.

### Lucene slides
- `QueryParsingSlide`: Surround doesn't analyze its terms ("Word" stays `Word`) and needs explicit
  operators (`Doc one title` is a parse error; `Doc OR one OR title` works): show that on the slide,
  or join words with OR for it. The parser `if` chain wants a parser abstraction like `TextAnalyzer`.
- `LuceneAnalyzer`: analyzers as a `Map<name, Analyzer>` instead of parallel lists; a shared `Token`
  class across analyzer implementations (also in `Demo`).
- `InvertedIndexSlide`: analyzer-name variations; index the other fields too.
- `VectorSearchSlide`: retrieve stored vectors by doc id instead of the current workaround.

### Demo deck (follow-ups from the 2026-12-14 consolidation)
- De-dupe the `DUP-ISH` groups by hand: title slides (Galaxy title, "Atlas Search" splash, outline),
  inverted indexes, "Analysis" vs. "Analysis Overview".
- The splash still says "ATLAS SEARCH"; the Table of Contents lists 18 of 24 sections with no "more"
  note, and could jump to a section on click.

### Before the talk (2026-12-17)
- Cut the intro toward ~20 steps. Done: the vector slides, 16 presses to 4 (`finalOnly()`). Left: as you type
  (12) and Field Storage (8), 20 of the intro's 46 steps (a `finalOnly()`-style option would do); the
  index-options summary alone (1 step, not 4), maybe beside Field Storage. The deck measures 110 presses
  (preflight, 2026-12-17 10:08). Then rehearse with the timer (`T` resets it).
- Docker running (Enter on the Apache Solr slide starts Solr); `MONGODB_URI` set; `git pull` (branch stats
  read git at startup). Fallback export + mp4 done (10:08 preflight); run it again after more cuts.
- Small: team slide initials in `PERSON_COLORS`; Pavel's Export slide says "about 11 MB for 64 steps" (today
  115 steps, ~80 MB), Pavel's call.

### MongoDB
- ProcessCene for developers building with an AI tool: "Hey Claude, analyze and display my
  collection and index...", run against their own MongoDB Search. An MCP server (tools that open
  the `mdb` overview, `search`, `sayt` or analysis slides for a given connection/collection/index,
  maybe returning screenshots), a Claude Code skill wrapping `bin/processcene`, or both; goes with
  the "deck from just a connection string" idea below. Questions: packaging (a jar/binary without
  a clone), credentials (env, never in tool arguments or logs), and a headless/screenshot mode
  (the HTML export, `PROCESSCENE_EXPORT`, is a start). (Added 2026-12-15.)
- Export mode logging every pipeline/driver command, with or without responses (a CommandListener in
  `MongoDBSearchAdapter.createClient`; keep credentials out of the output). Also in the ideas doc.
- The `mdb` overview loads all 21,349 movies as avatars it never uses (~0.5 s): a `$limit: 1` adapter.
- `FacetsSlide`: generic (any adapter, any facet fields/types).
- `SearchResponse.explain`: fill it in for every engine (MongoDB explain, Solr debug, Lucene explain).
- `TopDocsSlide`: cache results instead of searching every `draw()`; a key to toggle its debug info.
- `MongoDBSearchOnSolrTagger`: several cleanups noted in the code (use the tagged value directly,
  a term query instead of a phrase, remove tagged text from the query).
- A `MongoDBSearchBaseSlide` for every slide that talks to MongoDB Search: one shared pattern for
  the adapter, init/error handling and "no backend" rendering, plus a standard on-slide status
  (server/cluster, connection up or down, db.collection, index name and status, latency). (Added 2026-12-16.)

### Solr (parked)
- Solr Tagger: GeoNames tags very short names ("to" matches Tô, To), so a population floor or
  stopwords at load; a "did you mean" fallback (fuzzy `name` search) when nothing is tagged, since
  misspellings ("Charlotesville") get no tags.
- `SolrTagger` hard-codes `localhost:8983`; `SolrAnalyzer` wants an env var for the Solr URL. The
  `solr` deck could default to `http://localhost:8983/solr movies` like `search` does.
- `bin/install`: fold `solr.tagger` into `solr`; more robust error checks and parameters.
  `src/main/solr/geonames_setup.sh` is superseded by `bin/install solr.tagger`: delete it or point there.
- `SolrAdapter`: exception handling; mapping dynamic field names (`title_txt`) at query time.

### Tooling and themes
- TODO: investigate running Diego's Docker environment (`.devcontainer/`) in GitHub Codespaces. The
  `devcontainer.json` already names the compose file and forwards 6080 (noVNC), so it may mostly just work;
  check that the whole stack (app, mongod, mongot, Solr, loaders) fits a Codespace's CPU/RAM, how long the first
  data load takes there, and that the forwarded noVNC page is usable for presenting from a browser.
  (Added 2026-12-17.)
- Shared `MongoClient` across `MongoDBSearchAdapter`s (each opens its own now; ~0.5 s per adapter at deck
  start). Do it with a `MongoDBBaseSlide` infrastructure. (Added 2026-12-17.)
- One definition of the services (step 2 of making `SetupDeck` work in any environment; step 1, its
  service-based status checks, is done): make `.devcontainer/docker-compose.yml` the only definition of
  mongod, mongot, Solr and their data loaders, and `bin/install` a thin wrapper over it
  (`mdb-community` = `docker compose up -d mongod mongot mongo-init sample-data`, `solr` = `up -d solr
  solr-init`). Gains: the Solr `movies` core for free, no port clash between the two setups, no
  mongot quick-start clone in `.install/mdb-community`; `bin/processcene` could default `MONGODB_URI` to
  `mongodb://localhost:27017/?directConnection=true` when the stack is up. Inside the app container,
  `SetupDeck` could run the compose commands if the Docker socket were mounted. Touches Diego's files:
  pair with Diego. (Added 2026-12-16.)
- Components: pull drawing patterns repeated across slides into reusable pieces, e.g. a "chip"
  (text in a rounded rectangle; `MongoDarkTheme.chip` is a start), a titled panel, a code/JSON
  block with wrapping and clipping, a hover popup, a token row, a legend. Every slide hand-places
  these today. Goes with the `Theme` item below. (Added 2026-12-16.)
- Pull `MongoDarkTheme`'s brand-neutral methods (header, fonts, backdrop, footer, chip, fit, easing,
  grid) up into `Theme` so other themes render similarly; `Theme` named colors and generic bullet art.
  Also the proper fix for issue #13 (then drop `MongoDarkTheme.of(p)`).
- The light theme (`PROCESSCENE_THEME=light`) looks bad now (seen touring `Demo` with it, 2026-12-16):
  fonts are larger than they used to be while the other sizes and positions didn't change (text
  overlaps, e.g. the inverted index postings list), and some slides have background/foreground too dark
  to read, or little contrast between text and background. Tabled for now; goes with the `Theme` item
  above.
- Screen resolution (Afi, ideas doc) and choosing the launch display (`--display=N` /
  `PROCESSCENE_DISPLAY`), since pixel density is fixed at launch: offered, undecided.
- Keystrokes that reach the window during an export can disturb it (Esc cancels it).
- `bin/processcene` could warn when an argument starts or ends with a curly quote (the text got split).
- Review Pavel's PR #10 (Export to HTML); it merges cleanly with `Hackathon`.

### Ideas from the team doc (not started)
- Relevancy and scoring:
  - Similarity formulas: MongoDB Search now has options (BM25 and others); compare them side by side,
    the way `sayt` compares suggestion implementations.
  - Doc-to-index zoom: a typical JSON document in the center, with the queries that should match it
    (exact, words, starts-with variations, ...) arranged by relevancy order.
  - Matched clauses down to the terms involved (the as-you-type score formula is a start).
- Indexing views:
  - Index options: `store`, `storedSource`, `indexOptions` (docs/freqs/positions/offsets), norms; per
    index and per term, with use cases. Show the index definition's JSON for a string field with a
    graph and use cases below. `sample_mflix.movies` already has `strings_default`, `strings_pos_only`,
    `strings_no_pos` and `strings_no_norms` for exactly this.
  - Nested documents: how an `embeddedDocuments` mapping affects indexing, querying/faceting, updates.
  - Address search, over several slides: an index configured cleverly (multis, token only where it
    counts for faceting and equals, per-field synonyms); the doc mapped to its index structures (each
    field to one or more, with analysis and per-term docs/positions/freqs/offsets); queries spread and
    weighted across multis with context (current location); matched clauses down to terms.
- A deck from just a connection string: introspect (the `mdb` overview), which fields are searchable
  and how, which are facetable, charts of top facet values (pie, Venn), then search, facets and
  autocomplete on any collection. GitHub issue #2 ("binary, config-file driven presentation mode")
  belongs here too.
- MongoDB Vector Search: a `$vectorSearch` slide alongside the Lucene KNN `VectorSearchSlide`.
- Tight mongot integration: mongot Community as a real dependency, to parse an index definition and
  report on it, index documents through it, show its analysis, and so on.
- Exploring Lucene's scaling laws.
- Team tooling (Diego): a container to run the app; a git skill so Claude doesn't attribute code to itself.

### For Diego
- Install and distribution ideas in `context/notes/install-ideas.md` (2026-12-17): how to get ProcessCene to
  people with as few prerequisites as possible, e.g. `processcene mdb <uri> ...` without a clone. Several build
  on your work: a Docker image on ghcr.io from your compose stack (noVNC in the browser, and exports without a
  screen in CI), and the Codespaces button on top of `.devcontainer/`. Your take on those two especially (image
  size, the noVNC setup, what Codespaces can handle) before anyone starts.
- FYI: `context/notes/demo-analyzer-bug.md` now says fixed (c59f3f2), with the cause.

### For Pavel
- Can `AtlasDemo`'s `PROCESSCENE_SHOTS` mode go? The HTML export (`PROCESSCENE_EXPORT`, also an mp4 via
  `bin/processcene`) covers every slide/variation/step of any deck, and its hard-coded `shot_plan`
  is off by one when the missing-index slide shows (`TODO(Pavel)` in `AtlasDemo.java`).
- PR #7 (accepting "Standard"/"English" in `LuceneAnalyzer`) was closed 2026-12-15; nothing left there.

### For Afi
- Quit from the menu by keyboard: today it's arrow down to Quit + Enter. `TODO(Afi?)` in
  `SettingsMenu.keyPressed` suggests "q" (main menu only).
- `FinesseSlide`: take the hardcoded colors (`0xFF011520` window fill, `0xFF00ED64` grid, the window
  buttons) from `p.theme.color_by_name(...)`, so the slides follow the theme. (PR #14 review, 2026-12-16.)

### Code TODOs, by file (`grep -rn TODO src/main/java`)
37 comments in 21 files; the ones above are summarized there. The rest are small: `DocumentsSlide`
(id lookup loops over all docs), `MongoDBSearchAdapter` (report explain, error handling, note slow
bulk loads), `MongoDBSearchToLuceneAdapter` (missing field weights, `defaultOperator`),
`MongoDBSearchAnalyzer` (waiting on a MongoDB Search analysis API).
