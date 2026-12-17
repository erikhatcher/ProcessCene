# ProcessCene

ProcessCene = **Process**ing + Lu**cene**: presentations that run the search engine, live.

Each slide is a [Processing](https://processing.org) sketch that drives a real search engine and animates what
it does: text analysis, the inverted index, relevancy scoring, vector search, facets, as-you-type suggestions.
It works with Apache Lucene (in memory, no setup), MongoDB Search and Apache Solr. Step through a deck with
the spacebar, or export it as a self-contained HTML page.

## HOWTO

### 1. Run it (Lucene only, no services)

Needs Java 21 (the Gradle build pins it).

    git clone https://github.com/erikhatcher/ProcessCene
    cd ProcessCene
    bin/processcene org.processcene.Demo          # or: ./gradlew run

`Demo` is the home deck: analyzers, the inverted index and KNN vector search. Its MongoDB and Solr slides
appear only when those services are reachable.

### 2. Add MongoDB Search and Solr

Pick one:

- **Docker, everything included.** Java, MongoDB with Search, Solr and the sample data in containers; the
  window shows in your browser. See **[HOWTO-RUN.md](HOWTO-RUN.md)** (also works as a VS Code dev container).
- **On your machine.** `bin/processcene setup` opens a deck that installs and checks each service with a
  progress bar: MongoDB Community + Search, Solr, the Solr Tagger's GeoNames data, the as-you-type
  `entities` collection, and mongot in the JVM. Press `Enter` on a slide to run its step (uses Docker,
  through `bin/install`).
- **Your own MongoDB.** Point at any cluster with the `sample_mflix` sample data and search indexes:

      export MONGODB_URI="mongodb+srv://<user>:<password>@<cluster>/"

Solr is found at `SOLR_URL` (default `http://localhost:8983`). A slide whose service is down shows the
error instead of crashing.

### 3. Pick a deck

    bin/processcene <deck> [args...]               # no arguments: usage for every deck

| Deck | What it shows |
|---|---|
| `hackathon "text" ...` | The team's hackathon talk; analyzes each text (`HackathonPresentation`) |
| `lucene "text" ...` | Analysis, inverted index and field storage of the texts in Lucene |
| `search [uri] [db] [coll] [index]` | Live `$search` visualization (defaults: `$MONGODB_URI`, `sample_mflix.movies`, `default`) |
| `mdb <uri> <db> <coll> [index]` | Overview of a collection and its search indexes |
| `sayt "query" ...` | As-you-type suggestions, a character per step (after `setup entities`) |
| `solr <url> <collection> [facet field]` | Solr server and collection overview |
| `setup [target] [uri]` | Install and check services and data; a target shows just its slide |
| `org.processcene.Demo` | Any deck, by class name |

### 4. Present

The spacebar walks everything: each slide has *variations*, and each variation has *steps*.

| Key | Action |
|---|---|
| `space`, `→`, Page Down | Next (step, then variation, then slide) |
| `←`, Page Up | Back |
| `\` / `]` | Next / previous slide |
| `>` `.` `[` / `<` `,` `'` | Next / previous step |
| `=` / `-` | Next / previous variation |
| `0`, `1`–`9`, `t` | First slide, a slide from the table of contents, the table of contents |
| `F`, `F11` | Fullscreen (the slides scale to fit) |
| `f` | Toggle the footer |
| `Esc`, `?` | Menu: key bindings, Export to HTML, Quit |

Rebind keys from the menu (saved in `~/.processcene/keys.properties`). Decks can add their own keys; the
hackathon deck jumps to its sections with `i` `p` `d` `a` `o`. The slides are designed at 1500×820; open
the window on the display you'll present on.

### 5. Share it

- **HTML:** `Esc` → **Export to HTML** records every step into a folder with `index.html` and a `.zip`, which
  plays in any browser, with no Java or services needed. Unattended: `PROCESSCENE_EXPORT=<dir> bin/processcene <deck>`.
- **Video:** `PROCESSCENE_EXPORT=<dir> bin/processcene <deck>` also stitches the exported frames into
  `<dir>.mp4` when ffmpeg is installed, at the pace they were recorded (`PROCESSCENE_MOVIE_STILL_SECONDS`
  sets how long each step's settled still holds; default 1).

### 6. Make your own deck

A deck is a `ProcessCene` subclass whose constructor adds slides:

```java
public class MyDeck extends ProcessCene {
  public MyDeck(String[] args) {
    setTheme(new MongoDarkTheme());
    add(new BulletPointsSlide("Why search?", new String[]{"Find things", "Rank them"}));
    add(new AllAnalyzersSlide("Analysis", new LuceneAnalyzer(), "Searching High and Low"));
  }

  public static void main(String[] args) {
    ProcessCene.run(new MyDeck(args));
  }
}
```

Run it with `bin/processcene org.processcene.MyDeck`. To write a slide, subclass `BaseSlide`, do expensive
work in `init()` and draw in `draw(p, step)`. [CLAUDE.md](CLAUDE.md) explains the architecture: navigation,
the search engine adapters and themes.
