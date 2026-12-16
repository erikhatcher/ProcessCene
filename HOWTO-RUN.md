# How to run ProcessCene

This is the quickest way to get ProcessCene running with **everything it needs**: Java 21, MongoDB with Search,
Solr, and the sample movie data, all inside Docker. You don't install Java, MongoDB or Solr yourself, and the
presentation window shows up in your web browser.

If you only want the Lucene slides and already have Java 21, see [Other ways to run it](#other-ways-to-run-it).

## 1. What you need

| You need | Notes |
|---|---|
| **Git** | To clone the repository. |
| **Docker** with **Compose v2** | **Docker Desktop** on macOS or Windows, or Docker Engine plus the Compose plugin on Linux. Tested with Docker 29.9 and Compose 5.7 on an Apple Silicon Mac. Check with `docker --version` and `docker compose version`. |
| **A web browser** | The presentation window is shown at `http://localhost:6080`. |
| **Memory** | Give Docker **at least 6 GB** of RAM (Docker Desktop: Settings, Resources). The stack uses about 3 GB when idle. |
| **Disk** | About **6 GB** free: roughly 3.7 GB of Docker images, 1.1 GB of database volumes and a 450 MB cached download. |
| **Internet, first start only** | About 4 GB of images plus the 400 MB MongoDB sample dataset and the GeoNames file. Later starts work offline. |
| **Free ports** | `6080` (the window), `8983` (Solr), `27017` (MongoDB), `8080` (mongot health). If something else uses one of them, see [Troubleshooting](#troubleshooting). |

You do **not** need Java, Gradle, MongoDB, Solr or a MongoDB Atlas account.

Optional: **VS Code** with the **Dev Containers** extension, if you want to edit the code inside the container
(see [Using VS Code](#using-vs-code-dev-containers)).

## 2. Clone the repository

```bash
git clone https://github.com/erikhatcher/ProcessCene
cd ProcessCene
```

## 3. Start everything

From the repository root:

```bash
docker compose -f .devcontainer/docker-compose.yml up -d --build
```

All the later commands in this guide use the same `-f .devcontainer/docker-compose.yml` option, so you can copy
them as they are.

**The first start takes a while** (several minutes, depending on your connection). It builds the app image, pulls
the MongoDB and Solr images, then loads the data in the background:

| Step | What it does |
|---|---|
| `mongo-init` | Sets up the single-node MongoDB replica set that Search needs. |
| `sample-data` | Downloads MongoDB's `sample_mflix` dataset and loads it, creates its search indexes, and prepares the files for Solr. |
| `solr-init` | Loads the Solr `movies`, `tagger` and `geonames` collections. |

Watch the loading progress with:

```bash
docker compose -f .devcontainer/docker-compose.yml logs -f sample-data solr-init
```

It's finished when `solr-init` prints `geonames: 172415 documents` and `Done.` (press `Ctrl+C` to stop watching;
that doesn't stop the containers).

### Check that it worked

```bash
docker compose -f .devcontainer/docker-compose.yml ps -a --format 'table {{.Service}}\t{{.Status}}'
```

You should see:

- `app`, `mongod`, `mongot` and `solr` as **Up** (`mongod`, `mongot` and `solr` also say **healthy**);
- `mongo-init`, `sample-data` and `solr-init` as **Exited (0)**. That's correct: they run once and stop.

Optional spot checks:

```bash
# MongoDB: should print 21349
docker compose -f .devcontainer/docker-compose.yml exec mongod mongosh --quiet --eval 'db.getSiblingDB("sample_mflix").movies.estimatedDocumentCount()'

# Solr: "numFound":21349
curl -s 'localhost:8983/solr/movies/select?q=*:*&rows=0'
```

## 4. Open the window and run the presentation

1. In your browser, open **<http://localhost:6080/vnc.html?autoconnect=1&resize=scale>**. You'll see an empty desktop. That's the container's screen, and the presentation will appear on it.
2. In your terminal, start the default deck:

   ```bash
   docker compose -f .devcontainer/docker-compose.yml exec app bin/processcene org.processcene.Demo
   ```

   The first run compiles the project, which takes a minute or two. After that the presentation window opens in
   the browser tab.
3. **Click once inside the window** so it gets keyboard focus, then use the keys in the
   [README](README.md#happy-processcene): `Space` for next, `←` for back, `t` for the table of contents, `Esc` for the menu.
4. To quit, press `Esc`, then choose **Quit**. Or press `Ctrl+C` in the terminal.

If you see slides with empty results or an error message about MongoDB or Solr, the data may still be loading
(see step 3), so wait for it to finish and start the deck again.

### Other decks

Run any of these in place of the `Demo` command in step 4.2 (everything after `bin/processcene`):

| Command | What it shows |
|---|---|
| `bin/processcene org.processcene.Demo` | The main deck: Lucene, MongoDB Search and Solr slides. |
| `bin/processcene search` | MongoDB Search on `sample_mflix.movies`: top documents for several queries. |
| `bin/processcene solr http://solr:8983/solr movies genres_ss` | Overview of the Solr `movies` collection, with genre facets. |
| `bin/processcene hackathon "Analyze this string" "and this one"` | Analyzers on your own texts, plus MongoDB facets and the query runner. |
| `bin/processcene lucene "Testing one two" "two words"` | Lucene analysis, inverted index and field storage of your texts. |

Run `bin/processcene` with no arguments to list every deck and its parameters. Inside the container, MongoDB and
Solr are reached as `mongod` and `solr`, which is why the Solr URL above is `http://solr:8983/solr`, not `localhost`.

## 5. Day to day

| I want to... | Command |
|---|---|
| Stop everything, keep the data | `docker compose -f .devcontainer/docker-compose.yml down` |
| Start it again (fast, no re-download) | `docker compose -f .devcontainer/docker-compose.yml up -d` |
| See what's running | `docker compose -f .devcontainer/docker-compose.yml ps -a` |
| Get a shell in the app container | `docker compose -f .devcontainer/docker-compose.yml exec app bash` |
| Start from scratch (wipes the databases and build cache) | `docker compose -f .devcontainer/docker-compose.yml down -v`, then `up -d --build`. The downloads are cached in `.devcontainer/sample-data/`, so this doesn't download them again. |
| Re-download and reload the Mongo data | `FORCE=1 docker compose -f .devcontainer/docker-compose.yml run --rm sample-data` |

Your code is shared with the container (the repository is mounted at `/workspace`). Edit files on your computer as
usual; the next `bin/processcene` run recompiles what changed.

## Using VS Code (Dev Containers)

> This route hasn't been tried by the team yet. The Docker Compose route above is the tested one.

1. Install **VS Code** and the **Dev Containers** extension (`ms-vscode-remote.remote-containers`).
2. Open the cloned folder in VS Code and run **Dev Containers: Reopen in Container** from the command palette.
3. VS Code starts the same stack, then opens the folder inside the `app` container with Java and Gradle ready.
4. Open <http://localhost:6080/vnc.html?autoconnect=1&resize=scale> in a browser, then in a VS Code terminal run
   `bin/processcene org.processcene.Demo`.

## Troubleshooting

**A port is already in use** (`Bind for 0.0.0.0:27017 failed: port is already allocated`). Something on your computer
is using that port, often a local MongoDB on `27017`. Stop it, or change the left-hand number of the matching line
under `ports:` in `.devcontainer/docker-compose.yml` (for example `"27018:27017"`).

**The browser page doesn't load.** Check that `app` is **Up** (`ps -a`), then reload
`http://localhost:6080/vnc.html`. Use the full link from step 4 to connect automatically.

**The window is black, or the deck doesn't appear.** Make sure the `exec ... bin/processcene` command from step 4
is still running in your terminal. The window closes when the command ends.

**Slides show errors or no results.** The first load takes minutes. Check
`docker compose -f .devcontainer/docker-compose.yml logs sample-data solr-init`. If it stopped on a download error
(no network), connect and run `docker compose -f .devcontainer/docker-compose.yml up -d` again. It carries on where
it stopped.

**`mongot` keeps restarting or isn't healthy.** Look at `docker compose -f .devcontainer/docker-compose.yml logs mongot`.
It needs `mongo-init` to have finished first and retries until then.

**Everything is very slow, or containers get killed.** Docker probably has too little memory. Raise it to 6 GB or
more in Docker Desktop's settings.

**Linux:** this has only been tried on macOS. On Linux, if files in `.devcontainer/sample-data/` end up owned by
root, or the app container can't write to the repository, that's the cause; the container user has UID 1000.

## Other ways to run it

**Native Java, no containers.** Install **JDK 21** and run `./gradlew run` from the repository root. The Lucene
slides work; the MongoDB and Solr slides show an error message instead (see the README, "External Dependencies").

**Native app against the container's databases** (not tested): start only the databases with
`docker compose -f .devcontainer/docker-compose.yml up -d mongod mongot solr sample-data solr-init`, then on your
computer set `MONGODB_URI="mongodb://localhost:27017/?directConnection=true"` and run `./gradlew run`. Solr is found
at `localhost:8983` by default.
