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
| Erik | _tbd_ |
| Diego | _tbd_ |
| Pavel | _tbd_ |

## Blockers
- Diego and Pavel have read-only access to the repo. Collaborator access requested in
  https://github.com/erikhatcher/ProcessCene/issues/3 (pending Erik).

## Next steps
- [ ] Find the cause of the `Demo` analyzer exception
- [ ] Agree who owns which ideas from the hackathon notes
- [ ] Get write access for Diego and Pavel
