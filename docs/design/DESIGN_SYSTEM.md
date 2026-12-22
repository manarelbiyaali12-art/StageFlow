# StageFlow Design System — "Ink & Flow"

**Concept:** ink on paper, and a line that moves forward. The signature motif is the **flow line** — a thin path with nodes
(●──●──○) used in the logo, the application timeline, the onboarding stepper and the pipeline.

Source of truth: `frontend/src/styles/_tokens.scss` (tokens) and `frontend/src/styles.scss` (base components).

## Logo
An "S" drawn as **one continuous stroke** ending on a filled **teal node** — a journey reaching its destination.
Component: `shared/logo.component.ts` (SVG, uses tokens so it follows dark mode). Favicon: `public/favicon.svg`.

## Color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `--sf-paper` | `#FAF9F6` | `#0B0E1A` | page background (warm off-white / night) |
| `--sf-surface` | `#FFFFFF` | `#121628` | cards |
| `--sf-ink` | `#0E1222` | `#F2F1EC` | primary text |
| `--sf-ink-3` | `#6B7085` | `#8F93A8` | secondary text |
| `--sf-primary` | `#3A36B0` Flow Indigo | `#8C88F2` | actions, links, chart series |
| `--sf-on-primary` | `#FFFFFF` | `#0B0E1A` | text on primary |
| `--sf-accent` | `#0C7D6E` Lagoon | `#3CCFB8` | matching, success of the flow, secondary chart |
| `--sf-success / warning / danger / info` | semantic | semantic | statuses (always with icon + label) |
| `--sf-border` | `#E6E4DE` | `#252A40` | 1 px hairlines |

Dark mode is a **selected** palette (own steps), not an inversion: it follows `prefers-color-scheme` unless the user toggles
(`data-theme` on `<html>`, persisted in `localStorage`, applied before first paint to avoid a flash).

Contrast targets (WCAG 2.2 AA): body text ≥ 4.5:1. White on Flow Indigo ≈ 8.6:1; dark ink on light lavender (dark mode primary button) ≈ 6.5:1.
The light accent was darkened from `#0F8F7E` to `#0C7D6E` so white text on accent buttons passes 4.5:1.

## Typography
- **Manrope** 700–800 for headings (geometric, warm, tight tracking `-0.02em` to `-0.045em` on the hero).
- **Inter** 400–600 for UI (excellent legibility, **tabular numbers** via `.tnum` for KPIs and tables).
- Scale (ratio ≈1.25): 12 · 13.5 · 15 (body) · 17.6 · 24 · 30 · 39 px; hero `clamp(2.5rem, …, 4.3rem)`.

## Space, shape, elevation
- Spacing on a 4 px grid (4, 8, 12, 16, 20, 24, 32, 48, 72).
- Radius: 6 (inputs/badges), 10 (buttons/fields), 16 (cards/dialogs), 999 (pills).
- Elevation: two diffuse shadows only; hairline borders do most of the separation work.
- Motion: 140 ms / 220 ms, `cubic-bezier(.2,.8,.2,1)`; entrance `fade-up` staggered; everything disabled under `prefers-reduced-motion`.

## Components (all in `shared/` or global classes)

| Component | Notes |
|---|---|
| Buttons `.btn` (`primary`, `accent`, `ghost`, `danger`, `sm`, `lg`, `icon`, `block`) | 38 px default height, visible focus ring `--sf-ring` |
| Fields `.input .select .textarea`, `.field`, `.hint`, `.error` | invalid+touched → red border; errors are text, not color only |
| Chips / tags / badges | `sf-status` = icon + label + tone for every application/offer/interview status |
| Cards `.card` (`hoverable`, `flat`) | 16 px radius |
| `sf-offer-card` | logo monogram, meta row, skills (must-have tinted), deadline |
| `sf-score-ring` | SVG gauge with numeric label and `aria-label` |
| `sf-match-panel` | per-criterion bars + matched/missing skills + suggestions |
| `sf-timeline` | the flow line: history + interviews in order, future events dashed |
| `sf-chart` | ECharts wrapper reading CSS tokens; single hue per chart, recessive dashed grid, tooltips, hidden data table for screen readers |
| `sf-calendar` | dependency-free month grid, keyboard-reachable events |
| Kanban (pipeline / tracker) | CDK drag-drop; illegal columns refuse the drop; placeholder + rotated preview |
| Dialogs / drawer | CDK Dialog; confirmations for every irreversible action |
| Toaster | `aria-live="polite"`, auto-dismiss |
| Command palette | Ctrl/⌘+K, combobox + listbox roles, arrow-key navigation |
| Skeletons & empty states | every list has both |

## Charts rules (data-viz)
- Form follows the job: weekly volume → bars/line, funnel → funnel, status distribution → horizontal bars, skill profile → radar.
- One hue per chart (no rainbow), 2 px lines, 4 px rounded bar ends, dashed recessive grid, no dual axes.
- Values are always available via tooltip **and** an off-screen `<table>` (`sr-only`).

## Accessibility checklist
Skip link · landmarks (`header/nav/main/aside`) · labelled inputs · `aria-current` in breadcrumbs · `role=alertdialog` for confirmations ·
keyboard-operable kanban cards (Enter opens the candidate) · focus-visible rings · color never the only signal · reduced motion respected.
