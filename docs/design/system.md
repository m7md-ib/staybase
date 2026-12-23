# Design system: Key Rack

Direction A, approved 2026-12-22. Idea: the rack of room keys behind a hotel desk. Each room is
a key tag, so staff read the whole hotel at a glance.

## Tokens
Components use these CSS variables only. Light theme only in this release.

| Token | Value | Use |
|---|---|---|
| `--color-bg` | `#eaf0ed` | Page |
| `--color-surface` | `#fbfdfc` | Panels, forms, tables |
| `--color-border` | `#bccbc4` | Decorative dividers |
| `--color-border-input` | `#6f827a` | Input outlines |
| `--color-text` | `#14251f` | Text |
| `--color-text-muted` | `#52645d` | Secondary text |
| `--color-primary` | `#17503f` | Main action, occupied room |
| `--color-on-primary` | `#ffffff` | Text on primary |
| `--color-accent` | `#a77d2d` | Key-tag ring only, never text |
| `--color-success` | `#17664b` | Available, paid |
| `--color-warning` | `#865000` | Needs cleaning, balance due |
| `--color-danger` | `#a32a22` | Errors, cancel |

- **Type:** Readex Pro for Arabic and English, stored in the project, fallback Tahoma. Sizes 14, 16,
  18, 22, 28, 36 px. Body 16 px, line height 1.65. Tabular numbers for prices, dates, rooms.
- **Space:** 4, 8, 12, 16, 24, 32, 48, 64 px. **Radius:** 6 controls, 12 panels.
- **Depth:** borders, no shadows, except menus and dialogs.
- **Motion:** 120 ms for controls, 200 ms for a room changing state. Off with reduced motion.

## Components
| Component | Rules |
|---|---|
| Button | Primary, secondary, danger. 44 px high. One primary per view. Disabled while submitting |
| Field | Label always visible, error text below, never colour alone |
| Room tag | Number, status in words, ring. Occupied is filled. Opens the room's next action |
| Stay summary | Dates, nights, total including tax. Shown at every booking step |
| Status label | Word plus colour, same wording everywhere |
| Table | Desk and reports. Becomes a list of rows below 768 px |
| Dialog | Only for cancel, refund and check-out |
| Empty state | Says what is missing and offers the next action |

Every control has hover, visible focus, disabled, loading and error states.

## Layout and language
- Guest: single column, phone first. Desk: rooms first, arrivals and requests beside them.
- `dir` is set per language. Use logical properties; phone, email and booking numbers stay LTR.
- Check at 360, 768, 1024 and 1440 px in both languages.
