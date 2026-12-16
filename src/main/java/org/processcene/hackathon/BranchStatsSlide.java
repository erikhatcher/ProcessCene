package org.processcene.hackathon;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import processing.core.PApplet;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The week on a branch, live from git: commits per day stacked by author (bars grow in), plus totals
 * (commits, merged PRs, files changed, lines added/removed). Read once in init() from the repo
 * bin/processcene runs in; without git it says so instead.
 */
public class BranchStatsSlide extends BaseSlide {
  private final String kicker;
  private final String range;
  private final Map<String, String> aliases;

  private final TreeMap<String, Map<String, Integer>> by_day = new TreeMap<>();  // day -> author -> commits
  private final Map<String, Integer> by_author = new LinkedHashMap<>();
  private int commits, merges;
  private String shortstat = "";
  private String error;
  private int start_ms = -1, last_frame = -10;

  /**
   * @param range   a git revision range, e.g. "main..HEAD"
   * @param aliases git author name to display name, for people who commit under a handle
   */
  public BranchStatsSlide(String title, String kicker, String range, Map<String, String> aliases) {
    super(title);
    this.kicker = kicker;
    this.range = range;
    this.aliases = aliases;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    try {
      for (String line : git("log", "--no-merges", range, "--format=%ad|%an", "--date=short")) {
        String[] parts = line.split("\\|", 2);
        if (parts.length < 2) continue;
        String who = aliases.getOrDefault(parts[1], parts[1]);
        by_day.computeIfAbsent(parts[0], d -> new LinkedHashMap<>()).merge(who, 1, Integer::sum);
        by_author.merge(who, 1, Integer::sum);
        commits++;
      }
      merges = git("log", "--merges", "--oneline", range).size();
      List<String> stat = git("diff", "--shortstat", range.replace("..", "..."));
      shortstat = stat.isEmpty() ? "" : stat.get(0).trim();
      if (commits == 0) error = "No commits in " + range;
    } catch (Exception e) {
      error = "git: " + e.getMessage();
    }
  }

  private static List<String> git(String... args) throws Exception {
    List<String> cmd = new ArrayList<>();
    cmd.add("git");
    cmd.addAll(List.of(args));
    ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
    pb.directory(new File(System.getProperty("processcene.root", ".")));
    Process proc = pb.start();
    List<String> out = new ArrayList<>();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
      for (String line; (line = r.readLine()) != null; ) out.add(line);
    }
    if (proc.waitFor() != 0) throw new Exception(out.isEmpty() ? "exit " + proc.exitValue() : out.get(0));
    return out;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    if (p.frameCount - last_frame > 2) start_ms = p.millis();
    last_frame = p.frameCount;
    float margin = p.theme.margin;
    float top = p.theme.header(p, kicker, getTitle()) + 30;
    if (error != null) {
      p.theme.bodyFont(p, 22);
      p.fill(p.theme.error_color);
      p.text(error, margin, top + 40);
      super.draw(p, step);
      return;
    }

    int[] palette = {p.theme.color_by_name("green"), p.theme.color_by_name("blue"), p.theme.color_by_name("purple"),
        p.theme.color_by_name("amber"), p.theme.color_by_name("lime"), p.theme.color_by_name("red")};
    List<String> authors = new ArrayList<>(by_author.keySet());
    authors.sort((a, b) -> by_author.get(b) - by_author.get(a));

    // Totals across the top
    String[][] totals = {{String.valueOf(commits), "commits"}, {String.valueOf(merges), "merges (PRs)"},
        {String.valueOf(authors.size()), "people"}, {String.valueOf(by_day.size()), "days"}};
    float tx = margin;
    for (String[] t : totals) {
      p.theme.bodyFont(p, 54);
      p.fill(p.theme.color_by_name("accent"));
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.text(t[0], tx, top + 50);
      float vw = p.textWidth(t[0]);
      p.theme.bodyFont(p, 18);
      p.fill(p.theme.color_by_name("muted"));
      p.text(t[1], tx + vw + 10, top + 50);
      tx += vw + p.textWidth(t[1]) + 70;
    }
    p.theme.monoFont(p, 15);
    p.fill(p.theme.color_by_name("muted"));
    p.text(range + "   " + shortstat, margin, top + 84);

    // Commits per day, stacked by author
    float chart_x = margin, chart_y = top + 120, chart_w = p.width - 2 * margin - 260, chart_h = p.height - chart_y - 150;
    int max = 1;
    for (Map<String, Integer> day : by_day.values()) max = Math.max(max, day.values().stream().mapToInt(i -> i).sum());
    int days = by_day.size();
    float slot = chart_w / days, bar_w = Math.min(90, slot * 0.6f);
    int i = 0;
    for (Map.Entry<String, Map<String, Integer>> day : by_day.entrySet()) {
      float grow = Math.max(0, Math.min(1, (p.millis() - start_ms - i * 120) / 700f));
      grow = 1 - (1 - grow) * (1 - grow) * (1 - grow);
      float bx = chart_x + i * slot + (slot - bar_w) / 2, by = chart_y + chart_h;
      int total = 0;
      for (String a : authors) {
        int c = day.getValue().getOrDefault(a, 0);
        if (c == 0) continue;
        float h = chart_h * c / max * grow;
        p.noStroke();
        p.fill(palette[authors.indexOf(a) % palette.length]);
        p.rect(bx, by - h, bar_w, h);
        by -= h;
        total += c;
      }
      p.theme.monoFont(p, 15);
      p.fill(p.theme.foreground, 255 * grow);
      p.textAlign(PApplet.CENTER, PApplet.BASELINE);
      p.text(String.valueOf(total), bx + bar_w / 2, by - 8);
      p.fill(p.theme.color_by_name("muted"));
      p.text(day.getKey().substring(5), bx + bar_w / 2, chart_y + chart_h + 24);
      i++;
    }
    p.stroke(p.theme.color_by_name("line"));
    p.line(chart_x, chart_y + chart_h, chart_x + chart_w, chart_y + chart_h);
    p.noStroke();

    // Legend: authors and their counts
    float ly = chart_y + 20, lx = chart_x + chart_w + 40;
    for (String a : authors) {
      p.fill(palette[authors.indexOf(a) % palette.length]);
      p.rect(lx, ly - 14, 16, 16, 3);
      p.theme.bodyFont(p, 20);
      p.fill(p.theme.foreground);
      p.textAlign(PApplet.LEFT, PApplet.BASELINE);
      p.text(a, lx + 28, ly);
      p.theme.monoFont(p, 15);
      p.fill(p.theme.color_by_name("muted"));
      p.text(by_author.get(a) + " commits", lx + 28, ly + 22);
      ly += 60;
    }
    p.textAlign(PApplet.LEFT, PApplet.BASELINE);
    super.draw(p, step);
  }
}
