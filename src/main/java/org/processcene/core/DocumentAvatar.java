package org.processcene.core;

import processing.core.PApplet;
import processing.core.PImage;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class DocumentAvatar {
  public int id;
  public String type;
  public String title;
  public Map<String, Object> document;

  public boolean on = false;
  public int position;
  public float score = 0.0f;

  public int x;
  public int y;

  // coordinates constructed at
  public int home_x;
  public int home_y;
  public String explain;

  public DocumentAvatar(Map<String, Object> doc, int x, int y) {
    id = (Integer) doc.get("id");
    title = (String) doc.get("title");
    type = (String) doc.get("type");

    document = doc;
    this.x = x;
    this.y = y;
    home_x = x;
    home_y = y;
  }

  public DocumentAvatar(Map<String, Object> doc) {
    this(doc, 0, 0);
  }

  public void jiggle() {
    x += ThreadLocalRandom.current().nextInt(-2, 3);
    y += ThreadLocalRandom.current().nextInt(-2, 3);
  }

  /**
   * Draw myself in my current coordinates
   *
   * @param p
   */
  public void draw(ProcessCene p) {
    draw(p, x, y);
  }

  public void print() {
    System.out.println("Doc " + id + ": " + (on ? " ON" : "OFF") + " (" + x + "," + y + ")");
  }

  /**
   * Draw a copy of myself at the specified screen coordinates
   *
   * @param p
   * @param x
   * @param y
   */
  public void draw(ProcessCene p, float x, float y) {
    if (p.theme.brand_layout) {
      drawBadge(p, x, y);
      return;
    }
    PImage doc_image;
    if (id > 9) {
      doc_image = on ? p.theme.doc_img_inverted : p.theme.doc_img;
    } else {
      doc_image = on ? p.theme.number_images_inverted[id] : p.theme.number_images[id];
    }
    p.image(doc_image, x, y);

    p.text(title, x, y);
  }

  /** Branded avatar: a 30px round badge with the doc id, filled with the accent color when "on". */
  public void drawBadge(ProcessCene p, float x, float y) {
    p.push();
    p.strokeWeight(1.5f);
    p.stroke(on ? p.theme.color_by_name("accent") : p.theme.color_by_name("token_stroke"));
    p.fill(on ? p.theme.color_by_name("accent") : p.theme.color_by_name("token_fill"));
    p.circle(x + 15, y + 15, 30);
    p.noStroke();
    p.theme.monoFont(p, 14);
    p.fill(on ? p.theme.background : p.theme.foreground);
    p.textAlign(PApplet.CENTER, PApplet.CENTER);
    p.text("d" + id, x + 15, y + 14);
    p.pop();
  }

  public void draw_as_doc(ProcessCene p) {
//    PImage doc_image = on ? p.theme.doc_img_inverted : p.theme.doc_img;
    p.push();
    PImage doc_image;
    if (position > 9 || position <= 0) {
      doc_image = on ? p.theme.doc_img_inverted : p.theme.doc_img;
    } else {
      doc_image = on ? p.theme.number_images_inverted[position] : p.theme.number_images[position];
    }
    p.image(doc_image, x, y);

    p.stroke(p.theme.color_by_name("spring_green"));
    p.strokeWeight(5.0f);
    p.noFill();

    p.pop();
    // if (on) p.circle(x+doc_image.width/2,y+doc_image.height/2, doc_image.width);
  }
}
