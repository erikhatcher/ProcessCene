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
- Next: the other decks (`Demo`, `SearchOffsitePresentation`, `ShowAndTell`, `RedMonk`) and their slides
  (`TopDocsSlide`, `AnalysisSlide`, `InvertedIndexSlide`, `SimilaritySlide`, `SplashSlide`, `BulletPointsSlide`, TOC).

## Open questions
- Which decks are in scope first (`FundamentalsCene`, `Demo`, `SearchOffsitePresentation`)?
