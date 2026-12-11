package org.processcene.mongodb.search;

import org.processcene.core.BaseSlide;
import org.processcene.core.ProcessCene;
import org.processcene.core.SearchEngineAdapter;
import processing.core.PApplet;

import static org.processcene.mongodb.search.MongoDarkTheme.*;

/** Title slide: headline on the left, the whole collection as a slowly turning galaxy on the right. */
public class AtlasTitleSlide extends BaseSlide {
  private final SearchEngineAdapter engine;
  private final String collection_label;
  private Galaxy galaxy;
  private int doc_count;

  public AtlasTitleSlide(String title, SearchEngineAdapter engine, String collection_label) {
    super(title);
    this.engine = engine;
    this.collection_label = collection_label;
  }

  @Override
  public void init(ProcessCene p) {
    super.init(p);
    doc_count = engine.getDocuments().size();
    galaxy = new Galaxy(p, doc_count, 1090, 400, 340, 300, 7);
  }

  @Override
  public boolean drawsOwnFooter() {
    return true;
  }

  @Override
  public void draw(ProcessCene p, int step) {
    super.draw(p, step);
    MongoDarkTheme t = (MongoDarkTheme) p.theme;

    grid(p, 48);
    galaxy.drawRotated(p, p.millis() / 60000f * PApplet.TWO_PI, 140);

    p.textAlign(PApplet.LEFT, PApplet.BASELINE);

    p.textFont(t.mono, 15);
    p.fill(GREEN);
    p.text("PROCESSCENE  ×  MONGODB ATLAS SEARCH", 80, 200);

    p.textFont(t.headline, 150);
    p.fill(GREEN);
    p.text("SEARCH,", 72, 340);
    p.text("VISUALIZED.", 72, 480);

    p.textFont(t.body, 28);
    p.fill(WHITE);
    p.text("Every dot is a movie. Every query is a question.", 80, 545);

    p.textFont(t.body, 21);
    p.fill(MUTED);
    p.text(String.format("%,d documents  ·  %s  ·  live $search", doc_count, collection_label), 80, 585);

    float pulse = 0.7f + 0.3f * PApplet.sin(p.millis() / 380f);
    p.textFont(t.mono, 15);
    p.fill(GREEN, 255 * pulse);
    p.text("PRESS SPACE  →", 80, 680);

    t.footer(p);
  }
}
