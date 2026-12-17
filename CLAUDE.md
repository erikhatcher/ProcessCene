# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
./gradlew run                                            # runs the default deck (org.processcene.Demo)
./gradlew run -PmainClass=org.processcene.lucene.LuceneOverviewPresentation   # runs a specific deck
./gradlew build                                          # compile + (currently empty) test task
bin/processcene <deck> [args...]                         # hackathon <text>... | mdb <uri> <db> <coll> [index] | search [uri] [db] [coll] [index] | solr <url> <collection> [facet field]
```

- **Java 21**, pinned via a Gradle toolchain in `build.gradle` — the build no longer inherits whatever JDK happens to be on `PATH`. Gradle wrapper is 9.7.0. (Gradle ≤8.14 cannot *run* on JDK 25; if the wrapper ever needs bootstrapping again, invoke it with `JAVA_HOME` pointed at an older JDK.)
- Processing comes from Maven Central (`org.processing:core:4.5.6`), which pulls JOGL/GlueGen 2.6.0 and kotlin-stdlib transitively. The old hand-copied `lib/*.jar` + `fileTree` arrangement is gone — a clean clone now builds with no manual steps. (Processing 4 only started publishing at 4.4.4; anything older must still be copied from an install.)
- `ProcessCene.settings()` calls `pixelDensity(displayDensity())` (Processing 4.4.8+ otherwise warns at startup). The density is fixed at launch, so a window opened on a Retina screen and dragged to a density-1 display looks grainy; open it on the display you'll present on.
- `application.mainClass` reads an optional `-PmainClass` property, so switching decks doesn't require editing `build.gradle`. Each presentation class also has a `main` that calls `ProcessCene.run(Class.getName())`.
- Verifying a change means *launching a deck and looking at it* — compiling proves very little in a rendering tool. `Demo` (the default deck) is the canonical smoke-test deck: it needs no external services and covers the inverted index, the analyzer stack and KNN vector search. It adds its MongoDB slides only when `MONGODB_URI` is set and its Solr slides only when Solr answers on localhost:8983. The old talks (`FundamentalsCene`, `ShowAndTellPresentation`, ...) are deleted; their slides live in `Demo`.
- `export MONGODB_URI="mongodb+srv://..."` before `run` for MongoDB-backed slides (`ATLAS_URI` still works as a fallback; see `MongoDBSearchAdapter.uriFromEnv()`). `bin/processcene mdb` takes the URI as an argument instead; Solr slides need a reachable Solr (see `src/main/solr/*_setup.sh` and `src/main/atlas/movies-setup.mongodb.js` for data setup). Slides are expected to render an error message rather than crash when a backend is unreachable.
- No test sources exist yet; JUnit 5 + `useJUnitPlatform()` is wired up, so a new test would run via `./gradlew test --tests 'ClassName.methodName'`.

## Architecture

A presentation is a Processing sketch. `ProcessCene extends PApplet` (`core/ProcessCene.java`) owns the window, the slide list, the `Theme`, and all key handling. A concrete presentation subclasses it, and its constructor is the whole "deck": build the data, `setTheme(...)`, then chain `add(new SomeSlide(...))` calls. See `Demo.java` (the home deck) and `hackathon/HackathonPresentation.java` (a real deck mixing MongoDB, Solr and Lucene slides).

**Navigation model — slide → variation → step.** Every `Slide` reports `getNumberOfVariations()` and `getNumberOfSteps()`; `ProcessCene.keyTyped` walks steps, then variations, then slides on spacebar (other bindings in README). Variations are **1-based**, steps **0-based** (step 0 is the intro state) — `BaseSlide.getCurrentVariationIndex()` exists for indexing arrays. `setVariation` resets the step. Subclass `BaseSlide`, override `draw(ProcessCene p, int step)`, and call `super.draw(...)` (it sets the window title). Unhandled keys fall through to the current slide's `keyTyped`.

Slides do their expensive work (indexing, remote queries, image loading) in `init(ProcessCene)`, which `ProcessCene.setup()` calls once per slide and times to stdout. `draw()` runs at 20fps and should stay cheap.

**Search engine abstraction.** `SearchEngineAdapter` = `search(SearchRequest) -> SearchResponse` plus `getDocuments() -> List<DocumentAvatar>`. Three implementations, each with its own `SearchRequest` subclass that the adapter downcasts:
- `core/LuceneAdapter` + `LuceneSearchRequest` (a Lucene `Query`) — builds an in-memory `ByteBuffersDirectory` from the avatars.
- `mongodb/search/MongoDBSearchAdapter` + `MongoDBSearchRequest` (a raw BSON `Document` operator) — `$search` aggregations against Atlas.
- `solr/SolrAdapter` + `SolrSearchRequest` — raw HTTP/JSON via `java.net.http`.

`DocumentAvatar` is the shared bridge: a document plus its on-screen x/y, `on` flag, score, and its own `draw()`. Adapters keep a map from engine-native id (`ObjectId`, Solr id) back to the avatar's int `id` so results can light up the corresponding avatar. `SearchResponse` is deliberately flat (documents, max_score, parsed_query, error, explain) so a single slide renders results from any engine. `TextAnalyzer` (with `LuceneAnalyzer`, `MongoDBSearchAnalyzer`, `SolrAnalyzer`) and `Tagger` are the same pattern for analysis and tagging.

MongoDB-facing classes live in `org.processcene.mongodb.search` and are named `MongoDBSearch*` (formerly `org.processcene.atlas` / `Atlas*`). The JSON resources moved out of `src/main/resources/atlas/` to the resources root, so `load_search_request_sets` / `getFilePathFromResources` take bare filenames (`"redmonk.json"`, not `"atlas/redmonk.json"`). The data-setup scripts under `src/main/atlas/` still use the old name.

**`$search` is built as plain BSON, on purpose.** Nothing uses `com.mongodb.client.model.search` (`SearchOperator`, `SearchPath`, `SearchOptions`, `Aggregates.search`). `MongoDBSearchAdapter.search()` assembles the stage by hand — the operator document, plus `scoreDetails` alongside it — so what the code writes matches what an Atlas user writes, and so driver churn in that package can't break the decks. Keep new query construction in raw `Document` form.

**Theme.** `Theme` holds foreground/background ints, footer logo, bullet/number/document `PImage`s and a named `color_map`; `MongoTheme` is the branded subclass. Slides should pull colors via `p.theme.color_by_name(...)` rather than hardcoding. Images load in `Theme.init` / slide `init` through `ProcessCene.getFilePathFromResources("...")`, which resolves a classpath resource under `src/main/resources` to a filesystem path for Processing's `loadImage`/`loadFont`.

**Query sets from JSON.** `ProcessCene.load_search_request_sets(resource)` parses files like `resources/atlas_queries.json` into named lists of `MongoDBSearchRequest`; each entry is `{"<label>": {<search operator>}}` and the top-level key names the set (typically surfaced as a slide variation).

## Conventions

- Fields and locals use `snake_case`; methods are mixed `camelCase` (Processing/Java API overrides) and `snake_case` (this codebase's own helpers). Two-space indent.
- Presentation classes accumulate commented-out slides and alternate data sets — that's intentional scratch material for reusing a deck, not dead code to clean up unprompted.
## Team context (hackathon)

Before starting work, read `context/README.md` and `context/status.md`.
Record decisions in `context/decisions.md`. At the end of a session, update
only your own file in `context/people/`.
