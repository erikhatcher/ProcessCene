# Project

## Goal
SearchViz (hackathon team TM-106): modernize ProcessCene, an animated presentation
system built on Lucene and MongoDB Search that visualizes how search works
(inverted index, analysis, query parsing, relevancy).

## Sources
- Repo: https://github.com/erikhatcher/ProcessCene
- Hackathon notes (ideas list): https://docs.google.com/document/d/16RTUM8RIHKhWR8_7Ag7H_YXh75g3_bW-Ib8ET6nSZ_g
- Team tracker: https://docs.google.com/spreadsheets/d/1M3tHTDw5OAShtmf5YnR4MGHDZrG8zaAxe8fj9xa4KUQ
- Show and Tell demo video: https://drive.google.com/file/d/10WKoIM7r4bUw7hd27KCDm7nXdjTgDMkv/view
- Repo kickoff doc: `KICKOFF.md`

## Ideas (from the hackathon notes)
- Configurable key mappings; config-driven presentation mode
- Index options view (store, storedSource, indexOptions)
- Views for analysis, vectors, relevancy, similarity formulas, nested documents
- Address search visualization (document to Lucene index structures; matched clauses)
- Tight mongot integration
- Easy-run CLI: point at a MongoDB connection string, introspect, search, facet, visualize

## Run it
- Requires **JDK 21** (Gradle toolchain in `build.gradle`). On macOS with Homebrew:
  `brew install openjdk@21`, then
  `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew run`
- `Demo` (the default deck) is the smoke-test deck: no external services needed (its MongoDB and Solr
  slides appear only when those are available). It holds the slides of the old talks, now deleted.
- MongoDB slides need `export MONGODB_URI="mongodb+srv://..."` (sample movies data; `ATLAS_URI` still
  works as a fallback), or a local install via `bin/install mdb-community`.
- Solr slides need a reachable Solr: `bin/install solr` (and `bin/install solr.tagger` for the
  GeoNames tagger collection).

## Navigation keys
Space = next step/variation/slide. `\` next slide, `]` previous slide, `[` next step,
`'` previous step, `=` next variation, `-` previous variation, `1`-`9` jump to slide,
`f` toggle footer.

## Architecture
See `CLAUDE.md` at the repo root.
