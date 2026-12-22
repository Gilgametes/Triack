---
version: alpha
name: Triack Screening Room
description: An OLED-obsidian visual world combining flat multi-step charcoal elevation, hairline list segmentation, edge-to-edge media artwork stages, and tabular editorial telemetry.
colors:
  canvas: "#08080A"
  surface-lowest: "#0D0D11"
  surface-1: "#101014"
  surface-2: "#17171D"
  surface-3: "#202028"
  hairline: "#22222B"
  hairline-subtle: "#191920"
  ink-primary: "#F3F1EC"
  ink-secondary: "#A3A6B2"
  ink-tertiary: "#8A8D9A"
  primary: "#DEC078"
  on-primary: "#08080A"
  action-ivory: "#F3F1EC"
  on-action: "#08080A"
  semantic-emerald: "#54BE8D"
  semantic-crimson: "#DF6B77"
  chrome-frosted: "#121217"
typography:
  metric-editorial:
    fontFamily: Bodoni Moda
    fontSize: 44px
    lineHeight: 46px
    fontWeight: 600
    letterSpacing: -1.2px
  display-editorial:
    fontFamily: Bodoni Moda
    fontSize: 32px
    lineHeight: 36px
    fontWeight: 600
    letterSpacing: -0.6px
  page-title:
    fontFamily: Schibsted Grotesk
    fontSize: 28px
    lineHeight: 32px
    fontWeight: 700
    letterSpacing: -0.7px
  section-heading:
    fontFamily: Schibsted Grotesk
    fontSize: 18px
    lineHeight: 24px
    fontWeight: 600
    letterSpacing: -0.3px
  row-title:
    fontFamily: Schibsted Grotesk
    fontSize: 15px
    lineHeight: 20px
    fontWeight: 600
    letterSpacing: -0.1px
  body:
    fontFamily: Schibsted Grotesk
    fontSize: 14px
    lineHeight: 21px
    fontWeight: 400
    letterSpacing: 0px
  meta:
    fontFamily: Schibsted Grotesk
    fontSize: 13px
    lineHeight: 18px
    fontWeight: 500
    letterSpacing: 0px
  caption:
    fontFamily: Schibsted Grotesk
    fontSize: 12px
    lineHeight: 16px
    fontWeight: 500
    letterSpacing: 0.1px
  metric-medium:
    fontFamily: Schibsted Grotesk
    fontSize: 26px
    lineHeight: 30px
    fontWeight: 600
    letterSpacing: -0.5px
rounded:
  none: 0px
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 22px
  pill: 9999px
spacing:
  xxs: 4px
  xs: 8px
  sm: 12px
  md: 16px
  lg: 20px
  xl: 28px
  section: 32px
motion:
  state-change:
    duration: 140ms
    delay: 0ms
    timingFunction: cubic-bezier(0.22, 1, 0.36, 1)
  surface-enter:
    duration: 280ms
    delay: 0ms
    timingFunction: cubic-bezier(0.16, 1, 0.3, 1)
  surface-exit:
    duration: 180ms
    delay: 0ms
    timingFunction: cubic-bezier(0.4, 0, 1, 1)
components:
  app-canvas:
    backgroundColor: "{colors.canvas}"
    textColor: "{colors.ink-primary}"
  primary-action:
    backgroundColor: "{colors.action-ivory}"
    textColor: "{colors.on-action}"
    typography: "{typography.row-title}"
    rounded: "{rounded.pill}"
    padding: 16px
  swipe-thumb:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.caption}"
    rounded: "{rounded.pill}"
  grouped-panel:
    backgroundColor: "{colors.surface-1}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.lg}"
    padding: 16px
  raised-control:
    backgroundColor: "{colors.surface-2}"
    textColor: "{colors.ink-secondary}"
    rounded: "{rounded.md}"
  nested-track:
    backgroundColor: "{colors.surface-3}"
    textColor: "{colors.ink-tertiary}"
    rounded: "{rounded.pill}"
  poster-well:
    backgroundColor: "{colors.surface-lowest}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.sm}"
  filter-pill-active:
    backgroundColor: "{colors.action-ivory}"
    textColor: "{colors.on-action}"
    typography: "{typography.caption}"
    rounded: "{rounded.pill}"
    padding: 12px
  filter-pill-idle:
    backgroundColor: "{colors.surface-1}"
    textColor: "{colors.ink-secondary}"
    typography: "{typography.caption}"
    rounded: "{rounded.pill}"
    padding: 12px
  floating-dock:
    backgroundColor: "{colors.chrome-frosted}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.pill}"
  row-divider:
    backgroundColor: "{colors.hairline-subtle}"
    height: 1px
  panel-border:
    backgroundColor: "{colors.hairline}"
    height: 1px
  status-complete:
    backgroundColor: "{colors.semantic-emerald}"
    textColor: "{colors.on-action}"
  status-destructive:
    backgroundColor: "{colors.surface-1}"
    textColor: "{colors.semantic-crimson}"
---

## Overview

Triack is a multi-format archive and tracking instrument built around an OLED screening room canvas. Surfaces step quietly from true matte obsidian up through neutral slate-charcoal planes, letting poster photography and crisp typography lead while reserving warm brushed brass solely for active focus, swipe progression, and chart emphasis.

## Colors

- **Obsidian base**: Keep `{colors.canvas}` uninterrupted behind scrolling feeds and lists without ambient gradient blobs behind headers.
- **Artwork atmosphere**: Extract dominant hues exclusively on media detail views where actual cover artwork anchors the top bleed scrim.
- **Accents with restraint**: Spend `{colors.primary}` on interactive progress indicators, primary scrubbing controls, and trend lines; spend `{colors.action-ivory}` on active navigation selection, filter pills, and primary confirmation actions.
- **Semantic states**: Restrict `{colors.semantic-emerald}` to completed items and verified source connections, and restrict `{colors.semantic-crimson}` to destructive warnings and error states.

## Typography

- **Dual voice discipline**: Use Schibsted Grotesk across navigation, titles, controls, lists, and labels for effortless legibility; reserve Bodoni Moda strictly for featured hero telemetry numerals and typographic cover plates when artwork is absent.
- **Tabular figures**: Enable OpenType `tnum` on all counters, episode indices, completion percentages, chart axes, and streak readouts so animated number transitions never shift layout width.

## Layout

- **Editorial list cadence**: Pair horizontal 2:3 spotlight poster rails for active items with hairline-divided grouped rows for full collections rather than wrapping every item in an isolated heavy card box.
- **Edge-to-edge scrolling**: Respect status bar, navigation bar, and IME insets while keeping scrollable lists free behind translucent floating bottom chrome.
- **Touch targets**: Enforce at least 48 dp minimum tap size on every interactive icon, row action pill, chapter tile, and chart slice selector.

## Elevation & Depth

- **Flat tonal hierarchy**: Step elevation cleanly through `{colors.canvas}`, `{colors.surface-1}`, `{colors.surface-2}`, and `{colors.surface-3}` paired with subtle 1px `{colors.hairline}` borders where needed.
- **No decorative glow**: Never place zero-offset colored border halos or radial header spotlights around standard dashboard cards or search items.

## Shapes

- **Hierarchical corners**: Use sharp-clean 8 dp corners on portrait posters and chapter tiles, 16 dp corners on grouped telemetry containers, and continuous capsules for primary actions and filter tabs.

## Voice & Content Strategy

- **Tone of voice**: Quiet, direct, and utility-first. Avoid marketing superlatives, exclamation marks, or promotional badges.
- **Capitalization**: Title case for screen headers and proper titles; concise sentence case for body copy, helper text, and empty states.
- **Action labels**: Name the concrete outcome (`Track`, `Log Episode 6`, `Erase Keys`, `Open`) rather than vague labels.
- **Numbers and metadata**: Separate compact metadata fragments with centered middots (`2023 · Anime · 28 Episodes`) and express durations cleanly (`18.5h`, `24 min`).

## Components

- **Poster plates**: Display 2:3 covers unobstructed with flush 2 dp bottom progress lines; when cover artwork is unavailable, render a tailored typographic catalog plate rather than a blurred monogram box.
- **Floating navigation dock**: Anchor top-level destinations inside a compact frosted bottom pill separated visually by soft translucent tint without bright border outlines.
- **Grouped telemetry slabs**: Present metrics and charts inside matte `#101014` containers using hairline dividers (`#191920`) between rows and flat clickable genre legend rows.

## Do's and Don'ts

- Do preserve 4.5:1 minimum contrast on every text label over dark surfaces.
- Do honor system reduced-motion settings with instant snaps or crossfades across all springs, shared elements, and progress animations.
- Don't stack sparkling or generative icon metaphors beside collection or sample actions.
- Don't wrap every individual row, genre tag, or notice banner inside its own heavy bordered container.
