# Status

_Last updated: 2026-12-11_

## Current state
- App builds and runs on JDK 21 with `FundamentalsCene` (clean, no exceptions).
- Default `Demo` deck throws `IndexOutOfBoundsException` (index -1, length 3) from
  `LuceneAnalyzer.getAnalyzer` (line 286), called by `InvertedIndexSlide.draw` (line 58).
  Not caused by the Java version (reproduced on JDK 21 and 25). See `notes/demo-analyzer-bug.md`.

## Galaxy theme rollout: complete (PR #6 into `Hackathon`, Pavel)
What changed:
- Every deck now defaults to the dark Atlas Galaxy theme (`MongoDarkTheme`). Choose with
  `./gradlew run -Ptheme=dark|light|deck` or `PROCESSCENE_THEME`; `light` is the old look, `deck` keeps each
  deck's own `setTheme`. No deck file needed editing.
- Theme hooks in `Theme` (`header`, `bodyFont`/`monoFont`, `drawBackdrop`, `drawFooter`, `margin`,
  `brand_layout`) plus semantic colors (`accent`, `muted`, `axis`, `token_*`). Slides branch on
  `p.theme.brand_layout`, so the light theme renders as before.
- Restyled: `AllyzersSlide`, `VectorSearchSlide`, `InvertedIndexSlide`, `DocumentsSlide`, `DocumentAvatar`
  (badges), `AboutProcessCene`, `LoveLuceneSlide`, `SplashSlide`, `BulletPointsSlide`, `FacetsSlide`,
  `QueryRunnerSlide`, `AnalysisSlide`, `TableOfContentsSlide`, `SimilaritySlide`, `QueryParsingSlide`;
  `TopDocsSlide` delegates to `AtlasTopDocsSlide`; new `GalaxyTitleSlide`.
- Checked on screen: `FundamentalsCene`, `Demo`, `SearchOffsitePresentation`, `RedMonkPresentation`,
  `ShowAndTellPresentation`, `AtlasDemo`, and `HackathonPresentation` via `bin/processcene`
  (use `PROCESSCENE_THEME=light` there; `-Ptheme` only applies to `./gradlew run`).
- `MongoDBSearchAdapter` startup loads only `title` for the whole collection: 157 s down to 8 s.
- `PROCESSCENE_TOUR=<dir>` saves a PNG of every slide/variation/step and exits (visual check without a clicker).
- Out of scope (need a running Solr): `SolrTaggerSlide`, `MongoDBSearchOnSolrTagger`, `SearchTeamSolr`.
  A local Solr is now one command away: `bin/install solr` (see Erik's log for loading `movies`).
- Known: `ShowAndTellPresentation` has two Inverted Index slides asking for analyzers `"Standard"` and
  `"English"`, which do not exist (same bug as `Demo`; see `notes/demo-analyzer-bug.md`).

## Who is doing what
| Person | Focus |
|---|---|
| Erik | Local installs (`bin/install mdb-community`, `bin/install solr`) and overview decks (`bin/processcene mdb`, `bin/processcene solr`) |
| Diego | _tbd_ |
| Pavel | Galaxy theme rollout: done (PR #6); Solr slides left out (need Solr) |
| Afi | _tbd_  |

## Blockers
- None. Everyone on the team now has write access to the repo (issue #3 resolved).

## Next steps
- [ ] Find the cause of the `Demo` analyzer exception
- [ ] Agree who owns which ideas from the hackathon notes
- [x] Get write access for Diego and Pavel
- [x] Confirm Afi has write access and is set up (JDK 21, runs `FundamentalsCene`)
