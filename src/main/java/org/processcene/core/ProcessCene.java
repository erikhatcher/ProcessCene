package org.processcene.core;

import org.bson.Document;
import org.processcene.mongodb.search.MongoDBSearchRequest;
import org.processcene.mongodb.search.MongoDarkTheme;
import org.processcene.mongodb.search.MongoTheme;
import processing.core.PApplet;
import processing.event.KeyEvent;
import processing.event.MouseEvent;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class ProcessCene extends PApplet {
  public static int MAX_DOCS = 99;
  public String window_title_prefix = "ProcessCene";
  protected List<Slide> slides = new ArrayList<>();
  public boolean show_footer = true;
  private int current_slide_index = 0;
  public Theme theme = resolveTheme(null);
  private final KeyMap key_map = KeyMap.load();
  private final SettingsMenu menu = new SettingsMenu(key_map);

  {
    // PApplet.args stays null unless arguments follow the class name, so default it to empty;
    // decks can then read args (including in their constructors) without a null check.
    args = new String[0];
  }

  protected static void run(String name) {
    PApplet.main(new String[] { name });
  }

  protected static void run(ProcessCene presentation) {
    // presentation.args = args == null ? new String[0] : args;
    PApplet.runSketch(new String[]{presentation.getClass().getName()}, presentation);
  }

  protected static Map<String, List<SearchRequest>> load_search_request_sets(String resource_path) {
//    {
//      "<query set description>": [
//      {
//        "<query description>, eg: `text` over * (aka current Search Tester)": {
//            "text": { ... }
//        }
//      } ... ]}
    String json_string = null;
    try {
      json_string = Files.readString(Path.of(ProcessCene.getFilePathFromResources(resource_path)));
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
    Document d = Document.parse(json_string);

    Map<String, List<SearchRequest>> search_request_sets = new HashMap<>();
    for (String set_name : d.keySet()) {
      List<Document> query_set = (List<Document>) d.get(set_name);
      List<SearchRequest> search_requests = new ArrayList<>();
      for (Document query_spec : query_set) {
        // for now assume one and only one key, which is the label/name of the query operator specified in the value document
        String query_label = (String) query_spec.keySet().toArray()[0];
        System.out.println("query_label = " + query_label);
        Document query_operator = (Document) query_spec.get(query_label);
        search_requests.add(new MongoDBSearchRequest(query_label, set_name, query_operator));
      }

      search_request_sets.put(set_name, search_requests);
    }
    return search_request_sets;
  }

  /**
   * Adds a slide to the end of the presentation
   *
   * @param s Slide
   * @return this, builder-chain style
   */
  public ProcessCene add(Slide s) {
    slides.add(s);
    return this;
  }

  private String last_slide_error = null;

  // Log a slide exception once (draw() runs at 20fps, so don't repeat the same trace every frame)
  private void reportSlideError(String where, Slide slide, Exception e) {
    String signature = where + ":" + slide.getTitle() + ":" + e;
    if (!signature.equals(last_slide_error)) {
      last_slide_error = signature;
      System.err.println("Slide error in " + where + " on \"" + slide.getTitle() + "\":");
      e.printStackTrace();
    }
  }

  Slide currentSlide() {
    return slides.get(current_slide_index);
  }

  int currentSlideIndex() {
    return current_slide_index;
  }

  int slideCount() {
    return slides.size();
  }

  // ---- HTML export: Esc menu "Export to HTML", or PROCESSCENE_EXPORT=<dir> (exports, then exits) ----
  private HtmlExporter exporter;
  private CompletableFuture<File> export_folder_choice;
  private String export_message;
  private int export_message_until = -1;

  void chooseHtmlExportFolder() {
    if (export_folder_choice != null) return;
    export_folder_choice = new CompletableFuture<>();
    selectFolder("Choose a folder for the HTML export and ZIP", "htmlExportFolderSelected");
  }

  // Processing calls this on the AWT thread. Start the export on the draw thread.
  public void htmlExportFolderSelected(File folder) {
    export_folder_choice.complete(folder);
  }

  private void startSelectedExport() {
    if (export_folder_choice == null || !export_folder_choice.isDone()) return;
    File parent = export_folder_choice.join();
    export_folder_choice = null;
    if (parent == null) return;

    menu.close();
    try {
      startHtmlExport(HtmlExporter.createExportDir(this, parent), false);
    } catch (IOException e) {
      exportFinished(null, "Could not create the export folder: " + e.getMessage());
    }
  }

  /** Export the whole deck to a self-contained HTML player in `dir` (null: ~/ProcessCene Exports/...). */
  public void startHtmlExport(File dir, boolean exit_when_done) {
    if (exporter != null && !exporter.isDone()) return;
    exporter = new HtmlExporter(this, dir != null ? dir : HtmlExporter.defaultDir(this), exit_when_done);
  }

  boolean isExporting() {
    return exporter != null && !exporter.isDone();
  }

  /** Called by HtmlExporter when it is done (index == null: cancelled or failed). */
  void exportFinished(File index, String message) {
    export_message = message;
    export_message_until = millis() + 10000;
    if (index != null && System.getenv("PROCESSCENE_EXPORT") == null) {
      try {
        if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().browse(index.toURI());
      } catch (Exception e) {
        System.err.println("HtmlExporter: couldn't open a browser: " + e);
      }
    }
  }

  private void drawExportMessage() {
    if (export_message == null || millis() > export_message_until) return;
    push();
    textAlign(LEFT, CENTER);
    theme.bodyFont(this, 14);
    float w = Math.min(width - 40, textWidth(export_message) + 40), h = 40;
    float x = (width - w) / 2, y = height - h - 18;
    noStroke();
    fill(0, 200);
    rect(x, y, w, h, 10);
    fill(theme.color_by_name("accent"));
    text(export_message, x + 20, y + h / 2 - 1, w - 40, h);
    pop();
  }

  public void setSlide(int i) {
    current_slide_index = i;
    Slide current_slide = slides.get(current_slide_index);
    current_slide.setVariation(1);
    current_slide.setStep(0);
  }

  /**
   * Set the deck's theme. Which theme is actually used is decided globally (see resolveTheme), so every deck
   * gets the same look without editing it.
   */
  protected void setTheme(Theme theme) {
    this.theme = resolveTheme(theme);
  }

  /**
   * Theme choice for all decks, from -Ptheme=... (system property processcene.theme) or PROCESSCENE_THEME:
   * <ul>
   *   <li>{@code dark} (default): MongoDarkTheme, the Atlas Galaxy look</li>
   *   <li>{@code light}: MongoTheme, the classic look</li>
   *   <li>{@code deck}: whatever the deck passes to setTheme()</li>
   * </ul>
   * A deck's own instance is kept when it is already the chosen class, so deck-level tweaks
   * (e.g. MongoDarkTheme.backdrop_galaxy) still apply.
   */
  public static String themeChoice() {
    String choice = System.getProperty("processcene.theme");
    if (choice == null || choice.isBlank()) choice = System.getenv("PROCESSCENE_THEME");
    if (choice == null || choice.isBlank()) return "dark";
    choice = choice.trim().toLowerCase();
    if (!choice.equals("dark") && !choice.equals("light") && !choice.equals("deck")) {
      System.err.println("Unknown theme '" + choice + "' (expected dark, light or deck); using dark");
      return "dark";
    }
    return choice;
  }

  private static Theme resolveTheme(Theme deck_theme) {
    switch (themeChoice()) {
      case "deck":
        return (deck_theme != null) ? deck_theme : new MongoTheme();
      case "light":
        return (deck_theme != null && deck_theme.getClass() == MongoTheme.class) ? deck_theme : new MongoTheme();
      default:
        return (deck_theme instanceof MongoDarkTheme) ? deck_theme : new MongoDarkTheme();
    }
  }

  private static final Map<String, String> extracted_resources = new HashMap<>();

  /**
   * Filesystem path to a classpath resource, for Processing's loadImage/loadShape/loadFont and
   * plain file IO. Under `./gradlew run` resources are plain files and this is their path. When
   * running from the built jars (bin/processcene) they live inside a jar, so the resource is
   * copied once to a temp file (keeping its extension, which Processing uses to pick a decoder).
   */
  public static synchronized String getFilePathFromResources(String resource) {
    java.net.URL url = ProcessCene.class.getResource("/" + resource);
    if (url == null) {
      throw new IllegalArgumentException("Resource not found on classpath: " + resource);
    }
    if ("file".equals(url.getProtocol())) {
      return url.getPath();
    }

    return extracted_resources.computeIfAbsent(resource, r -> {
      String name = r.substring(r.lastIndexOf('/') + 1);
      int dot = name.lastIndexOf('.');
      String suffix = dot >= 0 ? name.substring(dot) : null;
      try (java.io.InputStream in = url.openStream()) {
        Path tmp = Files.createTempFile("processcene-", suffix);
        tmp.toFile().deleteOnExit();
        Files.copy(in, tmp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return tmp.toString();
      } catch (IOException e) {
        throw new RuntimeException("Couldn't extract resource " + r, e);
      }
    });
  }

  @Override
  public void settings() {
    size(1500, 820);
    // Processing 4.4.8+ already defaults to this (2 on Retina screens: crisp text, screenshots at
    // twice the window size), but warns at startup unless a sketch chooses explicitly.
    pixelDensity(displayDensity());
  }

  @Override
  public void setup() {
    frameRate(20);

    theme.init(this);
    slides.forEach(s -> {
      // Untitled slides (e.g. LoveLuceneSlide) log their class name instead of "null"
      String name = (s.getTitle() != null) ? s.getTitle() : s.getClass().getSimpleName();
      System.out.println(" ===> " + name + " initializing...  ");
      long start = System.currentTimeMillis();
      s.init(this);
      long end = System.currentTimeMillis();
      System.out.println(" ===> " + name + " initialized: " + (end - start) + "ms");
    });

    fill(theme.foreground);

    String export_dir = System.getenv("PROCESSCENE_EXPORT");
    if (export_dir != null && !export_dir.isBlank()) startHtmlExport(new File(export_dir), true);

//    org.processcene.core.TableOfContentsSlide toc_slide = new org.processcene.core.TableOfContentsSlide(slides, toc_bullet_image, this);
//    slides.add(1, toc_slide);
//
//    boolean inject_toc_guide = true;
//    if (inject_toc_guide) {
//      List<org.processcene.core.Slide> updated_slides = new ArrayList<>();
//      for (int i = 0; i < slides.size(); i++) {
//        org.processcene.core.Slide this_content_slide = slides.get(i);
//
//        // Inject tracking ToC slide before every slide that appears on the ToC
//        if (this_content_slide.getShowOnTOC() && !(this_content_slide instanceof org.processcene.core.TableOfContentsSlide)) {
//          updated_slides.add(new org.processcene.core.TableOfContentsSlide(slides,toc_bullet_image,i,this));
//        }
//
//        updated_slides.add(this_content_slide);
//      }
//
//      slides = updated_slides;
//    }
  }

  @Override
  public void draw() {
    startSelectedExport();
    if (isExporting()) {
      // no hover effects in an export: park the mouse far off the slide
      mouseX = pmouseX = -10000;
      mouseY = pmouseY = -10000;
    }
    background(theme.background);
    theme.drawBackdrop(this);

    Slide current_slide = slides.get(current_slide_index);
    int step = current_slide.getCurrentStep();
    int number_of_steps = current_slide.getNumberOfSteps();
    String title = (current_slide.getTitle() != null) ? current_slide.getTitle() : "";

    // An exception escaping draw() kills Processing's animation thread and freezes the
    // window (keys stop working). Show the error on the slide instead and keep running.
    push();
    try {
      current_slide.draw(this, step);
    } catch (Exception e) {
      reportSlideError("draw", current_slide, e);
      fill(theme.error_color);
      text("Slide error: " + e, 50, 50);
    }
    pop();

    // Draw the Footer
    if ((current_slide_index > 0) && show_footer && !current_slide.drawsOwnFooter() && !theme.drawFooter(this, current_slide, current_slide_index, slides.size())) {
      String slide_counter = current_slide_index + 1 + "/" + slides.size();
      text(slide_counter, width - textWidth(slide_counter) - 10, height - textDescent());
      String slide_title = title;
      text(slide_title, (width - textWidth(slide_title)) / 2, height - textDescent());

      if (number_of_steps > 0) {
        String step_text = "Step: " + step + "/" + number_of_steps;
        text(step_text, width - textWidth(step_text) - 10, height - 2 * (textAscent()));
      }

      if (current_slide.getNumberOfVariations() > 0) {
        String variation_text = "Variation: " + current_slide.getCurrentVariation() + "/" + current_slide.getNumberOfVariations();
        text(variation_text, width - textWidth(variation_text) - 10, height - 3 * (textAscent()));
      }

      if (theme.footer_logo != null) {
        image(theme.footer_logo, 10, height - theme.footer_logo.height - 2);
      }
    }

    if (isExporting()) {
      exporter.frame();          // capture the slide before anything is drawn over it
      if (isExporting()) exporter.drawOverlay();
      return;
    }

    menu.draw(this);
    if (current_slide_index == 0 && menu_shot_file == null && tour_dir == null) menu.drawHint(this);
    drawExportMessage();

    menuShot();
    tour();
  }

  /**
   * Move forward one step; at the end of a slide's steps go to its next variation, then the next slide.
   * This is what the spacebar does.
   *
   * @return false when already at the very end of the deck
   */
  public boolean advance() {
    Slide current_slide = slides.get(current_slide_index);
    if (current_slide.getCurrentStep() < current_slide.getNumberOfSteps()) {
      current_slide.setStep(current_slide.getCurrentStep() + 1);
    } else if (current_slide.getCurrentVariation() < current_slide.getNumberOfVariations()) {
      current_slide.setVariation(current_slide.getCurrentVariation() + 1);
    } else if (current_slide_index < slides.size() - 1) {
      setSlide(current_slide_index + 1);
    } else {
      return false;
    }
    return true;
  }

  // ---- menu shot: PROCESSCENE_MENU_SHOT=/some/file.png opens the key bindings screen, saves a PNG, then exits ----
  private final String menu_shot_file = System.getenv("PROCESSCENE_MENU_SHOT");
  private int menu_shot_due = -1;

  private void menuShot() {
    if (menu_shot_file == null) return;
    if (menu_shot_due < 0) {
      menu_shot_due = millis() + 2500; // let the first slide settle
    } else if (millis() >= menu_shot_due) {
      if (!menu.isOpen()) {
        if ("menu".equals(System.getenv("PROCESSCENE_MENU_SHOT_SCREEN"))) menu.open(); else menu.openKeys();
        menu_shot_due = millis() + 800; // one frame with the menu up, then capture
      } else {
        saveFrame(menu_shot_file);
        exit();
      }
    }
  }

  // ---- tour mode: PROCESSCENE_TOUR=/some/dir walks every slide/variation/step, saves a PNG of each, then exits ----
  private final String tour_dir = System.getenv("PROCESSCENE_TOUR");
  private int tour_shot = 0;
  private int tour_due = -1;

  private void tour() {
    if (tour_dir == null) return;
    if (tour_due < 0) {
      tour_due = millis() + 1500; // let animations settle
      return;
    }
    if (millis() < tour_due) return;
    Slide s = slides.get(current_slide_index);
    saveFrame(tour_dir + String.format("/tour-%03d-slide%02d-v%d-step%d.png",
        tour_shot++, current_slide_index, s.getCurrentVariation(), s.getCurrentStep()));
    tour_due = -1;
    if (!advance()) exit();
  }

  /** Move back one step; at the start of a slide's steps go to the previous variation, then the previous slide. */
  public boolean retreat() {
    Slide current_slide = slides.get(current_slide_index);
    if (current_slide.getCurrentStep() > 0) {
      current_slide.setStep(current_slide.getCurrentStep() - 1);
    } else if (current_slide.getCurrentVariation() > 1) {
      current_slide.setVariation(current_slide.getCurrentVariation() - 1);
    } else if (current_slide_index > 0) {
      setSlide(current_slide_index - 1);
    } else {
      return false;
    }
    return true;
  }

  /** What each navigation action does. Which keys trigger them is up to the KeyMap (Esc menu). */
  private void perform(KeyMap.Action action) {
    Slide current_slide = slides.get(current_slide_index);
    switch (action) {
      // Move forward one step at a time, advance slide when at end
      case NEXT:
        advance();
        break;

      // Mirror of NEXT
      case PREV:
        retreat();
        break;

      // Advance to next slide, skipping any remaining steps of current slide
      case NEXT_SLIDE:
        if (current_slide_index < slides.size() - 1) {
          setSlide(current_slide_index + 1);
        }
        break;

      // move to initial step of previous slide
      case PREV_SLIDE:
        if (current_slide_index > 0) {
          setSlide(current_slide_index - 1);
        }
        break;

      case NEXT_STEP:
        if (current_slide.getCurrentStep() < current_slide.getNumberOfSteps()) {
          current_slide.setStep(current_slide.getCurrentStep() + 1);
        }
        break;

      case PREV_STEP:
        if (current_slide.getCurrentStep() > 0) {
          current_slide.setStep(current_slide.getCurrentStep() - 1);
        }
        break;

      case NEXT_VARIATION:
        if (current_slide.getCurrentVariation() < current_slide.getNumberOfVariations()) {
          current_slide.setVariation(current_slide.getCurrentVariation() + 1);
        }
        break;

      case PREV_VARIATION:
        if (current_slide.getCurrentVariation() > 1) {
          current_slide.setVariation(current_slide.getCurrentVariation() - 1);
        }
        break;

      case TOGGLE_FOOTER:
        show_footer = !show_footer;
        break;

      case FIRST_SLIDE:
        setSlide(0);
        break;

      case TOC:
        // Wherever this deck put its table of contents; slide 1 only for decks that have none
        int toc_index = 1;
        for (int i = 0; i < slides.size(); i++) {
          if (slides.get(i) instanceof TableOfContentsSlide) {
            toc_index = i;
            break;
          }
        }
        if (toc_index < slides.size()) setSlide(toc_index);
        break;

      case MENU:
        menu.open();
        break;
    }
  }

  /**
   * Non-character keys (arrows, Page Up/Down, Home/End) and Esc arrive here; ordinary characters come
   * through keyTyped. Esc opens the menu, and is closed off from Processing's default of quitting.
   */
  @Override
  public void keyPressed(KeyEvent event) {
    char pressed = event.getKey();
    if (menu_shot_file != null) { key = 0; return; }  // screenshot mode ignores the keyboard

    if (isExporting()) {
      if (pressed == ESC) { key = 0; exporter.cancel(); }
      return;
    }

    if (pressed == ESC) {
      key = 0;  // Processing exits on Esc unless the key is zeroed during keyPressed
      if (menu.isOpen()) menu.back(); else menu.open();
      return;
    }

    if (menu.isOpen()) {
      menu.keyPressed(this, event);
      return;
    }

    if (pressed == CODED) {
      KeyMap.Action action = key_map.actionFor(KeyMap.tokenForCode(event.getKeyCode()));
      if (action != null) perform(action);
    }
  }

  @Override
  public void keyTyped(KeyEvent event) {
    char typed = event.getKey();
    if (menu_shot_file != null || isExporting()) return;
    if (typed == ESC) return;  // handled in keyPressed

    if (menu.isOpen()) {
      menu.keyTyped(event);
      return;
    }

    Slide current_slide = slides.get(current_slide_index);

    KeyMap.Action action = key_map.actionFor(KeyMap.tokenForChar(typed));
    if (action != null) {
      perform(action);
    } else if (typed >= '1' && typed <= '9') {
      // Move to step 0 of Nth slide that isn't hidden
      int n = typed - '0';  // 1-based among slides shown on the TOC; no such slide: stay put
      int main_slides_encountered = 0;
      for (int i = 0; i < slides.size(); i++) {
        if (slides.get(i).getShowOnTOC()) {
          main_slides_encountered++;
          if (n == main_slides_encountered) {
            setSlide(i);  // resets the slide we land on (variation 1, step 0)
            break;
          }
        }
      }
    } else {
      current_slide.keyTyped(event);
    }
  }

  @Override
  public void mouseClicked(MouseEvent event) {
    if (menu.isOpen() || isExporting()) return;
    Slide current_slide = slides.get(current_slide_index);
    try {
      current_slide.mouseClicked(event);
    } catch (Exception e) {
      reportSlideError("mouseClicked", current_slide, e);
    }
  }
}
