package org.processcene.example;

import org.processcene.core.BulletPointsSlide;
import org.processcene.core.ProcessCene;

public class HelloPresentation extends ProcessCene {

  public HelloPresentation(String[] args) {
    add(new BulletPointsSlide("Hello, ProcessCene", args));

    for (String s : args) {
      add(new MySlide(s));
    }
  }

  public static void main(String[] args) {
    ProcessCene.run(new HelloPresentation(args));
  }
}
