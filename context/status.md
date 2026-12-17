# Status

_Last updated: 2026-12-17_

## Current state
- App builds and runs on JDK 21. `Demo` (the default deck) is the no-services smoke test: clean, no
  exceptions. It is now the one home deck for the keeper slides (see Deck consolidation below).
- The default `Demo` deck runs cleanly again. Its `IndexOutOfBoundsException` (index -1) came from
  `InvertedIndexSlide` defaulting to analyzer name `"Standard"`, which `LuceneAnalyzer` doesn't have
  (it has `lucene.keyword`, `lucene.standard`, `StandardNGram`); the default is now
  `"lucene.standard"` (c59f3f2). Background in `notes/demo-analyzer-bug.md`.

## The team talk: `HackathonPresentation` (Erik, 2026-12-17)
- `bin/processcene hackathon` is the 10-minute talk: title, agenda, then five sections, each its own method
  (`intro`, `pavel`, `diego`, `afi`, `outro`) so everyone edits only theirs. Keys `i` `p` `d` `a` `o` jump
  to the sections. Each section opens with a `SectionSplashSlide`. **Every section is filled in.** MongoDB slides appear only
  with `MONGODB_URI` set, so the deck runs anywhere.
- **Still long for the slot:** the latest preflight (10:08) is 110 steps (spacebar presses) for 10 minutes:
  intro 46 (42 before Show me the code; was 52), Pavel 21, Afi 18, outro 19, Diego 4, title and agenda 2. Erik is still cutting the intro
  toward ~20; each section can check its own count in the export log (one line per step).
- **Fallback ready:** `context/notes/export/2026-12-17_10-08-21` has the HTML player (step through it with the
  spacebar if a live demo fails), a zip (80 MB) and an mp4 (47 MB, 5:26) to share afterwards.
- Intro (Erik) is done: the splash, `LoveLuceneSlide`, then three retro slides in the original white look from before Hackathon week: Top Docs
  "purple rain" (all the movies fall Matrix-style, matches fly into a ranked list; hover a result's icon for
  its explain; needs `MONGODB_URI`), Vectors (Euclidean and cosine each pick a different document; one press each), and the
  every-analyzer "Analysis Overview". Then the new animated
  `AboutProcessCeneSlide` (the Processing logo draws itself, the Lucene logo assembles from particles; move the
  mouse through it, the particles scatter and spring back), **"Show me the code"** (the whole source of the smallest
  deck, `example/HelloPresentation` and `MySlide`, then that deck's slides run live: try `bin/processcene hello
  "purple rain" "Word!"`), the team, the mission, and live demos: Lucene analysis, an inverted index of four "search" titles twice
  (`lucene.standard`, then `lucene.english` to show stemming), Similarity, Field Storage, Vector search (the
  retro vectors in the dark theme), and with `MONGODB_URI` movie facets (`text` over cast, title and plot) and
  compound vs. autocomplete typing. The analysis text is the first command-line argument, else "purple rain".
- New for any deck: wrap a slide in `new RetroSlide(...)` (in `core`) to show it in the original theme.
  `VectorSearchSlide.finalOnly()` shows each similarity as one finished picture instead of a build-up.
- Getting ProcessCene to others with fewer prerequisites (release zip, JBang, Docker, Codespaces):
  `context/notes/install-ideas.md`. Comments welcome; Diego, the Docker and Codespaces ideas build on yours.
- Afi: One canvas now has 2 presses, not 3; its closing line was removed earlier, but the step count wasn't
  (`FinesseSlide.getNumberOfSteps()`). If the line comes back, set it back to 2.
- `HackathonPresentation` and the hackathon-only slides now live in `org.processcene.hackathon`.
- Afi's Finesse is done (PRs #14 and #17, merged): six `FinesseSlide`s (before/after, fullscreen on any
  screen, key bindings rebound live, the full key list from the live key map, one canvas scaled to any window,
  and a cue card of the four keys pressed in the live demo).
- Outro (Erik): the live setup overview, **Solr started live** (the Apache Solr setup slide: Enter starts it),
  the Solr Tagger on geonames (tags once Solr is up; `r` tags again), MongoDB Search index options (three
  mdb.link/typeset playgrounds and their summary, static), "What we built" (four cards, who built what), this week's commits by person (`BranchStatsSlide`, read
  from git at startup, so `git pull` first: 173 commits, 12 merged PRs so far), **"And so much more"** (a
  word cloud of 36 more things the branch did, in each builder's color, around a glowing MongoDB leaf; hover a
  pill to stop it and see who built it), Diego's "What we learned building with Claude", and Thank you. Before presenting: `docker stop solr` (stop, not `rm`: the container keeps geonames).
- Pavel's section is done (PR #15, merged 2026-12-17): the live movies galaxy and Top Docs (with
  `MONGODB_URI`), then four animated `PavelSlide`s (Galaxy theme, the `$search` query panel, Export to HTML,
  the shared `context/` structure). Review nits are on the PR.
- Diego's section is done (PR #16, merged 2026-12-17): "Run it all in Docker" (the compose stack and how the
  window reaches a browser). His learnings slide moved to the outro.
- **Presentation timer** (every deck): elapsed time in the footer's lower-left. It starts on your first move
  forward, so time on the title slide doesn't count, and blinks 4 times just after each full minute. `T`
  (Shift+t) resets it to 0:00; `f` hides it with the footer. Rebind under Esc → Key bindings.
- Faster start: the as-you-type slide and the retro Top Docs run their queries in the background, so the
  deck opens about 3–4 s sooner with `MONGODB_URI`.
- Rehearse: `bin/processcene hackathon "purple rain"` (any text works; it feeds analysis and as-you-type).
- **`bin/hackathon preflight`**: starts Solr (and waits for geonames), exports the whole talk to HTML plus a
  movie of the same frames (`<timestamp>/`, `.zip`, `.mp4`) into `context/notes/export/` (git-ignored), then
  stops Solr, ready to start live. About 4 minutes; leave the keyboard alone while it runs (Esc cancels).
  Share the mp4 (~37 MB) rather than the zip (~80 MB).
- Exports are faster: a step ends after at most 4 s (was 7), and small blinking or pulsing no longer keeps a
  static step waiting. The log says why each step ended and lists the slowest.

## Fixed today (2026-12-16)
- A slide that crashes mid-draw no longer takes down every slide after it (Afi, PR #14). This is what
  happened with MongoDB unreachable.
- Demo's Vectors slide no longer crashes after `bin/install mongot`: only the mongot decks get mongot.jar
  now (Erik).
- README is a short HOWTO: run, add services, pick a deck, present, share, make your own deck (Erik).
- The light theme (`PROCESSCENE_THEME=light`) no longer crashes four slides with a `ClassCastException`
  (issue #13, quick fix; the issue stays open for the proper fix in `Theme`). The light theme still looks
  rough (fonts, contrast); tabled until after the talk (Erik).

## Setup works with the devcontainer too (Erik, 2026-12-16)
- `bin/processcene setup` checks the services themselves, so it reports correctly with `bin/install`'s
  containers, Diego's devcontainer stack on the host, or inside its app container (through `MONGODB_URI` and
  `SOLR_URL`). The GeoNames check works on standalone Solr cores and SolrCloud. When the stack provides a
  service, Enter shows its `docker compose` command instead of running `bin/install` on top of it.
- Next (TODO, with Diego): make `.devcontainer/docker-compose.yml` the one definition of the services and
  `bin/install` a wrapper around it.

## Deck consolidation (Erik, 2026-12-14)
- Old talks deleted: `SearchOffsitePresentation`, `RedMonkPresentation`, `Season1`/`S1E2`, the workshop
  `Demos`, and now `FundamentalsCene` and `ShowAndTellPresentation`. Their slides live in `Demo`
  (Lucene, ShowAndTell's) and `HackathonPresentation` (MongoDB facets, Query Runner).
- `Demo` adds its MongoDB slides only when `MONGODB_URI` is set, its Solr slides only when Solr answers
  on localhost:8983, so it still runs with no services. Near-duplicate slides sit together under
  `DUP-ISH` comments, for Erik to de-dupe by hand.
- `InvertedIndexSlide` offers `lucene.english` (stemming) via `LuceneAnalyzer.addAnalyzer`, without
  adding it to every deck that loops over the shared analyzers.

## `$search` query panel (AtlasTopDocsSlide, Pavel, 2026-12-14)
- mongosh-style, colour-coded query; hover to focus (bold, enlarged, glow), click or `q` to pin.
  Applies to every deck using `AtlasTopDocsSlide`/`TopDocsSlide` (`AtlasDemo`, `RedMonkPresentation`, ...).

## Galaxy theme rollout: complete (PR #6 into `Hackathon`, Pavel)
What changed:
- Every deck now defaults to the dark Atlas Galaxy theme (`MongoDarkTheme`). Choose with
  `./gradlew run -Ptheme=dark|light|deck` or `PROCESSCENE_THEME`; `light` is the old look, `deck` keeps each
  deck's own `setTheme`. No deck file needed editing.
- Theme hooks in `Theme` (`header`, `bodyFont`/`monoFont`, `drawBackdrop`, `drawFooter`, `margin`,
  `brand_layout`) plus semantic colors (`accent`, `muted`, `axis`, `token_*`). Slides branch on
  `p.theme.brand_layout`, so the light theme renders as before.
- Restyled: `AllyzersSlide`, `VectorSearchSlide`, `InvertedIndexSlide`, `DocumentsSlide`, `DocumentAvatar`
  (badges), `AboutProcessCeneSlide`, `LoveLuceneSlide`, `SplashSlide`, `BulletPointsSlide`, `FacetsSlide`,
  `QueryRunnerSlide`, `AnalysisSlide`, `TableOfContentsSlide`, `SimilaritySlide`, `QueryParsingSlide`;
  `TopDocsSlide` delegates to `AtlasTopDocsSlide`; new `GalaxyTitleSlide`.
- Checked on screen: `FundamentalsCene`, `Demo`, `SearchOffsitePresentation`, `RedMonkPresentation`,
  `ShowAndTellPresentation`, `AtlasDemo`, and `HackathonPresentation` via `bin/processcene`
  (use `PROCESSCENE_THEME=light` there; `-Ptheme` only applies to `./gradlew run`).
- `MongoDBSearchAdapter` startup loads only `title` for the whole collection: 157 s down to 8 s.
- Visual check without a clicker: `PROCESSCENE_EXPORT=<dir>` records every slide/variation/step (`<dir>/frames/`, a
  still per step) and exits; with ffmpeg, `bin/processcene` also makes `<dir>.mp4`. (Tour mode, `PROCESSCENE_TOUR`,
  and capture mode, `PROCESSCENE_CAPTURE`, were removed on 2026-12-17.)
- Out of scope (need a running Solr): `SolrTaggerSlide`, `MongoDBSearchOnSolrTagger`, `SearchTeamSolr`.
  A local Solr is now one command away: `bin/install solr` (see Erik's log for loading `movies`).
- `AnalysisSlide` and `SearchTeamSolr` are deleted (2026-12-12); `ShowAndTellPresentation` and
  `FundamentalsCene` (2026-12-14), after their slides moved into `Demo`.

## Screen resolution and fullscreen (Afi, 2026-12-16, PR into `Hackathon`)
- The window opens as large as the screen allows and can be resized. `F` (Shift+f) or `F11` toggles
  fullscreen; on macOS it is native fullscreen and needs the `--add-exports` flag in `build.gradle`
  and `bin/processcene`.
- Slides are scaled to fit, with bars above and below (or at the sides) on a different shape. The title-slide
  grid fills the bars. In fullscreen there is a line of space above the slides and the footer sits five lines
  below them (`TOP_LINES`, `FOOTER_LINES` in `ProcessCene`); the slides shrink up to 8% to make room.
- `PROCESSCENE_SHOT_SIZE=WxH` opens the window at that size, for screenshots of other shapes.
- Not done: true responsive layouts (no bars).

## Key bindings menu (Afi, 2026-12-15, PR into `Hackathon`)
- Esc (or `?`) opens a menu over any deck; "Key bindings" lets you change which keys move slides,
  steps and variations. Saved to `~/.processcene/keys.properties`. Esc no longer quits; use the menu's Quit.
- New defaults: arrows and Page Up/Down move through the deck; `>` `<` (also `.` `,`) move between steps.
- `t` now jumps to the table of contents wherever the deck puts it (it assumed slide 1).
- `PROCESSCENE_MENU_SHOT=<file.png>` saves a screenshot of the settings screen (add
  `PROCESSCENE_MENU_SHOT_SCREEN=menu` for the top-level menu).
- Not yet tried: Page Up/Down and Home/End on a real clicker.

## HTML export (Pavel, 2026-12-15)
- Choose **Export to HTML** in the Esc menu, then select a destination folder. On macOS this opens
  the Finder picker. The player folder (`<Deck>-<timestamp>/`) and its ZIP appear together in the
  selected folder. Cancel returns to the menu before recording starts.
- For unattended exports, `PROCESSCENE_EXPORT=<dir>` writes the player to `<dir>` and the ZIP next to it.
  Both modes capture each step's animation and a settled still, including the results of live queries.
  The exported page runs offline and supports keyboard navigation, a slide list, full screen and autoplay.
- Not captured: hover-only states (the mouse is parked off-screen) and anything a viewer would type.

## Who is doing what
| Person | Focus |
|---|---|
| Erik | The team talk (`HackathonPresentation`): cutting it to fit 10 minutes; the presentation timer; `bin/hackathon preflight`; the export now makes the movie (tour/capture retired); merged PRs #15, #16, #17 |
| Diego | Diego's Demo section of the talk: merged (PR #16); earlier, the devcontainer stack (PR #12) |
| Pavel | Pavel's Preso section of the talk: merged (PR #15); earlier, HTML export ([PR #10](https://github.com/erikhatcher/ProcessCene/pull/10)) |
| Afi | Afi's Finesse section of the talk: merged (PRs #14, #17); earlier, fullscreen (PR #11) |

## Blockers
- None. Everyone on the team now has write access to the repo (issue #3 resolved).

## Next steps
- [x] Find the cause of the `Demo` analyzer exception (fixed in c59f3f2)
- [ ] Agree who owns which ideas from the hackathon notes
- [x] Get write access for Diego and Pavel
- [x] Confirm Afi has write access and is set up (JDK 21, runs `FundamentalsCene`)
