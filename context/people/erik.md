# Erik

**Current focus:** command-line launching of decks.

## Log
### 2026-12-10
- Started on command-line launching. Finding: command-line arguments never reach a deck.
  Gradle `run` sends none unless given `--args`; every deck's `main(String[] args)` ignores
  `args`; `ProcessCene.run(name)` calls `PApplet.main(new String[]{name})` with only the
  class name. Processing would put extra arguments in `PApplet.args`, but it sets that field
  *after* constructing the sketch and before `settings()`. The decks build their slides in
  the constructor, so they couldn't see arguments there even if they were passed through.
- Confirmed `sample_mflix` is available on the shared Atlas cluster (`confluent-go`).
  `movies` has the `default` search index (dynamic, `genres` stringFacet, `year` number);
  `embedded_movies`, `embedded_movies_256`, `embedded_movies_hf` and
  `haystack_embedded_movies` have vector indexes.
- Ran `AtlasDemo` against it with `ATLAS_URI` set: loaded all 21,646 movies, every
  `$search` slide query succeeded, no exceptions.
- Tried a local `mongodb/mongodb-atlas-local` container; the image pull failed and Docker
  Desktop stopped responding. Parked in favor of the Atlas cluster.
- Pulled the `context/` structure (PR #5).

## Open questions
