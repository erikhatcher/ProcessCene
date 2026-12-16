// Prints sample_mflix.movies as one JSON array in the shape the Solr slides (SolrAdapter) expect.
// Field names follow Solr's _default dynamic fields: *_txt text, *_ss strings, *_s string, *_i int, *_f float.
// Run:  mongosh --quiet --file export-movies-for-solr.js > movies-solr.json
const movies = db.getSiblingDB("sample_mflix").movies;

print("[");
let n = 0;
movies.find({title: {$type: "string"}}).forEach(m => {
  const d = {id: m._id.toHexString(), title_txt: m.title};
  const put = (k, v) => {
    if (v !== undefined && v !== null && !(Array.isArray(v) && v.length === 0)) d[k] = v;
  };
  put("cast_ss", m.cast);               put("cast_txt", m.cast);
  put("directors_ss", m.directors);     put("directors_txt", m.directors);
  put("fullplot_txt", m.fullplot);      put("plot_txt", m.plot);
  put("genres_ss", m.genres);           put("genres_txt", m.genres);
  put("countries_ss", m.countries);
  put("type_s", m.type);                put("rated_s", m.rated);
  // year is sometimes a string such as "1981è" (offsite_setup.sh hit this): keep the first four digits.
  const year = parseInt(String(m.year).substring(0, 4), 10);
  if (!isNaN(year)) d.year_i = year;
  if (m.imdb && typeof m.imdb.rating === "number") d.imdb_rating_f = m.imdb.rating;
  print((n++ ? "," : "") + JSON.stringify(d));
});
print("]");
