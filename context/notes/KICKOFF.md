# ProcessCene Hackathon 2026 Kickoff

## The prompt that generated this

> Let's sync on this project.  Take another good look at the structure and abstractions.  The intention is Presentation > Slides > variations/steps, leveraging an engine abstration, where many of the slides are powered by a LuceneEngine.  And let's summarize it for some new team mates coming on to work on this project. They've never touched it before so we want to give them the tl;dr and ELI5 (explain it to me like I'm 5 years old). This is a powerful tool that can get a lot better soon with some Claude powered assistance, so let's brainstorm some ideas on where to go from here too, from the github issues to any TODOs or big ideas you dream up.  Thanks!

Note: the "Lucene engine" is `LuceneAdapter`, which implements `SearchEngineAdapter`. There is no class called `LuceneEngine`.

## TL;DR for new teammates

ProcessCene is a slide-deck engine built on Processing (a Java drawing library), where the slides run live search-engine code. You show how search works by doing it on stage.

```
Presentation (a PApplet subclass; its constructor is the deck)
 └─ Slide (BaseSlide)
     └─ Variation (1-based): "which flavor", e.g. one analyzer or one query set
         └─ Step (0-based): "reveal the next thing", e.g. the next token
```

- **Presentation:** `ProcessCene` (`core/ProcessCene.java`) owns the window, the slide list, the theme and the key handling. A deck such as `Demo` or `FundamentalsCene` extends it and chains `add(new SomeSlide(...))` in its constructor.
- **Slide:** `BaseSlide` implements the `Slide` interface. You override `draw(p, step)` and report your variation and step counts. Expensive work goes in `init()`, which runs once at startup. `draw()` runs at 20fps and must stay cheap.
- **Navigation:** space walks steps, then variations, then slides. `\`, `]`, `[`, `'`, `=`, `-` and `1`–`9` handle the rest (see the README table).
- **Engine abstraction:**
  - `SearchEngineAdapter` has `search(SearchRequest) → SearchResponse` and `getDocuments()`.
  - There are three implementations: `LuceneAdapter` (in-memory index), `MongoDBSearchAdapter` (Atlas `$search`) and `SolrAdapter` (HTTP/JSON).
  - `SearchResponse` is deliberately flat, so one slide such as `TopDocsSlide` can render results from any engine.
  - `TextAnalyzer` and `Tagger` follow the same pattern.
- **Documents on screen:** `DocumentAvatar` is a document plus an x/y position, a score and an on/off glow, so search results light up the matching avatars.

Lucene is the home-court engine. The inverted-index, query-parsing, vector-search and analysis slides all use it directly. Atlas and Solr slides need a live backend, but they show an error message instead of crashing.

## ELI5

Imagine a school play where the actors are search engines.

- The **presentation** is the whole play.
- Each **slide** is a scene.
- A **variation** is the same scene with a different costume. For example, the "how words get chopped up" scene is performed once per chopper (analyzer).
- A **step** is one beat in the scene, such as the next word popping out.
- The **engine** is the actor. The audience (the slide) asks "find me everything about foo" and gets back a list of who matched and how well. The slide doesn't care whether the actor is Lucene, Solr or MongoDB, because they all answer in the same shape.
- A **document avatar** is a little paper doll for each document. When it matches, it lights up.

## Launching it

- Run `./gradlew run -PmainClass=org.processcene.FundamentalsCene`. It needs no external services.
- Java 21 is pinned by the Gradle toolchain.
- Compiling proves little in a rendering tool, so launch the deck and look at it.
- Set `ATLAS_URI` for Atlas slides.
- Commented-out slides in the deck classes are intentional scratch material, so leave them alone.

## Rough edges to know about

- The README says Java 17 and lists no Fundamentals deck, so it's stale next to `CLAUDE.md`.
- `org.processcene.TextAnalyzer`, `AllyzersSlide` and `AnalysisSlide` sit in the root package while the rest of the abstractions live in `core/`.
- `com.mongodb.atlas.cene` (`Season1`, `S1E2`) and `Demos.java` look like leftovers from the old package layout.
- `TopDocsSlide` re-runs searches on every `draw()` (there's a TODO about it).
- Jumping with the number keys (`default` case in `keyTyped`) sets `current_slide_index` directly and doesn't call `setSlide`, so it skips the variation reset.
- `SearchResponse.explain` is mostly unimplemented. `LuceneAdapter` puts the explain string on each `ResponseDocument`.
- There are no tests.

## Where to take it

**From the open GitHub issues**
1. **#2, config-driven mode.** Run a binary against a file of queries (a CSV of `q` values or `$search` JSON) and generate the `TopDocsSlide`s automatically. Claude can make this much better. Give it a plain-English prompt like "compare these 5 queries on movies" and it writes the query set and builds the deck.
2. **#1, configurable key bindings.** A small `keys.json` with presets (QWERTY, AZERTY, clicker). This also enables a clicker or remote mode.

**From the TODOs (cheap wins)**
3. Cache `TopDocsSlide` results.
4. Add a shared `Token` class for the analyzers.
5. Add a `QueryParser` abstraction so `QueryParsingSlide` loses its `if` chain.
6. Turn the repeated ToC-injection code in the decks into a helper.
7. Make `LuceneAnalyzer` use a map instead of parallel lists.
8. Remove or use `ConsoleOutputSlideBase`.

**Ideas with a Claude assist**
9. **Deck from a prompt.** "Make a 10-minute deck on BM25 vs. vectors" scaffolds a `Presentation` subclass with the right slides, data and variations.
10. **Narration and speaker notes.** Each slide gets a `getNotes()`, and Claude drafts talking points from the live state (current query, scores, tokens).
11. **"Why did this score that way?"** Claude reads `explain` output (Lucene explain, Atlas `scoreDetails`) and annotates the avatars in plain English. This also pushes `SearchResponse.explain` to be implemented properly.
12. **Query and index tuning copilot.** Show two analyzer or query variations side by side, and have Claude suggest a better analyzer chain or `$search` operator and then run it live.
13. **Smoke-test harness.** Headless runs that step through every slide and variation of `FundamentalsCene` and take screenshots. Claude can review them for rendering regressions. This would give the "launch it and look" rule an automated version.
14. **Data setup agent.** Today the Atlas and Solr scripts under `src/main/atlas/` and `src/main/solr/` are manual and partly TODO (such as the movies-to-Solr export). One command could stand up the backends and load the data.

**Bigger dreams**
15. A fourth engine (OpenSearch, Elasticsearch, or Atlas Vector Search) to prove the abstraction. The `$searchMeta`-based tagger from the `MongoDBSearchOnSolrTagger` TODO fits here too.
16. Side-by-side engine comparison. One query goes to two adapters at once, with the avatars split into two halves.
17. Audience mode. The audience submits queries from phones and they show up live.
18. A web or WASM export of the non-backend slides, so people can try them without installing Java.
19. A slide-authoring DSL. A deck becomes YAML or JSON and Java is only needed for new slide types.

Suggested first sprint: #3 and #8 as warm-ups, then #2 and #13, because they unlock most of the Claude-powered ideas.
