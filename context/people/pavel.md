# Pavel

**Current focus:** Galaxy theme rollout. Use the Atlas Galaxy theme (`MongoDarkTheme`, brand fonts,
`Galaxy` backdrop) and the MongoDB deck skill to restyle all the other slides so the whole
deck set looks consistent and good.

## Log
### 2026-12-10
- Merged the Atlas Galaxy deck (`AtlasDemo`, PR #4): galaxy title, live `$search` top-docs slide,
  `MongoDarkTheme`, `PROCESSCENE_SHOTS` screenshot mode, MongoDB 9.0 explain fix.
- Claimed the Galaxy theme rollout (this entry).
- Branch `galaxy-theme-rollout`: theme hooks in core (`Theme.header/bodyFont/monoFont/drawBackdrop/drawFooter`,
  semantic colors `accent/muted/axis/token_*`); defaults keep the light decks unchanged.
  `FundamentalsCene` now uses `MongoDarkTheme` with a faint galaxy backdrop, a new `GalaxyTitleSlide`,
  and restyled `AllyzersSlide` (token pills, wrapping, "N not shown") and `VectorSearchSlide`
  (step narrative, KNN results table, branded plot). Checked every slide/step via `PROCESSCENE_TOUR`.
- `Demo` on `MongoDarkTheme`: branded `InvertedIndexSlide` (doc cards + term/df/postings table),
  `DocumentsSlide` (header + titles), `AboutProcessCene`, `DocumentAvatar` badges, theme-colored heart.
  Light theme re-checked: renders as before.
- Found the `Demo` crash cause (not fixed on my branch): `InvertedIndexSlide` defaults to analyzer
  `"Standard"`, but `LuceneAnalyzer` registers `lucene.keyword` / `lucene.standard`, so `indexOf` is -1.
- Global theme switch: `ProcessCene` now defaults every deck to `MongoDarkTheme`; `-Ptheme=light` (or
  `PROCESSCENE_THEME=light`) restores the classic look, `-Ptheme=deck` keeps each deck's own `setTheme`.
- Atlas decks restyled (SearchOffsite, RedMonk checked on screen): `TopDocsSlide` delegates to
  `AtlasTopDocsSlide` under the dark theme; branded `SplashSlide`, `BulletPointsSlide`, `FacetsSlide`,
  `QueryRunnerSlide`, `AnalysisSlide`. Slides can opt out of the theme footer via `drawsOwnFooter()`.
- Slow startup fixed: `MongoDBSearchAdapter` loaded whole movie documents for all 21k docs (157 s over the
  network); it now projects only `title` (8 s).
- Still open: `TableOfContentsSlide`, `SimilaritySlide`, `QueryParsingSlide`, `SolrTaggerSlide`,
  `MongoDBSearchOnSolrTagger` (not restyled); the `"Standard"`/`"English"` analyzer-name bug also hits
  `ShowAndTellPresentation`'s two Inverted Index slides.
- Old note, superseded: Atlas/Solr decks (`SearchOffsitePresentation`, `ShowAndTell`, `RedMonk`, `SearchTeamSolr`) and their
  slides (`TopDocsSlide`, `AnalysisSlide`, `SimilaritySlide`, `SplashSlide`, `BulletPointsSlide`, TOC). Need ATLAS_URI.

## Open questions
- Which decks are in scope first (`FundamentalsCene`, `Demo`, `SearchOffsitePresentation`)?
