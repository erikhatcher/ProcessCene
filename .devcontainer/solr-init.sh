#!/usr/bin/env bash
# Creates and loads the Solr cores the decks use. Runs automatically on `up` (service `solr-init`) after `sample-data`
# has prepared its files, and is safe to re-run: a core that already has documents is left alone.
#
#   movies    sample_mflix as JSON (fields title_txt, cast_ss, ...), what SolrAdapter / `bin/processcene solr` query
#   tagger    cast, genre and title names for the Solr Tagger slide ("Solr Tagger on Movies")
#   geonames  GeoNames cities (CC BY 4.0) for the Solr Tagger slide ("Solr Tagger on geonames")
#
# Schemas and the /tag handler are the ones in src/main/solr/tagger_setup.sh and geonames_setup.sh, via the Schema and
# Config APIs, since this runs in a separate container from Solr.
set -eu

SOLR=http://solr:8983/solr
DATA=/data/sample                 # written by sample-data
TAGGER_DATA=/tagger-data          # src/main/solr, mounted read-only

until curl -sf "$SOLR/admin/info/health" >/dev/null; do sleep 1; done

# Runs a command silently, but shows its output (Solr's error body) if it fails.
quiet() { local out; out=$("$@" 2>&1) || { echo "$out" >&2; return 1; }; }

# The cores themselves are created when Solr starts (see the `solr` service); this fills them.
num_found()    { curl -sf "$SOLR/$1/select?q=*:*&rows=0&wt=json" | sed -n 's/.*"numFound":\([0-9]*\).*/\1/p'; }
has_tag_type() { curl -sf "$SOLR/$1/schema/fieldtypes/tag" >/dev/null; }
post_json()    { quiet curl -sS --fail-with-body -X POST -H 'Content-type:application/json' "$@" >/dev/null; }

# The "tag" field type and /tag handler, shared by tagger and geonames. $2 is extra field definitions.
add_tagger_schema() {
  post_json "$SOLR/$1/schema" -d '{
    "add-field-type":{
      "name":"tag",
      "class":"solr.TextField",
      "postingsFormat":"FST50",
      "omitNorms":true,
      "omitTermFreqAndPositions":true,
      "indexAnalyzer":{
        "tokenizer":{"class":"solr.StandardTokenizerFactory"},
        "filters":[
          {"class":"solr.EnglishPossessiveFilterFactory"},
          {"class":"solr.ASCIIFoldingFilterFactory"},
          {"class":"solr.LowerCaseFilterFactory"},
          {"class":"solr.ConcatenateGraphFilterFactory", "preservePositionIncrements":false}
        ]},
      "queryAnalyzer":{
        "tokenizer":{"class":"solr.StandardTokenizerFactory"},
        "filters":[
          {"class":"solr.EnglishPossessiveFilterFactory"},
          {"class":"solr.ASCIIFoldingFilterFactory"},
          {"class":"solr.LowerCaseFilterFactory"}
        ]}
    },
    "add-field":{"name":"name", "type":"text_general"},
    "add-field":{"name":"name_tag", "type":"tag", "stored":false, "multiValued":true},
    '"$2"'
    "add-copy-field":{"source":"name", "dest":["name_tag"]}
  }'
  post_json "$SOLR/$1/config" -d '{
    "add-requesthandler":{"name":"/tag", "class":"solr.TaggerRequestHandler", "defaults":{"field":"name_tag"}}
  }'
}

# --- movies ------------------------------------------------------------------------------------------------------
if [ "$(num_found movies)" = "0" ]; then
  echo "Loading movies ..."
  quiet curl -sS --fail-with-body -X POST -H 'Content-type:application/json' "$SOLR/movies/update?commit=true" \
    --data-binary @"$DATA/movies-solr.json"
fi
echo "movies: $(num_found movies) documents"

# --- tagger ------------------------------------------------------------------------------------------------------
if ! has_tag_type tagger; then
  add_tagger_schema tagger '"add-field":{"name":"type", "type":"string"},'
fi
if [ "$(num_found tagger)" = "0" ]; then
  echo "Loading tagger names ..."
  for f in cast-tagger.json genres-tagger.json titles-tagger.json; do
    quiet curl -sS --fail-with-body -X POST -H 'Content-type:application/json' "$SOLR/tagger/update" \
      --data-binary @"$TAGGER_DATA/$f"
  done
  quiet curl -sS --fail-with-body "$SOLR/tagger/update?commit=true"
fi
echo "tagger: $(num_found tagger) documents"

# --- geonames ----------------------------------------------------------------------------------------------------
if ! has_tag_type geonames; then
  add_tagger_schema geonames ''
fi
if [ "$(num_found geonames)" = "0" ]; then
  echo "Loading GeoNames cities ..."
  # Tab-separated, no quoting (encapsulator=%00 turns off the default double quote); optimizing to one segment
  # makes tagging faster. Empty field names skip a column.
  fields='id,name,,alternative_names,latitude,longitude,,,countrycode,,,,,,population,elevation,,timezone,lastupdate'
  quiet curl -sS --fail-with-body "$SOLR/geonames/update?commit=true&optimize=true&maxSegments=1&separator=%09&encapsulator=%00&fieldnames=$fields" \
    --data-binary @"$DATA/geonames/cities1000.txt" -H 'Content-type:application/csv'
fi
echo "geonames: $(num_found geonames) documents"

echo "Done."
