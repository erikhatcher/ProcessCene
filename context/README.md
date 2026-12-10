# Team context

Shared working notes for the E&L December Hackathon 26 project **SearchViz (TM-106)**:
dust off and vastly improve ProcessCene, an animated presentation system built on
Lucene and MongoDB Search.

Team: Erik Hatcher, Diego Freniche, Pavel Duchovny, Afi Gbadago.

## Read first
1. `status.md` — what is happening right now, blockers, next steps
2. `project.md` — goal, scope, how to run, key facts

## Layout
| Path | Purpose | Who edits |
|---|---|---|
| `status.md` | Current state of the whole project | Anyone, small edits |
| `project.md` | Goal, scope, setup, architecture pointers | Anyone, small edits |
| `decisions.md` | Dated log of decisions and why (append-only) | Anyone, append only |
| `people/<name>.md` | Personal progress log and open questions | Owner only |
| `notes/*.md` | Longer investigations (one topic per file) | Author |

## Rules
- Edit only your own `people/<name>.md`. This avoids merge conflicts.
- Newest entries go on top in logs. Date every entry (YYYY-MM-DD).
- Link from `status.md` to any note in `notes/` that others need.
- Keep secrets (connection strings, tokens) out of this folder.
