# Pavel

**Current work** — HTML deck export and its destination picker.

**2026-12-14: `$search` query panel on `AtlasTopDocsSlide`** (branch `query-panel-highlighting`). The query
at the bottom right is now pretty-printed mongosh-style (unquoted keys, 'strings', one `should` clause per
line) and colour-coded: operators green, options blue, strings lime, numbers amber; inside `queryString`
strings the `field:` prefixes and `^boosts` are highlighted. The code shrinks 14 -> 10 px to fit. Hover the
panel to focus it (bigger, bold, green glow, slide dimmed); click it or press `q` to pin it (clicker-friendly).
Checked in `AtlasDemo` against Atlas.

**Focus was:** Galaxy theme rollout. Use the Atlas Galaxy theme (`MongoDarkTheme`, brand fonts,
`Galaxy` backdrop) and the MongoDB deck skill to restyle all the other slides so the whole
deck set looks consistent and good. Branch: `galaxy-theme-rollout`.

## Progress
- [x] Theme hooks in core (`Theme.header/bodyFont/monoFont/drawBackdrop/drawFooter`, `margin`,
      `brand_layout`, semantic colors `accent/muted/axis/token_*`); light theme renders as before
- [x] Global theme switch: every deck defaults to `MongoDarkTheme`; `-Ptheme=light|deck` or
      `PROCESSCENE_THEME` to override, no deck file edits needed
- [x] `FundamentalsCene`: `GalaxyTitleSlide`, galaxy backdrop, `AllyzersSlide`, `VectorSearchSlide`
- [x] `Demo`: `InvertedIndexSlide`, `DocumentsSlide`, `DocumentAvatar` badges, `AboutProcessCene`, `LoveLuceneSlide`
- [x] Atlas decks (`SearchOffsitePresentation`, `RedMonkPresentation`, `ShowAndTellPresentation`):
      `TopDocsSlide` -> `AtlasTopDocsSlide`, `SplashSlide`, `BulletPointsSlide`, `FacetsSlide`,
      `QueryRunnerSlide`, `AnalysisSlide`, `TableOfContentsSlide`, `SimilaritySlide`, `QueryParsingSlide`
- [x] Atlas startup: 157 s -> 8 s (`MongoDBSearchAdapter` loads only `title` for the whole collection)
- [x] `PROCESSCENE_TOUR=<dir>` screenshot tour of every slide/variation/step for visual checks
- [x] Verified `AtlasDemo` unchanged and `bin/processcene` (`HackathonPresentation`) picks up the dark theme
- [ ] Solr slides: `SolrTaggerSlide`, `MongoDBSearchOnSolrTagger`, `SearchTeamSolr` (out of scope: need Solr)
- [ ] Analyzer-name bug: `InvertedIndexSlide` asks for `"Standard"`/`"English"`, which `LuceneAnalyzer`
      does not register (it has `lucene.keyword`/`lucene.standard`); breaks Inverted Index slides in
      `Demo` and `ShowAndTellPresentation`. Team item, not fixed on my branch.

## Log
### 2026-12-17
- Added a fourth slide, **Context for people and agents** (`PavelSlide.Kind.CONTEXT`): the `context/` tree, one
  owner per people file, and agents reading it first. (Diego introduced `context/` in PR #5; Pavel helped orchestrate it.)
- Filled in `pavel()` in `HackathonPresentation`: the placeholder is replaced by three animated `PavelSlide`s
  (new, `hackathon` package), each with steps 0-2 like Afi's Finesse: **Galaxy theme** (cards turn from the old
  light look to the dark theme, then flip to show `PROCESSCENE_THEME`), **`$search` query panel** (types itself
  out, colour-coded, focus glow, pin), **Export to HTML** (deck to recording to player + ZIP). They need no
  services; the live galaxy and Top Docs slides still follow with `MONGODB_URI`. Checked with
  `PROCESSCENE_TOUR` screenshots; fixed three overlaps found there.
### 2026-12-15
- Verified Cancel and Open in the native macOS folder picker with a two-slide deck. Cancel kept the
  current slide. Open produced the HTML player, frames and matching ZIP in the chosen folder.
  The Java 21 build and all eight existing tests passed. Launched `AtlasDemo` and confirmed that
  all four slides initialized against Atlas.
- Built **Export to HTML** (branch `html-export`, on top of Afi's `afi/settings-menu`, PR #9): an Esc menu
  item (and `PROCESSCENE_EXPORT=<dir>`) that records every slide/variation/step, with animations, into a
  self-contained HTML player plus a `.zip`, for sales/SAs without Java or a live backend. `core/HtmlExporter`
  + `resources/export/player.html`. `Demo`: 64 steps, about 1m40s, 11 MB zip.
- Closed PR #7 (superseded by Erik's 9305894).

### 2026-12-11
- Rollout marked complete. Opened PR #6 (`galaxy-theme-rollout` -> `Hackathon`); verified `AtlasDemo` and
  Erik's `bin/processcene` launcher on the branch.
- Restyled `TableOfContentsSlide`, `SimilaritySlide`, `QueryParsingSlide`; checked with a tour of
  `ShowAndTellPresentation`.
- Merged Erik's `Hackathon` updates (command-line launching) into `galaxy-theme-rollout`.
- Summary of the rollout recorded in `status.md` and `decisions.md`.

### 2026-12-10
- Merged the Atlas Galaxy deck (`AtlasDemo`, PR #4).
- Claimed the Galaxy theme rollout.
- Theme hooks + `FundamentalsCene` and `Demo` restyle, checked with screenshot tours.
- Global theme switch, Atlas deck restyle, Atlas startup fix (157 s -> 8 s).

## Open questions
- Who fixes the analyzer-name bug (Diego was reproducing it)?
