package org.processcene.core;

import org.bson.Document;
import org.processcene.mongodb.search.MongoDBSearchRequest;
import org.processcene.mongodb.search.MongoDarkTheme;
import org.processcene.mongodb.search.MongoTheme;
import processing.core.PApplet;
import processing.event.KeyEvent;
import processing.event.MouseEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProcessCene extends PApplet {
  public static int MAX_DOCS = 99;
  public String window_title_prefix = "ProcessCene";
  protected List<Slide> slides = new ArrayList<>();
  public boolean show_footer = true;
  private int current_slide_index = 0;
  public Theme theme = resolveTheme(null);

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

  @Override
  public void keyTyped(KeyEvent event) {
    Slide current_slide = slides.get(current_slide_index);

    char key = event.getKey();

//    int modifiers = event.getModifiers();
//    int keyCode = event.getKeyCode();
//    boolean ctrl = event.isControlDown();
//    boolean alt = event.isAltDown();
//    boolean meta = event.isMetaDown();
//
//    System.out.print("keyTyped: " + modifiers + " " + keyCode + " ");
//    System.out.print((ctrl) ? "Ctrl-" : "");
//    System.out.print((alt) ? "Alt-" : "");
//    System.out.print((meta) ? "Meta-" : "");
//    System.out.println(key);

    switch (key) {
      // Move forward one step at a time, advance slide when at end
      case ' ':
        advance();
        break;

      // Advance to next slide, skipping any remaining steps of current slide
      case '\\':
        if (current_slide_index < slides.size() - 1) {
          setSlide(current_slide_index + 1);
        }
        break;

      // move to initial step of previous slide
      case ']':
        if (current_slide_index > 0) {
          setSlide(current_slide_index - 1);
        }
        break;

      // next step
      case '[':
        if (current_slide.getCurrentStep() < current_slide.getNumberOfSteps()) {
          current_slide.setStep(current_slide.getCurrentStep() + 1);
        }
        break;

      // previous step
      case '\'':
        if (current_slide.getCurrentStep() > 0) {
          current_slide.setStep(current_slide.getCurrentStep() - 1);
        }
        break;

      // next variation
      case '=':
        if (current_slide.getCurrentVariation() < current_slide.getNumberOfVariations()) {
          current_slide.setVariation(current_slide.getCurrentVariation() + 1);
        }
        break;

      // previous variation
      case '-':
        if (current_slide.getCurrentVariation() > 1) {
          current_slide.setVariation(current_slide.getCurrentVariation() - 1);
        }
        break;

      case 'f':
        show_footer = !show_footer;
        break;

      case '0':
        setSlide(0);
        break;

      case 't':
        setSlide(1);
        break;

      default:
        // Move to step 0 of Nth slide that isn't hidden
        if (key >= '1' && key <= '9') {
          int n = key - '0';  // 1-based among slides shown on the TOC; no such slide: stay put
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
        break;
    }
  }

  @Override
  public void mouseClicked(MouseEvent event) {
    Slide current_slide = slides.get(current_slide_index);
    try {
      current_slide.mouseClicked(event);
    } catch (Exception e) {
      reportSlideError("mouseClicked", current_slide, e);
    }
  }
}
