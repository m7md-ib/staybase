# Design system: Key Rack

Direction A, approved 2026-12-22. Idea: the rack of room keys behind a hotel desk. Each room is
a key tag, so staff read the whole hotel at a glance.

Refreshed 2026-12-24 as "the hotel lobby at dusk": dark green wood, brass, warm light and ivory paper.

## Tokens
Components use these CSS variables only. Light theme only in this release.

| Token | Value | Use |
|---|---|---|
| `--color-bg` | `#f4f1ea` | Page |
| `--color-surface` | `#fffdf8` | Panels, forms, key tags |
| `--color-text` | `#18231f` | Text |
| `--color-text-muted` | `#56615b` | Secondary text |
| `--color-border` | `#ddd6c8` | Decorative lines |
| `--color-border-input` | `#7d8a83` | Input outlines |
| `--color-primary` | `#1b5444` | Main action, links |
| `--color-night`, `--color-on-night` | `#0f2b25`, `#f4f1ea` | Header, front page, room board, occupied room |
| `--color-brass` | `#b98a2e` | Rings, lines, drawings. Never text on a light surface |
| `--color-brass-text` | `#8a6116` | Brass text and focus ring on light surfaces |
| `--color-brass-on-night` | `#d4a64a` | Brass on dark surfaces |
| `--color-success` | `#17664b` | Available, paid |
| `--color-warning` | `#865000` | Needs cleaning, balance due |
| `--color-danger` | `#a32a22` | Errors, cancel |

- **Type:** Readex Pro for Arabic and English, stored in the project, fallback Tahoma. Body 16 px, line height
  1.65, nothing below 13 px. Front page title 40 to 56 px. Tabular numbers for prices, dates, rooms.
- **Space:** 4, 8, 12, 16, 24, 32, 48 px. **Radius:** 6 controls, 12 panels; key tags have cut corners
  (`corner-shape`, rounded where a browser does not know it).
- **Depth:** borders. One shadow only, under the search card on the front page.
- **Motion:** 150 ms buttons, 250 ms cards, 450 ms pages and lists. CSS only, `transform` and `opacity` only, nothing
  endless. All of it sits in one `prefers-reduced-motion: no-preference` block. Page transitions and motion while
  scrolling are extras: a browser without them shows the finished page.

## Components
| Component | Rules |
|---|---|
| Button | Primary, secondary, danger. 44 px high. One primary per view. Disabled while submitting |
| Field | Label always visible, error text below, never colour alone |
| Room tag | Hangs from a rail. Number, status in words. Ivory is ready, a brass edge is reserved for today, dark is occupied, brown strip needs cleaning, dashed is out of service |
| Key card | One free room in the search: punched hole, tear line, large total, small price per night |
| Folio | Booking and invoice: stamped number, dotted lines, torn lower edge |
| Stay summary | Dates, nights, total including tax. Shown at every booking step |
| Status label | Word plus colour, same wording everywhere |
| Table | Desk and reports. Becomes a list of rows below 768 px |
| Dialog | Only for cancel, refund and check-out |
| Empty state | Line drawing from `art.html`, what is missing, and the next action |

Every control has hover, visible focus, disabled, loading and error states.

## Layout and language
- Guest: single column, phone first. Desk: rooms first, arrivals and requests beside them.
- `dir` is set per language. Use logical properties; phone, email and booking numbers stay LTR.
- Check at 360, 768, 1024 and 1440 px in both languages.
