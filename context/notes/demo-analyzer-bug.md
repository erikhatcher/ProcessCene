# Demo deck: IndexOutOfBoundsException in analyzer lookup

**Status:** fixed in c59f3f2 (2026-12-11, Erik)

**Cause:** `InvertedIndexSlide` defaulted to the analyzer name `"Standard"`, but `LuceneAnalyzer`
only had `lucene.keyword`, `lucene.standard` and `StandardNGram`. The lookup by name returned
index -1, hence the exception. `InvertedIndexSlide` now takes a shared `LuceneAnalyzer` and uses its
names.

**Related:** `ShowAndTellPresentation` hit the same thing with "Standard"/"English". The names became
`lucene.*`, and `LuceneAnalyzer.addAnalyzer(name, analyzer)` lets `InvertedIndexSlide` carry its own
`lucene.english` (9305894). That deck has since been deleted; its slides are in `Demo`. Pavel's PR #7
(accept "Standard"/"English" in `LuceneAnalyzer`) was closed 2026-12-15 as no longer needed.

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
- Nothing; kept for the record.
