# Diego

**Current focus:** Diego's section of the hackathon talk (branch `diego-preso`); before that:  Docker/Compose devcontainer to run ProcessCene with MongoDB Search and Solr. Built and tested; `docker compose up` loads the sample data into Mongo and Solr by itself.

## Log
### 2026-12-17: Diego's section of the talk
- Branch `diego-preso`, from `origin/Hackathon`, following Pavel's PR #15: new `hackathon/DiegoSlide` with two animated
  slides (steps 0-2 each), wired into `HackathonPresentation.diego()` after the section splash (key `d` jumps there).
  - **Run it all in Docker** (`Kind.DOCKER`): the compose stack as a diagram (app, mongod, mongot, solr, and the
    one-shot loaders mongo-init, sample-data, solr-init) and, inside the app container, the display pipeline:
    ProcessCene draws with JOGL on Xvfb (virtual X11 screen), x11vnc shares it over VNC (:5900), noVNC/websockify turns
    that into a web page (:6080) that the browser shows. Step 0 the whole stack, step 1 the display pipeline lit up
    with pixels going out and keys coming back, step 2 the data loaders.
  - **What we learned building with Claude** (`Kind.LEARNINGS`): three columns (great at / do it yourself / habits),
    each point tagged with its source. Points tagged Erik, Pavel, Diego and "the team" come from the hackathon notes
    doc's Learnings and Direction sections; the ones tagged "this build" are from building the devcontainer (they
    are mine, not from the doc), so check them before presenting.
- Self-contained: no MongoDB, Solr or Docker needed to show them. Compiled and toured in the container
  (`bin/processcene hackathon`): 0 exceptions; fixed clipped box text found in the screenshots.
- Not done: tried on a real clicker or fullscreen on a projector; the light theme (uses theme colours, but only the
  dark theme was looked at). Not committed yet.

### 2026-12-16: committed, merged `Hackathon`
- Four commits on `container` (Solr URL via `SOLR_URL`; devcontainer with data loaders; HOWTO-RUN.md and README quick
  start; this log). Author only me, no co-author trailer. Not pushed yet.
- Merged `Hackathon` into `container`: one conflict, in `context/decisions.md`, because both branches added a new entry at
  the top of the newest-first log. Kept both sides (2026-12-16 font, 2026-12-15 mongot, then my devcontainer entry).
  Everything else merged cleanly; `build.gradle`'s new mongot block only applies when `.install/mongot/mongot.jar` exists,
  so it doesn't touch the container build. After the merge: `./gradlew build` OK and the `Demo` tour in the container has 86
  PNGs, 0 exceptions.
- `SetupDeck` (new on `Hackathon`) hardcoded `http://localhost:8983/solr`; it now uses `SolrConfig` like the rest. In the
  container its Solr row shows READY at `http://solr:8983/solr`.
- Still wrong in the `setup` deck when run inside the container (not fixed, not ours to decide): the "Solr Tagger: GeoNames"
  row says "not answering" even though the core exists, because it asks the collections API (SolrCloud) and the container's
  Solr is standalone; "Docker: not answering" and the MongoDB Community row are about `bin/install`, which needs the Docker
  CLI that isn't inside the container.

### 2026-12-15 (late night): run instructions written
- New `HOWTO-RUN.md` (requirements, clone, start, open the window, other decks, day-to-day commands, VS Code, troubleshooting)
  and a "Quick start with Docker" section at the top of the README's "Launching ProcessCene", linking to it.
- Numbers in it are measured here: the four long-running containers use about 3 GB of RAM idle; images about 3.7 GB,
  volumes about 1.1 GB, cached download about 450 MB. First `bin/processcene` run in the container compiles from
  scratch and starts in about 74 s.
- Ran every deck command listed in the guide in the container (`Demo`, `search`, `solr ...`, `hackathon ...`, `lucene ...`):
  all start with 0 exceptions. The two spot-check commands (Mongo 21349, Solr numFound 21349) work.
- Fixed the README's Java statement: it said "recent Java, tested on 17", but the Gradle toolchain pins Java 21.
- Not tested: the VS Code "Reopen in Container" route, Linux and Intel hosts, the browser keyboard/clicker behaviour, and
  the "native app against the container's databases" option (marked untested in the guide).
- The clone steps no longer mention the `container` branch (removed 2026-12-16, since this will be merged into `main`;
  also from the README quick start). Until it is merged, a fresh clone of `main` won't have `.devcontainer/`, so the
  guide only works once the branch is merged.

### 2026-12-15 (night): all data loads automatically on `up`, Mongo and Solr
- Asked for both databases to load by themselves; `docker compose up` (or opening the devcontainer) now does it. Two
  one-shot services, both safe to re-run and quick when there is nothing to do:
  - `sample-data` (`load-sample-data.sh`, in the `mongod` image): waits for `mongo-init` and a healthy `mongot`, then
    (1) downloads MongoDB's official `sampledata.archive` (398 MB, cached in git-ignored `.devcontainer/sample-data/`) and
    `mongorestore`s only `sample_mflix`, skipped if `movies` already has documents (`FORCE=1` drops and reloads);
    (2) creates the `default` and `movies_index` search indexes and waits until they answer `$search`;
    (3) exports the movies as Solr JSON (`export-movies-for-solr.js` -> `movies-solr.json`, 21,349 docs, fields
    `title_txt`, `cast_ss`/`cast_txt`, `genres_ss`, `year_i`, ... as `SolrAdapter` expects; `year` keeps the first four
    digits, which fixes the "1981è" problem noted in `offsite_setup.sh`);
    (4) downloads GeoNames `cities1000` (CC BY 4.0, with an `ATTRIBUTION.txt`) for the geonames tagger.
  - `solr-init` (`solr-init.sh`, in the `solr` image): waits for a healthy Solr and for `sample-data`, then loads the three
    cores. `movies` from the export; `tagger` from `src/main/solr/{cast,genres,titles}-tagger.json` with the schema and `/tag`
    handler from `tagger_setup.sh`; `geonames` from the GeoNames file (schema from `geonames_setup.sh`). Each is skipped if
    it already has documents.
  - The `solr` service creates the three empty cores at startup with the image's `precreate-core` (the cores API can't
    see the `_default` configset from another container; my first attempt used it, got a 400 and left a stale `movies`
    directory in my test volume, which a fresh volume doesn't have).
  - Added healthchecks to `mongot` (match `"status":"SERVING"`, since `NOT_SERVING` contains `SERVING`) and `solr`.
  - `app` deliberately does not wait for the loaders, so the devcontainer opens at once. A deck started before they
    finish shows empty Mongo/Solr slides; restart the deck. Follow progress with
    `docker compose -f .devcontainer/docker-compose.yml logs -f sample-data solr-init`.
- Tested from a clean slate (`down -v`, then `up -d --build`; the 400 MB archive and GeoNames were already cached, so the
  download paths were run earlier, not in this final run): everything done in about 35 s. Counts: Mongo `movies` 21,349;
  Solr `movies` 21,349, `tagger` 63,816, `geonames` 172,415. A second `up` skips every step.
- Checked on the data: tagging "Drama movies with Keanu Reeves" finds the genre and the cast member; "Hello from
  Charlottesville!" finds Charlottesville, US; edismax "purple rain" puts "Purple Rain" first. `Demo` tour (now with its
  Solr slides): 86 PNGs, 0 exceptions, 0 slide errors; `bin/processcene solr http://solr:8983/solr movies genres_ss`: 12
  PNGs, 0 exceptions; looked at the Solr facet slide and the "Solr Tagger on Movies" slide, both right.
- Not covered: `entities_index` (made by `bin/processcene setup entities`), the `fully_dynamic` index mentioned in the
  `bin/processcene` help (definition unknown), and the `stc` Solr core that `SolrAnalyzer` calls (nothing uses it).
- If you're offline on the first start, `sample-data` fails and `solr-init` then doesn't run, so Solr stays empty too,
  even the tagger data that is in the repo.
- Everything else in this file that says Solr is empty or the data is opt-in is out of date; this entry wins.

### 2026-12-15 (evening): tested, works
- Pinned the images to the versions in use: `eclipse-temurin:21.0.13.1_2-jdk-noble`, `mongodb-community-server:9.0.4-ubuntu2204`
  (`mongod` and `mongo-init`), `mongodb-community-search:0.60.1`, `solr:9.11.0`. Recreated the stack on them: mongot
  `SERVING`, `$search` returns a hit, Solr health 200. Tags, not digests, so a registry rebuild of a tag can still change
  the bytes (the `mongod` tag already differs by image ID from the `latest` I tested with; same 9.0.4 / Ubuntu 22.04).- Ran the stack with `docker compose -f .devcontainer/docker-compose.yml up -d --build`. All services up; mongot health
  `SERVING`; a `$search` on a throwaway collection returned scored results through mongod -> mongot.
- Two fixes found by testing: mongot 0.60.1 rejects the docs page's config (flat `username`/`passwordFile`/`tls: false`,
  no `scramAuth`/`replicationReader`; copied the schema from the image's own `config.default.yml`), and it refuses a
  password file others can read, so its entrypoint copies the secret to a 0400 file first.
- `./gradlew build` succeeds on JDK 21 in the container (so `SolrConfig` compiles). `Demo` runs there: it sees Mongo and
  Solr, and `PROCESSCENE_TOUR` saved 83 PNGs, checked one: renders on the noVNC desktop (software GL).
- Still open: not tested: opening the devcontainer from VS Code, fullscreen/clicker keys in the browser, a native browser
  look at :6080.
- **Sample data, first version (superseded by the "all data loads on `up`" entry above):** it was a separate opt-in
  `sample-data` service. Kept here for what it found. `mongorestore`, not `mongoimport`, because the dataset is an archive.
  It creates two search indexes on `movies`: `default` (dynamic) and `movies_index` (dynamic plus `genres` stringFacet
  and `year` numberFacet, which `HackathonPresentation`'s facet slide uses).
  Checked: 21,349 movies, both indexes answer `$search`, the facet query returns year and genre buckets, and the `Demo`
  tour now has 0 exceptions (the `Galaxy.twinkle` "bound must be positive" errors were from the empty collection and are
  gone, no code change). Top Docs slides render real ranked results.
- Bug found in my own script: community mongot doesn't report `status`/`queryable` in `getSearchIndexes()`, so waiting on
  those spun for the full 10 min timeout; the script now waits by running a real `$search` against each index.
  Not covered: `entities_index` (made by `bin/processcene setup entities`) and the `fully_dynamic` index mentioned in the
  `bin/processcene` help; I don't know its definition.

### 2026-12-15 (later): implemented (superseded by the evening entry above, which tested it)
- Wrote `.devcontainer/`: `devcontainer.json`, `docker-compose.yml`, `Dockerfile`, `entrypoint.sh`, `mongod.conf`,
  `mongot.conf`, `mongot_password` (dev-only throwaway), `mongo-init.sh` (rs.initiate + mongot user).
- Code: new `solr/SolrConfig` reads `SOLR_URL` (default `http://localhost:8983`); used by `Demo.solrAnswers`,
  `SolrTagger`, `SolrAnalyzer`.
- Used the recommended options (noVNC, own entrypoint) without waiting for answers; both are still open to change.
  `mongod`/`mongot` config came from the MongoDB docs (Docker install page); the docs give no `rs.initiate` or user
  setup, so `mongo-init.sh` is mine. (The mongot config needed fixing once tested, see above.)
- Known gaps (at that point; Mongo sample data was added in the evening): no `sample_mflix` data and no search indexes are created (docs' quickstart uses the
  `mongodb/mongodb-atlas-local` image, which can load sample data; a possible swap). Solr gets an empty `movies` core.
  Started on `:latest` image tags; pinned later (see the evening entry). Docs say MongoDB 8.3+ is required for Search.

### 2026-12-15 (first thing): the proposal, as written before building
Kept for the reasoning. Where the build differs, a "Built:" note says how.
- Asked for a Docker container setup: Java 21, MongoDB Community with MongoDB Search, and Solr for the search
  examples; the container reads the code from this repo and runs the Java desktop-UI app.
- **Proposed layout: four services, not one container**

  | Service | Image | Role |
  |---|---|---|
  | `app` | Built from a `Dockerfile` (Temurin JDK 21 plus X/GL libraries) | Runs ProcessCene |
  | `mongod` | `mongodb/mongodb-community-server` | MongoDB Community, as a single-node replica set |
  | `mongot` | `mongodb/mongodb-community-search` | The Search engine (`$search`, `$vectorSearch`). It needs the replica set and a shared keyfile/password with `mongod`. |
  | `solr` | `solr:9` | Solr for the Solr slides, with a one-shot init job that runs `src/main/solr/*_setup.sh` |

  - Built: five containers. A one-shot `mongo-init` does `rs.initiate` and creates the mongot user (password from a Compose
    secret, no keyfile; mongod runs without auth). Solr: no job runs the `*_setup.sh` scripts; see the "night" entry for the
    `solr-init` loader that replaced the idea.
  - Why not one container: Mongo and Solr inside the Java container fights one-process-per-container and bloats the image.
  - App config: `MONGODB_URI=mongodb://mongod:27017/?directConnection=true`, Solr at `http://solr:8983`. `Demo` checks
    `localhost:8983`, so that URL needs to become configurable (small code change).
  - Image tags and the `mongot` config format are unverified; check the current docs before writing them.
    Built: the docs page's mongot config was wrong for mongot 0.60.1; the image's own `config.default.yml` is the reference.
- **Reading the code:** bind-mount the repo at `/workspace`; keep the Gradle cache and `build/` in named volumes so Linux
  builds don't clobber the macOS `build/`. Edit on the Mac, run `./gradlew run` or `bin/processcene` in the container.
- **Desktop UI (the hard part):** Processing/JOGL (OpenGL) window, and Docker on macOS has no display or GPU.
  1. noVNC (recommended): Xvfb + small window manager + x11vnc + noVNC, Mesa software rendering (llvmpipe), open
     `http://localhost:6080`. No host setup, same on any machine. Costs: software rendering (probably fine at 20fps),
     browser tab instead of a native window; fullscreen and clicker keys go through the browser, so key bindings need a test.
  2. XQuartz X11 forwarding: native window, but needs XQuartz, GLX over the network is flaky with JOGL, Retina scaling is awkward.
  - Keep `./gradlew run` working natively; the container is for the all-in-one setup, not a replacement.
- **Also as a devcontainer (added later the same day):** yes, it fits well. The devcontainer is a thin layer over the same
  Compose file, so there is one definition of the stack, not two.
  - `.devcontainer/devcontainer.json` uses `dockerComposeFile: docker-compose.yml` (same folder), `service: app`,
    `workspaceFolder: /workspace`, and `runServices` for `app`, `mongod`, `mongo-init`, `mongot`, `sample-data`, `solr`, `solr-init`.
  - Opening the folder in VS Code (or Cursor, or JetBrains via Gateway) starts the whole stack and puts the editor inside
    `app`, with JDK 21 and Gradle already there. Extensions (Java, Gradle) are listed in the file.
  - Ports: 6080 (noVNC, the app window), 8983 (Solr admin), 27017 (Mongo, for Compass/mongosh on the Mac), 8080 (mongot
    health). Built: published by `docker-compose.yml` rather than `forwardPorts`; `portsAttributes` only labels them, and
    nothing opens the browser automatically.
  - Display: could swap the custom Xvfb/VNC `entrypoint.sh` for the `desktop-lite` devcontainer feature
    (`ghcr.io/devcontainers/features/desktop-lite`, provides Xvfb, a window manager and noVNC on 6080). Less to maintain, but
    it ties the display to devcontainer use. Plain `docker compose up` would then lose it. Open choice: keep our own
    entrypoint (works both ways, recommended) or use the feature.
  - `postCreateCommand` runs `./gradlew build` once, so the first `run` is fast; the seed step stays a Compose init job.
  - Plain Compose keeps working for people who don't use a devcontainer:
    `docker compose -f .devcontainer/docker-compose.yml up`.
  - Everything container-related lives in `.devcontainer/` and the only code change outside it is making the Solr URL configurable. The repo root is
    bind-mounted from `..` (relative to the Compose file) at `/workspace`, so the Dockerfile's build context stays
    `.devcontainer/` and the image never copies the source.
  - Caveat: the project has a `.idea/` folder, so if the team uses IntelliJ, devcontainers there go through JetBrains
    Gateway and are less polished than VS Code. Unverified; check before promising it.
- **Files to add, all under `.devcontainer/`:** `devcontainer.json`, `docker-compose.yml`, `Dockerfile`, `entrypoint.sh`,
  the mongot config and a seed step (`sample_mflix`, `movies-setup.mongodb.js` indexes). Outside it, only a section in
  `context/project.md`, a line in `context/decisions.md`.
  Built: the files listed in the "implemented" entry; no seed step; `context/decisions.md` has its line; nothing was
  added to `context/project.md` yet.
- Questions put to me: noVNC or XQuartz? Seed sample data (Mongo and Solr movies) or bring up empty services?

### 2026-12-10
- Cloned repo, installed JDK 21, ran `Demo` and `FundamentalsCene`.
- Requested collaborator access (issue #3).
- Created the `context/` structure.

## Open questions
- Display: noVNC was built by default; XQuartz not chosen. Still your call.
- Sample data: loads on its own now (see the "night" entry). Open: a first start with no network leaves both databases empty.
- Devcontainer: own display entrypoint was built by default instead of `desktop-lite`. Which editor will the team use?
- Add a section to `context/project.md`.
- Which ideas from the hackathon notes should I take?
