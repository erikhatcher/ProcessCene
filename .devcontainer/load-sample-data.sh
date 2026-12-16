#!/usr/bin/env bash
# Prepares all the data the decks use. Runs automatically on `up` (service `sample-data`), after mongo-init, and is safe
# to re-run; each step skips itself when it has nothing to do.
#
#   1. MongoDB: downloads MongoDB's official sampledata.archive (~400 MB, cached in .devcontainer/sample-data/) and
#      restores sample_mflix. Skipped if sample_mflix.movies already has documents (FORCE=1 drops and reloads).
#   2. MongoDB: creates the "default" and "movies_index" search indexes on sample_mflix.movies and waits for them.
#   3. Solr input: exports the movies as JSON in the shape the Solr slides expect -> movies-solr.json.
#   4. Solr input: downloads GeoNames cities1000 (CC BY 4.0) for the geonames tagger.
# The `solr-init` service then loads the Solr cores from these files.
#
# Manual run:  docker compose -f .devcontainer/docker-compose.yml run --rm sample-data   (FORCE=1 to reload)
set -eu

HOST=mongod:27017
DIR=/data/sample
ARCHIVE=$DIR/sampledata.archive
URL=https://atlas-education.s3.amazonaws.com/sampledata.archive
GEONAMES_URL=https://download.geonames.org/export/dump/cities1000.zip

mongosh --host "$HOST" --quiet --eval 'db.hello().isWritablePrimary' | grep -q true \
  || { echo "mongod isn't a writable primary yet; start the stack and wait for mongo-init to finish." >&2; exit 1; }

# --- 1. sample_mflix ---------------------------------------------------------------------------------------------
count=$(mongosh --host "$HOST" --quiet --eval 'db.getSiblingDB("sample_mflix").movies.estimatedDocumentCount()')

if [ "$count" -gt 0 ] && [ "${FORCE:-0}" != "1" ]; then
  echo "sample_mflix.movies already has $count documents; skipping restore (FORCE=1 to reload)."
else
  if [ ! -s "$ARCHIVE" ]; then
    echo "Downloading sampledata.archive (~400 MB) ..."
    wget -q --show-progress -O "$ARCHIVE.part" "$URL"
    mv "$ARCHIVE.part" "$ARCHIVE"
  fi
  drop=""; [ "${FORCE:-0}" = "1" ] && drop="--drop"
  echo "Restoring sample_mflix ..."
  mongorestore --host "$HOST" --archive="$ARCHIVE" --nsInclude='sample_mflix.*' $drop --quiet
  rm -f "$DIR/movies-solr.json"   # the Solr export is stale now
fi

# --- 2. search indexes -------------------------------------------------------------------------------------------
# createSearchIndex fails if mongot isn't reachable yet, so retry for a while.
mongosh --host "$HOST" --quiet --eval '
  const movies = db.getSiblingDB("sample_mflix").movies;
  print("sample_mflix.movies: " + movies.estimatedDocumentCount() + " documents");

  const wanted = {
    // What AtlasDemo and the Top Docs slides query.
    default: {mappings: {dynamic: true}},
    // HackathonPresentation facets on year and genres.
    movies_index: {mappings: {dynamic: true, fields: {
      genres: [{type: "stringFacet"}, {type: "string"}],
      year:   [{type: "numberFacet"}, {type: "number"}]
    }}}
  };

  let have;
  for (let t = 0; ; t++) {
    try { have = movies.getSearchIndexes().map(i => i.name); break; }
    catch (e) { if (t >= 60) throw e; sleep(1000); }
  }
  for (const [name, definition] of Object.entries(wanted)) {
    if (have.includes(name)) { print("search index exists: " + name); continue; }
    for (let t = 0; ; t++) {
      try { movies.createSearchIndex(name, definition); break; }
      catch (e) { if (t >= 60) throw e; sleep(1000); }
    }
    print("created search index: " + name);
  }

  // mongot (community) doesn'"'"'t report status/queryable in getSearchIndexes(), so probe with a real query instead.
  const ready = name => {
    try {
      return movies.aggregate([{$search: {index: name, text: {query: "the", path: "title"}}}, {$limit: 1}]).toArray().length > 0;
    } catch (e) { return false; }
  };
  print("waiting for the indexes to answer queries (mongot is indexing) ...");
  for (let t = 0; t < 600; t++) {
    if (Object.keys(wanted).every(ready)) break;
    sleep(1000);
  }
  Object.keys(wanted).forEach(n => print("  " + n + ": " + (ready(n) ? "ready" : "NOT ready yet")));
'

# --- 3. movies as Solr JSON --------------------------------------------------------------------------------------
if [ ! -s "$DIR/movies-solr.json" ]; then
  echo "Exporting movies for Solr ..."
  mongosh --host "$HOST" --quiet --file /export-movies-for-solr.js > "$DIR/movies-solr.json.part"
  mv "$DIR/movies-solr.json.part" "$DIR/movies-solr.json"
fi

# --- 4. GeoNames cities (for the geonames tagger) ------------------------------------------------------------------
if [ ! -s "$DIR/geonames/cities1000.txt" ]; then
  echo "Downloading GeoNames cities1000 ..."
  mkdir -p "$DIR/geonames"
  wget -q -O "$DIR/geonames/cities1000.zip" "$GEONAMES_URL"
  python3 -m zipfile -e "$DIR/geonames/cities1000.zip" "$DIR/geonames"
  cat > "$DIR/geonames/ATTRIBUTION.txt" <<ATTRIBUTION
cities1000.txt is from GeoNames (https://www.geonames.org/),
$GEONAMES_URL, downloaded $(date +%Y-%m-%d),
licensed under the Creative Commons Attribution 4.0 International License (CC BY 4.0):
https://creativecommons.org/licenses/by/4.0/
It is loaded into Solr's geonames core as-is (a subset of its columns).
ATTRIBUTION
fi

echo "Done."
