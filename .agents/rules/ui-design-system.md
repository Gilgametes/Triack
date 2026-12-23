---
trigger: glob
globs: "**/*.tsx, **/*.jsx, **/*.ts, **/*.dart, **/*.css, **/*.scss"
description: "Visual design system and anti-slop UI guardrails for the media tracker app."
---

# Design System: Editorial Bento + Monochrome Precision

## Core Aesthetic
- Neutral matte-dark default (`#0A0A0A` canvas, `#141414` cards, `#1E1E1E` elevated surfaces, `1px solid rgba(255,255,255,0.08)` borders) plus a crisp pure-white light mode (`#F6F6F5` canvas, `#FFFFFF` cards, `#E5E5E5` hairline borders).
- Accent color is strictly restrained so media cover art stays the hero: pure white/black active pills and a single subtle signature accent (`#D9F93B` lime-volt or crisp white in dark mode; `#111111` in light mode).
- Home & Discovery: Editorial full-bleed hero carousel paired with crisp Bento cards.
- Lists, Search, & Profile: High-contrast monochrome surfaces with hairline borders.
- Title Detail pages ONLY: Render a soft, heavily blurred atmospheric backdrop sampled from the title's cover art behind translucent frosted-glass cards (`backdrop-filter: blur(24px)`, `border: 1px solid rgba(255,255,255,0.12)`).

## Typography
- Primary UI: `Plus Jakarta Sans` or `Inter` (clean geometric sans, tight tracking on headers, NO random serif mixing).
- Telemetry & KPI Numbers (ranks `#01`, streak counts, progress ratios, stats): `Doto` (dot-matrix display font) or `JetBrains Mono` with `font-variant-numeric: tabular-nums`.

## Anti-Slop Rules
- NEVER display raw API provider names (`TMDB`, `AniList`, `Metron`, `OpenLibrary`, `GoogleBooks`, `Cached`) anywhere in user-facing UI or as fallback studios.
- NEVER use awkward metadata strings (`1 Watches`, `1 Chapters`, `Runtime sum`, `Consecutive daily cadence`, `215 units`). Always pluralize properly (`1 Chapter`, `22 Episodes`, `1h 58m`).
- NEVER let the floating bottom navigation pill collide with scrollable content; always reserve bottom clearance (`110px+`) and add a subtle bottom gradient fade.
- Replace generic line/donut chart defaults with custom crisp SVG dot-matrix heatmaps and minimal segmented progress bars.
