# Demo deck: IndexOutOfBoundsException in analyzer lookup

**Status:** fixed. `Demo`: c59f3f2 (`InvertedIndexSlide` defaulted to `"Standard"`; now `"lucene.standard"`).
Remaining callers (2026-12-13, Pavel): `LuceneAnalyzer.getAnalyzer()` now also accepts `"Standard"`,
`"English"` and `"lucene.english"` (an `EnglishAnalyzer`), and throws a readable "Unknown analyzer"
error instead of index -1. `ShowAndTellPresentation` and `Season1` pass `lucene.*` names.

## Symptom
Running the default deck (`./gradlew run`, class `org.processcene.Demo`) throws while
drawing the inverted-index slide:

```
java.lang.IndexOutOfBoundsException: Index -1 out of bounds for length 3
  at org.processcene.lucene.LuceneAnalyzer.getAnalyzer(LuceneAnalyzer.java:286)
  at org.processcene.lucene.InvertedIndexSlide.draw(InvertedIndexSlide.java:58)
  at org.processcene.core.ProcessCene.draw(ProcessCene.java:139)
```

## Findings
- Reproduced on JDK 21 and JDK 25, so it is not a Java version problem.
- `FundamentalsCene` does not hit it.
- Index -1 suggests an analyzer is looked up by name or position and not found.

## Next
- Read `LuceneAnalyzer.java` around line 286 and `InvertedIndexSlide.java` line 58.
