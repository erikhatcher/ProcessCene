package org.processcene;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.core.Slide;
import org.processcene.mongodb.search.MongoDBSearchAdapter;
import org.processcene.mongodb.search.MongoDarkTheme;
import org.processcene.mongodb.search.Setup;
import org.processcene.solr.SolrConfig;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import processing.core.PApplet;
import processing.event.KeyEvent;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Setup as a deck: every service and data set the other decks need, each on its own slide with a progress
 * bar and the live output of what's being run.
 * <pre>
 *   bin/processcene setup [target] [uri]     (target: mdb-community, solr, solr.tagger, entities, mongot)
 * </pre>
 * With a target, the deck is just that task's slide: each setup is a one-off, launched on its own. With no
 * target, an overview (each task's status, checked when the deck opens, and the prerequisites) and then a
 * slide per task. Nothing runs by itself: on a task's slide, Enter runs it, F twice forces a rebuild where
 * that's possible (entities), x stops it, r checks its status again. The uri (default $MONGODB_URI) is the
 * cluster the entities go into.
 * <p>
 * The bin/install tasks are shelled out, their output piped into the slide; bin/install prints "[N/TOTAL] what"
 * at each step, which drives the progress bar, and curl's and git's progress meters fill it in within a step.
 * The entities task runs Setup.entities in-process. Tasks run on their own threads; draw() only reads their
 * state. Closing the window stops anything still running.
 * <p>
 * The same deck works wherever the services come from ({@link Services}): containers bin/install started,
 * Diego's devcontainer stack ({@code .devcontainer/docker-compose.yml}, Compose project "processcene") on this
 * host, or, inside the devcontainer's app container where there is no Docker, whatever MONGODB_URI and SOLR_URL
 * point at. Solr is always checked through SOLR_URL, standalone (cores) or SolrCloud (collections) alike. When
 * the stack provides a service, Enter shows its docker compose command instead of running bin/install on top
 * of it (that would clash on its ports).
 */
public class SetupDeck extends ProcessCene {
  private static final String SOLR = SolrConfig.baseUrl() + "/solr";
  private static final int MAX_LOG_LINES = 2000;

  private final List<Task> tasks = new ArrayList<>();
  private volatile String docker_status = "checking...";

  public SetupDeck(String[] args) {
    this(args, true);
  }

  /** exit_on_unknown: a target nobody knows ends the program (the setup deck), or throws (another deck asked). */
  private SetupDeck(String[] args, boolean exit_on_unknown) {
    super();
    String target = (args.length > 0) ? args[0] : null;
    String uri = (args.length > 1) ? args[1] : MongoDBSearchAdapter.uriFromEnv();
    File root = new File(System.getProperty("processcene.root", System.getProperty("user.dir")));

    tasks.add(new ShellTask(root, "mdb-community", "MongoDB Community + Search",
        "A local MongoDB with MongoDB Search: mongod and mongot in Docker, from the community quick start in "
            + "github.com/mongodb/mongot, loaded with the sample data (sample_mflix and friends). Client "
            + "connections may skip TLS, so mongodb://localhost:27017 works.") {
      Check check() {
        if (!Services.dockerHere()) {
          // Inside the devcontainer (or anywhere without Docker): the service is wherever MONGODB_URI points
          if (uri == null) return new Check(false, "no Docker here, and MONGODB_URI isn't set");
          String s = Services.mongoStatus(uri);
          return new Check(s.startsWith("answering"), s);
        }
        if (Services.stackRuns("mongod", "mongot")) {
          return new Check(true, "the devcontainer stack's mongod and mongot are running");
        }
        String running = sh("docker", "ps", "-q", "--filter", "status=running",
            "--filter", "name=^mongod-community$", "--filter", "name=^mongot-community$");
        if (running == null) return new Check(false, "Docker isn't answering");
        long n = running.lines().filter(l -> !l.isBlank()).count();
        return (n == 2) ? new Check(true, "mongod-community and mongot-community are running")
            : new Check(false, n + " of 2 containers running");
      }

      String providedElsewhere() {
        return Services.providedElsewhere("mongod");
      }
    });
    tasks.add(new ShellTask(root, "solr", "Apache Solr",
        "Apache Solr from the official solr:latest Docker image, on " + SOLR + ". The Solr decks and slides "
            + "(bin/processcene solr, the Solr Tagger) talk to it there.") {
      Check check() {
        if (get(SOLR + "/admin/info/health") == null) return new Check(false, "nothing answering at " + SOLR);
        String from = Services.dockerHere() && Services.stackRuns("solr") ? "  (the devcontainer stack)" : "";
        return new Check(true, "answering at " + SOLR + from);
      }

      String providedElsewhere() {
        return Services.providedElsewhere("solr");
      }
    });
    tasks.add(new ShellTask(root, "solr.tagger", "Solr Tagger: GeoNames",
        "A \"geonames\" collection in the local Solr (bin/install solr), with a \"tagger\" configset and /tag handler, loaded with "
            + "the GeoNames cities of 1000+ people (CC BY 4.0), for the Solr Tagger slide. Needs Solr running.") {
      Check check() {
        if (get(SOLR + "/admin/info/health") == null) return new Check(false, "needs Solr (not answering at " + SOLR + ")");
        long n = Services.solrCount(SOLR, "geonames");
        if (n < 0) return new Check(false, "no geonames collection yet");
        return new Check(n > 0, "geonames: " + String.format("%,d", n) + " docs");
      }

      String providedElsewhere() {
        return Services.providedElsewhere("solr");
      }
    });
    tasks.add(new EntitiesTask(uri));
    tasks.add(new ShellTask(root, "mongot", "mongot in the JVM",
        "mongot, MongoDB Search's Java server, built as a jar with Bazel (bazelisk) from github.com/mongodb/mongot, "
            + "for the MongoT decks: definitions, analysis, indexing and queries in-process, no mongod. SSPL licensed, "
            + "so it stays in .install/, out of git. Rebuild ProcessCene afterwards to pick it up.") {
      Check check() {
        File jar = new File(root, ".install/mongot/mongot.jar");
        if (jar.isFile()) return new Check(true, ".install/mongot/mongot.jar, " + (jar.length() >> 20) + " MB");
        return new Check(false, sh("which", "bazelisk") == null ? "needs bazelisk (brew install bazelisk)"
            : "not built yet");
      }
    });

    // A target is a one-off: just its slide. No target: the overview, then every task's slide.
    if (target != null) {
      List<String> keys = tasks.stream().map(t -> t.key).toList();
      tasks.removeIf(t -> !t.key.equals(target));
      if (tasks.isEmpty()) {
        String message = "setup: no target \"" + target + "\" (" + String.join(", ", keys) + ")";
        if (!exit_on_unknown) throw new IllegalArgumentException(message);
        System.err.println(message);
        System.exit(1);
      }
    } else {
      add(new OverviewSlide());
    }
    tasks.forEach(t -> add(new TaskSlide(t)));

    // Closing the window shouldn't leave a bin/install running on its own
    Runtime.getRuntime().addShutdownHook(new Thread(() -> tasks.forEach(Task::stop)));
  }

  /** The overview slide, for another deck to show live; its tasks belong to a SetupDeck built just for it. */
  public static Slide overviewSlide() {
    return new SetupDeck(new String[0], false).slides.get(0);
  }

  /**
   * One target's slide (mdb-community, solr, solr.tagger, entities, mongot), for another deck to install or start it
   * live: Enter runs it, x stops it, r checks again. Its task belongs to a SetupDeck built just for it.
   *
   * @throws IllegalArgumentException for an unknown target
   */
  public static Slide taskSlide(String target) {
    return new SetupDeck(new String[]{target}, false).slides.get(0);
  }

  // ---------- tasks ----------

  /** Is a task's result already there, and a sentence about it. */
  record Check(boolean installed, String text) {}

  enum State { CHECKING, NOT_INSTALLED, INSTALLED, RUNNING, DONE, FAILED, STOPPED }

  /** Something to set up: checked in the background, run on its own thread, its progress read by draw(). */
  abstract static class Task {
    final String key, name, description, command;
    volatile State state = State.CHECKING;
    volatile String status = "";
    volatile int step, total;
    volatile String step_text = "";
    volatile double within_step;      // 0..1, from a progress meter in the output
    volatile String meter_line;       // a progress meter, redrawn in place
    volatile long started, finished;
    final List<String> log = new ArrayList<>();
    float shown_progress;             // eased toward progress(), for drawing
    long force_armed_until;
    private Thread thread;

    Task(String key, String name, String description, String command) {
      this.key = key;
      this.name = name;
      this.description = description;
      this.command = command;
    }

    abstract Check check() throws Exception;

    abstract void perform(boolean force) throws Exception;

    boolean canForce() {
      return false;
    }

    void stop() {
      if (thread != null && state == State.RUNNING) {
        state = State.STOPPED;
        thread.interrupt();
      }
    }

    /** Checks the status in the background, unless the task is running. */
    void refresh() {
      if (state == State.RUNNING) return;
      state = State.CHECKING;
      Thread t = new Thread(() -> {
        try {
          Check c = check();
          status = c.text();
          state = c.installed() ? State.INSTALLED : State.NOT_INSTALLED;
        } catch (Exception e) {
          status = String.valueOf(e.getMessage());
          state = State.NOT_INSTALLED;
        }
      }, "setup-check-" + key);
      t.setDaemon(true);
      t.start();
    }

    synchronized void start(boolean force) {
      if (state == State.RUNNING) return;
      synchronized (log) {
        log.clear();
      }
      step = total = 0;
      step_text = "Starting";
      within_step = 0;
      meter_line = null;
      shown_progress = 0;
      started = System.currentTimeMillis();
      finished = 0;
      state = State.RUNNING;
      status = force ? "forced: rebuilding" : "running";
      thread = new Thread(() -> {
        try {
          perform(force);
          if (state == State.RUNNING) {
            state = State.DONE;
            try {
              status = check().text();
            } catch (Exception e) {
              status = "done";
            }
          }
        } catch (Exception e) {
          if (state != State.STOPPED) {
            state = State.FAILED;
            status = String.valueOf(e.getMessage());
            log("FAILED: " + status);
          }
        }
        if (state == State.STOPPED) status = "stopped";
        meter_line = null;
        finished = System.currentTimeMillis();
      }, "setup-" + key);
      thread.setDaemon(true);
      thread.start();
    }

    void step(int n, int of, String what) {
      step = n;
      total = of;
      step_text = what;
      within_step = 0;
      log("[" + n + "/" + of + "] " + what);
    }

    void log(String line) {
      synchronized (log) {
        log.add(line);
        if (log.size() > MAX_LOG_LINES) log.remove(0);
      }
    }

    List<String> tail(int n) {
      synchronized (log) {
        return new ArrayList<>(log.subList(Math.max(0, log.size() - n), log.size()));
      }
    }

    double progress() {
      if (state == State.DONE || state == State.INSTALLED) return 1;
      if (total == 0) return 0;
      return Math.min(1, (step - 1 + within_step) / total);
    }

    long elapsed() {
      if (started == 0) return 0;
      return ((finished > 0) ? finished : System.currentTimeMillis()) - started;
    }
  }

  /** A bin/install target, shelled out, its output piped into the log. */
  abstract static class ShellTask extends Task {
    private static final Pattern STEP = Pattern.compile("^\\[(\\d+)/(\\d+)\\] (.*)$");
    private static final Pattern PERCENT = Pattern.compile("(\\d{1,3})%");
    // curl's meter: "% Total  Size  % Received  Size ...", e.g. " 45 56.2M   45 25.3M    0 ..."
    private static final Pattern CURL_METER = Pattern.compile("^\\s*(\\d{1,3})\\s+[\\d.]+[kMG]?\\s+\\d{1,3}\\s+[\\d.]+[kMG]?\\s");
    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;?\\d]*[A-Za-z]");

    private final File root;
    private volatile Process process;

    ShellTask(File root, String target, String name, String description) {
      super(target, name, description, "bin/install " + target);
      this.root = root;
    }

    /** Why bin/install shouldn't run here (another setup provides the service), or null. */
    String providedElsewhere() {
      return null;
    }

    @Override
    void perform(boolean force) throws Exception {
      String elsewhere = providedElsewhere();
      if (elsewhere != null) {
        log(elsewhere);
        throw new IOException(elsewhere);
      }
      File install = new File(root, "bin/install");
      if (!install.canExecute()) throw new IOException("can't find bin/install under " + root);
      ProcessBuilder pb = new ProcessBuilder(install.getPath(), key).directory(root).redirectErrorStream(true);
      process = pb.start();
      try (Reader in = new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)) {
        // By character: a carriage return without a newline redraws a progress meter in place
        StringBuilder line = new StringBuilder();
        boolean cr = false;
        int c;
        while ((c = in.read()) != -1) {
          if (cr) {
            cr = false;
            if (c == '\n') {
              emit(line.toString(), false);
              line.setLength(0);
              continue;
            }
            emit(line.toString(), true);
            line.setLength(0);
          }
          if (c == '\r') cr = true;
          else if (c == '\n') {
            emit(line.toString(), false);
            line.setLength(0);
          } else line.append((char) c);
        }
        if (line.length() > 0) emit(line.toString(), false);
      }
      int exit = process.waitFor();
      if (state == State.STOPPED) return;
      if (exit != 0) throw new IOException(command + " exited with status " + exit);
    }

    private void emit(String raw, boolean meter) {
      String line = ANSI.matcher(raw).replaceAll("").stripTrailing();
      Matcher pct = CURL_METER.matcher(line);
      Matcher any = PERCENT.matcher(line);
      if (pct.find()) within_step = Integer.parseInt(pct.group(1)) / 100.0;
      else if (meter && any.find()) within_step = Integer.parseInt(any.group(1)) / 100.0;
      if (meter) {
        if (!line.isBlank()) meter_line = line;
        return;
      }
      meter_line = null;
      Matcher m = STEP.matcher(line);
      if (m.matches()) {
        step(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), m.group(3));
      } else if (!line.isBlank() && !CURL_METER.matcher(line).find() && !line.trim().startsWith("% Total")
          && !line.trim().startsWith("Dload")) {
        log(line);
      }
    }

    @Override
    void stop() {
      Process p = process;
      if (p != null && p.isAlive()) {
        state = State.STOPPED;
        p.descendants().forEach(ProcessHandle::destroy);
        p.destroy();
      }
      super.stop();
    }
  }

  /** The as-you-type entities (Setup.entities), in-process, against the URI's cluster. */
  static final class EntitiesTask extends Task {
    private final String uri;

    EntitiesTask(String uri) {
      super("entities", "As-you-type entities",
          "sample_mflix.entities built from sample_mflix.movies (cast, genres and titles, each with a weight), "
              + "and its \"entities_index\" search index, for the sayt deck. Runs Setup.entities against "
              + "$MONGODB_URI (or the uri argument), as in mongodb-search-as-you-type-suggest's setup.js.",
          "Setup.entities  ·  " + Setup.DATABASE + "." + Setup.ENTITIES);
      this.uri = uri;
    }

    @Override
    Check check() {
      if (uri == null) return new Check(false, "MONGODB_URI isn't set");
      String s = Setup.entitiesStatus(uri);
      return new Check(!s.startsWith("0 ") && s.endsWith("READY"), s);
    }

    @Override
    void perform(boolean force) throws Exception {
      if (uri == null) throw new IllegalStateException("MONGODB_URI isn't set (or pass a uri: bin/processcene setup entities <uri>)");
      Setup.entities(uri, force, new Setup.Progress() {
        public void step(int n, int total, String what) { EntitiesTask.this.step(n, total, what); }
        public void log(String line) { EntitiesTask.this.log(line); }
      });
    }

    @Override
    boolean canForce() {
      return true;
    }
  }

  // ---------- where the services come from ----------

  /**
   * bin/install's containers, Diego's devcontainer stack (Compose project "processcene"), or, with no Docker
   * here (the stack's app container), whatever MONGODB_URI and SOLR_URL point at.
   */
  static final class Services {
    static final String PROJECT = "processcene";
    static final String COMPOSE = "docker compose -f .devcontainer/docker-compose.yml";

    static boolean dockerHere() {
      return sh("docker", "info", "--format", "{{.ServerVersion}}") != null;
    }

    static boolean inContainer() {
      return new File("/.dockerenv").exists();
    }

    /** Are these services of the devcontainer stack running (any of them, with none given)? */
    static boolean stackRuns(String... services) {
      String out = sh("docker", "ps", "--filter", "status=running", "--filter",
          "label=com.docker.compose.project=" + PROJECT, "--format", "{{.Label \"com.docker.compose.service\"}}");
      if (out == null) return false;
      List<String> running = out.lines().map(String::trim).toList();
      if (services.length == 0) return !running.isEmpty();
      for (String s : services) if (!running.contains(s)) return false;
      return true;
    }

    /** Why bin/install shouldn't start this service here, or null if it should. */
    static String providedElsewhere(String service) {
      if (!dockerHere()) {
        return inContainer()
            ? "No Docker in this container: the devcontainer stack provides " + service + ". On the host: " + COMPOSE + " up -d"
            : "Docker isn't answering (start Docker Desktop)";
      }
      if (stackRuns(service)) {
        return "The devcontainer stack already provides " + service + " (bin/install would clash on its ports). "
            + "Reload its data with: FORCE=1 " + COMPOSE + " run --rm sample-data";
      }
      return null;
    }

    /** "answering at host:port · N movies, M search indexes" (sample_mflix.movies), or why not. No credentials shown. */
    static String mongoStatus(String uri) {
      ConnectionString cs;
      try {
        cs = new ConnectionString(uri);
      } catch (Exception e) {
        return "MONGODB_URI isn't a valid connection string";
      }
      String hosts = String.join(",", cs.getHosts());
      MongoClientSettings settings = MongoClientSettings.builder().applyConnectionString(cs)
          .applyToClusterSettings(b -> b.serverSelectionTimeout(4, TimeUnit.SECONDS)).build();
      try (MongoClient client = MongoClients.create(settings)) {
        client.getDatabase("admin").runCommand(new Document("ping", 1));
        var movies = client.getDatabase("sample_mflix").getCollection("movies");
        long docs = movies.estimatedDocumentCount();
        int indexes = 0;
        try {
          for (Document ignored : movies.listSearchIndexes()) indexes++;
        } catch (Exception e) {
          return "answering at " + hosts + "  ·  " + String.format("%,d", docs) + " movies, no Search";
        }
        return "answering at " + hosts + "  ·  " + String.format("%,d", docs) + " movies, " + indexes
            + (indexes == 1 ? " search index" : " search indexes");
      } catch (Exception e) {
        return "nothing answering at " + hosts;
      }
    }

    /** numFound of a core or collection, -1 if there's no such thing. */
    static long solrCount(String solr, String name) {
      String body = get(solr + "/" + name + "/select?q=*:*&rows=0&wt=json");
      if (body == null) return -1;
      Matcher m = Pattern.compile("\"numFound\"\\s*:\\s*(\\d+)").matcher(body);
      return m.find() ? Long.parseLong(m.group(1)) : -1;
    }
  }

  // ---------- helpers ----------

  /** A command's stdout, or null if it fails or takes more than 10 seconds. */
  static String sh(String... command) {
    try {
      Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
      String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      if (!p.waitFor(10, TimeUnit.SECONDS) || p.exitValue() != 0) return null;
      return out;
    } catch (Exception e) {
      return null;
    }
  }

  /** A URL's body if it answers 2xx within a few seconds, else null. */
  static String get(String url) {
    try {
      HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
      HttpResponse<String> r = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).build(),
          HttpResponse.BodyHandlers.ofString());
      return (r.statusCode() / 100 == 2) ? r.body() : null;
    } catch (Exception e) {
      return null;
    }
  }

  private static String clock(long ms) {
    long s = ms / 1000;
    return String.format("%d:%02d", s / 60, s % 60);
  }

  private static int stateColor(ProcessCene p, State s) {
    return switch (s) {
      case INSTALLED, DONE -> p.theme.color_by_name("accent");
      case RUNNING -> p.theme.color_by_name("blue");
      case FAILED -> p.theme.color_by_name("red");
      case NOT_INSTALLED, STOPPED -> p.theme.color_by_name("amber");
      case CHECKING -> p.theme.color_by_name("muted");
    };
  }

  private static String stateLabel(Task t) {
    return switch (t.state) {
      case CHECKING -> "CHECKING";
      case NOT_INSTALLED -> "NOT SET UP";
      case INSTALLED -> "READY";
      case RUNNING -> "RUNNING  " + Math.round(t.progress() * 100) + "%";
      case DONE -> "DONE";
      case FAILED -> "FAILED";
      case STOPPED -> "STOPPED";
    };
  }

  /** A rounded progress bar; when running with no steps known yet, a sweeping highlight instead. */
  private static void progressBar(ProcessCene p, Task t, float x, float y, float w, float h) {
    t.shown_progress += (float) (t.progress() - t.shown_progress) * 0.25f;
    p.noStroke();
    p.fill(p.theme.color_by_name("token_fill"));
    p.rect(x, y, w, h, h / 2);
    int color = stateColor(p, t.state);
    if (t.state == State.RUNNING && t.total == 0) {
      float phase = (p.millis() % 1600) / 1600f;
      float seg = w * 0.25f;
      float sx = x + (w + seg) * phase - seg;
      float left = Math.max(x, sx), right = Math.min(x + w, sx + seg);
      if (right > left) {
        p.fill(color);
        p.rect(left, y, right - left, h, h / 2);
      }
    } else if (t.shown_progress > 0.002f) {
      p.fill(color);
      p.rect(x, y, Math.max(h, w * t.shown_progress), h, h / 2);
    }
  }

  private static void chip(ProcessCene p, String text, float x, float y, int color) {
    p.theme.monoFont(p, 14);
    float w = p.textWidth(text) + 24;
    p.noFill();
    p.stroke(color);
    p.strokeWeight(1.5f);
    p.rect(x, y, w, 28, 14);
    p.noStroke();
    p.fill(color);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(text, x + 12, y + 19);
  }

  private float header(ProcessCene p, String kicker, String title) {
    if (p.theme.brand_layout) return p.theme.header(p, kicker, title) + 10;
    p.fill(p.theme.foreground);
    p.textSize(30);
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    p.text(title, p.theme.margin, 50);
    return 90;
  }

  // ---------- slides ----------

  /** Every task's status at a glance, and the prerequisites. */
  final class OverviewSlide extends BaseSlide {
    OverviewSlide() {
      super("Setup");
    }

    @Override
    public void init(ProcessCene p) {
      super.init(p);
      checkAll();
      tasks.forEach(Task::refresh);  // shown on its own (SetupDeck.overviewSlide()), no TaskSlide does it
    }

    private void checkAll() {
      docker_status = "checking...";
      Thread t = new Thread(() -> {
        String v = sh("docker", "info", "--format", "{{.ServerVersion}}");
        if (v == null) {
          docker_status = Services.inContainer() ? "none in this container (services: MONGODB_URI, SOLR_URL)"
              : "not answering (start Docker Desktop for the Docker installs)";
        } else {
          docker_status = "running, " + v.trim() + (Services.stackRuns() ? "  ·  devcontainer stack up" : "");
        }
      }, "setup-check-docker");
      t.setDaemon(true);
      t.start();
    }

    @Override
    public void keyTyped(KeyEvent event) {
      if (event.getKey() == 'r') {
        checkAll();
        tasks.forEach(Task::refresh);
      }
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = Math.max(p.theme.margin, 40);
      float top = header(p, "ProcessCene  ·  services and data for the decks", getTitle()) + 20;
      int muted = p.theme.color_by_name("muted");

      p.theme.monoFont(p, 15);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.fill(muted);
      p.text("Docker: " + docker_status + "      MONGODB_URI: "
          + (MongoDBSearchAdapter.uriFromEnv() != null ? "set" : "not set (needed for entities)"), margin, top);

      float row_h = Math.min(96, (p.height - top - 150) / Math.max(1, tasks.size())), y = top + 30;
      float w = p.width - 2 * margin;
      for (int i = 0; i < tasks.size(); i++) {
        Task t = tasks.get(i);
        p.noStroke();
        p.fill(p.theme.color_by_name("token_fill"));
        p.rect(margin, y, w, row_h - 14, 12);
        p.fill(stateColor(p, t.state));
        p.rect(margin, y, 6, row_h - 14, 12, 0, 0, 12);

        p.theme.bodyFont(p, 26);
        p.fill(p.theme.color_by_name("token_text"));
        p.text((i + 2) + "   " + t.name, margin + 24, y + 36);
        p.theme.monoFont(p, 14);
        p.fill(muted);
        p.text(MongoDarkTheme.fit(p, t.command + "  ·  " + t.status, w * 0.62f), margin + 24, y + 64);

        String label = stateLabel(t);
        p.theme.monoFont(p, 14);
        float chip_w = p.textWidth(label) + 24;
        chip(p, label, margin + w - 24 - chip_w, y + 14, stateColor(p, t.state));
        if (t.state == State.RUNNING || t.state == State.DONE) {
          progressBar(p, t, margin + w * 0.66f, y + 56, w * 0.34f - 24, 10);
        }
        y += row_h;
      }

      p.theme.monoFont(p, 14);
      p.fill(muted);
      p.text("Space / arrow: each task's screen  ·  on a task: Enter runs it, x stops it  ·  r: check again",
          margin, Math.min(y + 20, p.height - 100));
      super.draw(p, step);
    }
  }

  /** One task: what it does, its status, a progress bar and the live output of what's running. */
  final class TaskSlide extends BaseSlide {
    private final Task task;

    TaskSlide(Task task) {
      super(task.name);
      this.task = task;
    }

    @Override
    public void init(ProcessCene p) {
      super.init(p);
      task.refresh();
    }

    @Override
    public void keyTyped(KeyEvent event) {
      char k = event.getKey();
      if (k == PApplet.ENTER || k == PApplet.RETURN) {
        task.start(false);
      } else if (k == 'F' && task.canForce()) {
        // Twice within 3 seconds: forcing drops what's there
        if (System.currentTimeMillis() < task.force_armed_until) {
          task.force_armed_until = 0;
          task.start(true);
        } else {
          task.force_armed_until = System.currentTimeMillis() + 3000;
        }
      } else if (k == 'x') {
        task.stop();
      } else if (k == 'r') {
        task.refresh();
      }
    }

    @Override
    public void draw(ProcessCene p, int step) {
      float margin = Math.max(p.theme.margin, 40);
      float w = p.width - 2 * margin;
      float y = header(p, "Setup  ·  " + task.command, getTitle());
      int muted = p.theme.color_by_name("muted");
      int color = stateColor(p, task.state);

      // What it does
      p.theme.bodyFont(p, 20);
      p.fill(p.theme.foreground);
      p.textAlign(PApplet.LEFT, PApplet.TOP);
      p.text(task.description, margin, y - 6, w, 64);
      y += 70;

      // Status chip, elapsed time, status text
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      String label = stateLabel(task);
      chip(p, label, margin, y, color);
      p.theme.monoFont(p, 14);
      float after = margin + p.textWidth(label) + 40;
      if (task.state == State.RUNNING) {
        // A small spinner
        p.noFill();
        p.stroke(color);
        p.strokeWeight(3);
        float a = (p.millis() % 1000) / 1000f * PApplet.TWO_PI;
        p.arc(after + 10, y + 14, 18, 18, a, a + PApplet.PI * 1.4f);
        p.noStroke();
        after += 32;
      }
      p.fill(muted);
      String timing = (task.started > 0) ? clock(task.elapsed()) + "  ·  " : "";
      p.text(MongoDarkTheme.fit(p, timing + task.status, margin + w - after), after, y + 19);
      y += 54;

      // Progress: the step on the left, percent on the right, the bar under them
      p.theme.monoFont(p, 15);
      p.fill(p.theme.foreground);
      String step_label = (task.total > 0) ? "step " + task.step + " of " + task.total + "  ·  " + task.step_text
          : (task.state == State.RUNNING ? task.step_text : "");
      p.text(MongoDarkTheme.fit(p, step_label, w - 80), margin, y);
      if (task.state == State.RUNNING && task.total > 0) {
        String pct = Math.round(task.progress() * 100) + "%";
        p.text(pct, margin + w - p.textWidth(pct), y);
      }
      progressBar(p, task, margin, y + 12, w, 16);
      y += 48;

      // The output, newest at the bottom, with a progress meter (curl, git) redrawn in place under it
      float bottom = p.height - 110;
      p.noStroke();
      p.fill(p.theme.color_by_name("token_fill"));
      p.rect(margin, y, w, bottom - y, 12);
      p.theme.monoFont(p, 14);
      float line_h = 20;
      int fits = Math.max(1, (int) ((bottom - y - 24) / line_h));
      String meter = task.meter_line;
      List<String> lines = task.tail(meter != null ? fits - 1 : fits);
      float ly = y + 26;
      if (lines.isEmpty() && meter == null) {
        p.fill(muted);
        p.text(task.state == State.CHECKING ? "Checking..." : "Output appears here while it runs.", margin + 18, ly);
      }
      for (String line : lines) {
        p.fill(line.startsWith("FAILED") ? p.theme.color_by_name("red")
            : line.startsWith("[") ? p.theme.color_by_name("accent") : p.theme.color_by_name("token_text"));
        p.text(MongoDarkTheme.fit(p, line, w - 36), margin + 18, ly);
        ly += line_h;
      }
      if (meter != null) {
        p.fill(p.theme.color_by_name("blue"));
        p.text(MongoDarkTheme.fit(p, meter, w - 36), margin + 18, ly);
      }

      // Keys
      p.theme.monoFont(p, 14);
      p.fill(muted);
      String keys = (task.state == State.RUNNING) ? "x: stop" : "Enter: run" + (task.canForce() ? "   F twice: force (drop and rebuild)" : "") + "   r: check again";
      if (System.currentTimeMillis() < task.force_armed_until) {
        p.fill(p.theme.color_by_name("amber"));
        keys = "Press F again to drop " + Setup.DATABASE + "." + Setup.ENTITIES + " (and its search indexes) and rebuild";
      }
      p.text(keys, margin, bottom + 30);
      super.draw(p, step);
    }
  }

  public static void main(String[] args) {
    ProcessCene.run(new SetupDeck(args));
  }
}
