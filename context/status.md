# Status

_Last updated: 2026-12-10_

## Current state
- App builds and runs on JDK 21 with `FundamentalsCene` (clean, no exceptions).
- Default `Demo` deck throws `IndexOutOfBoundsException` (index -1, length 3) from
  `LuceneAnalyzer.getAnalyzer` (line 286), called by `InvertedIndexSlide.draw` (line 58).
  Not caused by the Java version (reproduced on JDK 21 and 25). See `notes/demo-analyzer-bug.md`.

## Who is doing what
| Person | Focus |
|---|---|
| Erik | Command-line launching of decks; now passing a MongoDB URI on the command line (instead of only `ATLAS_URI`) |
| Diego | _tbd_ |
| Pavel | Galaxy theme rollout: apply the Atlas Galaxy look (`MongoDarkTheme`, fonts, Galaxy backdrop) across all other decks/slides, guided by the MongoDB deck skill |
| Afi | _tbd_  |

## Blockers
- None. Everyone on the team now has write access to the repo (issue #3 resolved).

## Next steps
- [ ] Find the cause of the `Demo` analyzer exception
- [ ] Agree who owns which ideas from the hackathon notes
- [x] Get write access for Diego and Pavel
- [x] Confirm Afi has write access and is set up (JDK 21, runs `FundamentalsCene`)
