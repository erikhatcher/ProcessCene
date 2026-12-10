# Decisions

Append-only. Newest first. Format: date, decision, reason.

## 2026-12-10: Afi Gbadago joins the team
Added to the team list and the `status.md` table, with her own `people/afi.md`.
All team members now have write access to the repo.

## 2026-12-10: Keep team context in `context/`
One shared folder with a personal file per person, so nobody edits the same file.
`CLAUDE.md` only points to it, so Claude sessions start with the same picture.

## 2026-12-10: Use JDK 21, not 25
`build.gradle` pins a Java 21 toolchain. We kept it as is instead of editing it to 25,
so the repo matches upstream. The README's "tested on JDK 17" note is out of date.
