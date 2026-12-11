# Decisions

Append-only. Newest first. Format: date, decision, reason.

## 2026-12-11: Connection string env var is `MONGODB_URI`
Decks read `MONGODB_URI`, falling back to `ATLAS_URI` so existing shells keep working
(`MongoDBSearchAdapter.uriFromEnv()`). We say "MongoDB" rather than "Atlas" in new code
and docs. Rename your export to `MONGODB_URI` when convenient.

## 2026-12-11: Dark Atlas Galaxy theme is the default for every deck
`ProcessCene` resolves the theme in one place, so decks get the new look without edits. `-Ptheme=light`
restores the classic look and `-Ptheme=deck` keeps a deck's own choice. Reason: restyling decks one by one
would leave a mixed look until the last slide is done, and the light theme stays available as a fallback.

## 2026-12-10: Afi Gbadago joins the team
Added to the team list and the `status.md` table, with her own `people/afi.md`.
All team members now have write access to the repo.

## 2026-12-10: Keep team context in `context/`
One shared folder with a personal file per person, so nobody edits the same file.
`CLAUDE.md` only points to it, so Claude sessions start with the same picture.

## 2026-12-10: Use JDK 21, not 25
`build.gradle` pins a Java 21 toolchain. We kept it as is instead of editing it to 25,
so the repo matches upstream. The README's "tested on JDK 17" note is out of date.
