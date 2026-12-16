# ProcessCene

ProcessCene = Lucene + Processing

ProcessCene is a search-engine savvy interactive presentation tool.

ProcessCene adapts to several search engines and generically presents top
documents from search results, abstracting requests and responses. In addition,
adapted search engine has unique capabilities and presentation as detailed here:

Adapts to:
 * Lucene:
   * Inverted index introspection
   * KNN vector search
   * Query parsing
 * Solr: 
   * Solr Tagger
 * Atlas Search:
   * Facets

## Launching ProcessCene

### Quick start with Docker (everything included)

The easiest way to see every slide, including the MongoDB Search and Solr ones. Docker provides Java 21, MongoDB
with Search, Solr and the sample movie data, and the presentation window opens in your browser. You only need Git
and Docker (about 6 GB of disk and 6 GB of RAM for Docker):

    git clone https://github.com/erikhatcher/ProcessCene
    cd ProcessCene
    docker compose -f .devcontainer/docker-compose.yml up -d --build

The first start downloads images and data and takes several minutes. When it's done, open
<http://localhost:6080/vnc.html?autoconnect=1&resize=scale> in a browser, then start the deck:

    docker compose -f .devcontainer/docker-compose.yml exec app bin/processcene org.processcene.Demo

Full step-by-step instructions, requirements, other decks, stopping/resetting and troubleshooting are in
**[HOWTO-RUN.md](HOWTO-RUN.md)**. The container setup also works as a VS Code dev container (`.devcontainer/`).

### Without Docker

Java 21 is required (the Gradle build pins it with a toolchain).

    git clone https://github.com/erikhatcher/ProcessCene
    cd ProcessCene
    ./gradlew run

Without the databases, the Lucene slides work and the MongoDB and Solr slides show an error message (see below).

### External Dependencies

Some slides depend on external systems, such as Solr or Atlas Search, being
accessible.  If they aren't available or errors happen in communication,
the slides will continue to run with error messages shown instead of actual content.

If you have a MongoDB Search collection set up and accessible to the sample movies
data, setting `MONGODB_URI` to your MongoDB cluster will allow the slides that depend
on that endpoint to work, rather than showing a connection error. (The older
`ATLAS_URI` name is still read as a fallback.)

Set this before `run`ning:

    export MONGODB_URI="mongodb+srv://<username>:<password>@<cluster>.mongodb.net/?retryWrites=true&w=majority"

## Happy ProcessCene!

Keyboard navigation is key to stepping through the slides. Each slide contains one
or more *variations*. Within each variation could be zero or more *steps*.

The simplest way to navigate through all materials is to use the `<spacebar>` to step through
each slide, each variation within each slide, and each step within each variation.  For example, the
`Analysis` slide has a variation for each analyzer, and within each analyzer are steps for each term emitted
from that analyzer.

Here are the useful key-bindings to navigate the dynamic ProcessCene presentation:

| Key                          | Action                                                |
|------------------------------|-------------------------------------------------------|
| `<spacebar>`, `→`, Page Down | Next (step, then variation, then slide)               |
| `←`, Page Up                 | Back (step, then variation, then slide)               |
| \                            | Next slide                                            |
| `]`                          | Previous slide                                        |
| `>`, `.`, `[`                | Next step (if any)                                    |
| `<`, `,`, `'`                | Previous step (if any)                                |
| `=`                          | Next variation (if any)                               |
| `-`                          | Previous variation (if any)                           |
| `1` to `9`                   | Jump to that main slide number from Table of Contents |
| `0`                          | First slide                                           |
| `t`                          | Table of contents                                     |
| `f`                          | Toggle footer                                         |
| `Esc` or `?`                 | Open the menu                                         |
| `F` (Shift+f), `F11`         | Toggle fullscreen                                     |

### Menu and key settings

`Esc` (or `?`) opens a menu over the deck: **Key bindings**, **Export to HTML**, **Resume presentation**, **Quit**.
(`Esc` no longer quits straight away; use the menu's Quit.)
Under **Key bindings** each action has up to three keys. Move with the arrow keys, press `Enter` on a key
slot, then press the new key (arrows and Page Up/Down work too); `Backspace` clears a slot and the last
row restores the defaults. A key can do only one thing, so binding a key that is already in use moves it.
`Esc` itself and `1`–`9` can't be reassigned. Keys you bind are checked before a slide's own key handling,
so a remapped key can shadow a slide-specific key.

Fullscreen scales the slides to fit the screen (bars on the sides or above and below if the shape differs). On macOS it uses native fullscreen, which needs `--add-exports java.desktop/com.apple.eawt=ALL-UNNAMED` (already set in `build.gradle` and `bin/processcene`); otherwise the window is maximized.

Bindings are saved to `~/.processcene/keys.properties` (set `-Dprocesscene.keys=/path/file` to use another file).

### Export to HTML (share a deck without Java)

Choose **Export to HTML** in the `Esc` menu, then pick a destination folder in Finder on macOS or
the folder picker on other platforms. Canceling returns you to the menu. Once you choose a folder,
ProcessCene walks the whole deck (every slide, variation and step) and records it
as a self-contained HTML player for people who don't have Java or a live Lucene, MongoDB or Solr — for
example sales and SAs. Each step's animation is captured as it plays, then a full-resolution still once
the screen settles; slides that call a backend show the results they got at export time. Keep the window
size steady while it runs; `Esc` cancels.

Your chosen folder receives a `<Deck>-<timestamp>/` folder containing `index.html` and `frames/`, plus
a matching `.zip` ready to send. The page opens in your browser. In the browser: `space`/`→`
next, `←` back, `s` slide list, `f` full screen, `p` autoplay; a link ending in `#12` opens at step 12.

Without the menu: `PROCESSCENE_EXPORT=<dir> ./gradlew run -PmainClass=...` (or with `bin/processcene`)
exports to `<dir>` and `<dir>.zip`, then exits.

