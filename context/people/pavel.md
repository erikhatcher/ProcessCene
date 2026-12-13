# Pavel

**Status:** Galaxy theme rollout complete, PR #6 into `Hackathon` (Solr slides excluded).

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
- [x] Analyzer-name bug: `Demo` fixed by Erik (c59f3f2); the rest closed on `fix-analyzer-names`
      (`getAnalyzer()` accepts `Standard`/`English`/`lucene.english`, readable error otherwise)

## Log
### 2026-12-13
- Pulled `Hackathon` (64 commits). Closed the analyzer-name bug: `LuceneAnalyzer.getAnalyzer()` resolves
  `"Standard"`, `"English"`, `"lucene.english"` and throws "Unknown analyzer" otherwise; checked all four
  names on screen with a tour of a throwaway deck.
- Found: `ShowAndTellPresentation` (and any deck building a `MongoDBSearchAdapter` from env) crashes with an
  NPE in `createClient` when neither `MONGODB_URI` nor `ATLAS_URI` is set, instead of rendering an error.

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
- Should `MongoDBSearchAdapter` degrade to an error slide when the URI is missing/unreachable (it rethrows today)?
