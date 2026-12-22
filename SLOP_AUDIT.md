# Triack Slop & Engineering Audit (`SLOP_AUDIT.md`)

**Audit Date:** 2026-12-22
**Target Scope:** `/home/antigravity/Triack` (Phases 1–4 implemented modules: `core/coroutines`, `core/designsystem`, `core/di`, `data`, `domain`, `presentation`, `res`)
**Binding Skill Stack Applied:** `impeccable` (`craft-floor` / `android` / `audit.native`), `emil-design-eng` + `animate` + `gestures` + `choreograph` + `review-animations`, `baseline-ui` + `fixing-motion-performance` + `fixing-accessibility`, `humanizer`, `web-design-guidelines`, `jetpack-compose-performance` + `edge-to-edge` + `adaptive` + `anr-audit-and-fix` + `android-intent-security`, `compose-expert`, `ui-ux-pro-max`, `superpowers/verification-before-completion`.

---

## Summary by Severity

| Severity | Focus | Count | Status |
| :--- | :--- | :---: | :--- |
| **P0** | Crash, coroutine cancellation, OAuth data loss, 120Hz frame drops / allocations in draw & composition | 9 | 9 `[FIXED]` |
| **P1** | Design system violations (eyebrow ban, purple/blue backdrops, typography/shape drift, sub-48dp targets, missing reduced motion & press states, destructive purge UX, IME insets) | 9 | 9 `[FIXED]` |
| **P2** | Humanizer AI copy slop, code hygiene & unused imports, regression/behavioral verification tests | 3 | 3 `[FIXED]` |

---

## Audit Findings (Ranked by Impact)

### P0 — Crash, Security, Concurrency, and Critical 120Hz Performance

#### P0-1. `runCatching` Swallowing `CancellationException` & Silent Quick-Advance Failure
- **Locations:**
  - `app/src/main/java/com/triack/app/core/coroutines/SuspendCatching.kt` (added)
  - `app/src/main/java/com/triack/app/presentation/detail/MediaDetailViewModel.kt`
  - `app/src/main/java/com/triack/app/presentation/library/LibraryViewModel.kt`
  - `app/src/main/java/com/triack/app/presentation/search/SearchViewModel.kt`
  - `app/src/main/java/com/triack/app/data/auth/AniListOAuthManager.kt`
  - `app/src/main/java/com/triack/app/data/repository/MultiSourceSearchRepository.kt`
- **Pattern:** `jetpack-compose-performance/effects-and-threading.md` (`CancellationException` swallowed by `kotlin.runCatching`) + silent `onFailure` omission (`LibraryViewModel`).
- **Resolution:** Added `runSuspendCatching` which rethrows `CancellationException`, migrated all suspend `runCatching` callsites, and added `LibraryEffect.ShowMessage` error emission when quick-advance fails. Verified by `runSuspendCatching rethrows CancellationException while catching normal failures`.
- **Status:** `[FIXED]`

#### P0-2. Cold-Start OAuth Redirect Loss in `AniListDeepLinkBus`
- **Locations:**
  - `app/src/main/java/com/triack/app/data/auth/AniListDeepLinkBus.kt`
  - `app/src/main/java/com/triack/app/MainActivity.kt`
- **Pattern:** Unbuffered drop in cold-start deep link dispatch (`MutableSharedFlow` without collector waiting).
- **Resolution:** Switched `AniListDeepLinkBus` to a `Channel<Uri>(Channel.BUFFERED)` exposed via `receiveAsFlow()` so cold-start OAuth callbacks queued in `MainActivity.onCreate` wait until `SearchViewModel` collects. Verified by `AniListDeepLinkBus delivers cold-start OAuth callback URI queued before collector subscribes`.
- **Status:** `[FIXED]`

#### P0-3. Deprecated `Modifier.composed` + Per-Frame `Brush` Allocations & Non-Reduced Shimmer
- **Locations:**
  - `app/src/main/java/com/triack/app/core/designsystem/components/ShimmerEffect.kt`
- **Pattern:** `compose-expert` & `jetpack-compose-performance/custom-modifiers.md` (`Modifier.composed` ban, per-frame draw allocation).
- **Resolution:** Replaced `Modifier.composed` with `ModifierNodeElement` (`ObsidianShimmerElement`) and `ObsidianShimmerNode` (`DrawModifierNode`, `CompositionLocalConsumerModifierNode`, `ObserverModifierNode`) reading `LocalReducedMotion`, pre-allocating static color stops, and drawing a stationary obsidian card fill when reduced motion is enabled.
- **Status:** `[FIXED]`

#### P0-4. Composition-Phase Drag Recomposition, Distance-Only Threshold, Duplicate Haptics & No Accessible Fallback in `SwipeToMarkPill`
- **Locations:**
  - `app/src/main/java/com/triack/app/presentation/detail/components/SwipeToMarkPill.kt`
  - `app/src/main/java/com/triack/app/presentation/detail/MediaDetailScreen.kt` (`TriggerCompletionHaptic`)
- **Pattern:** `jetpack-compose-performance/animation.md` (reading animated state in Composition phase), `emil-design-eng/gestures` (velocity flick completion), `fixing-accessibility` (drag-only action).
- **Resolution:** Deferred drag fill strictly to Draw phase (`drawWithCache` + `clipRect`), kept thumb translation strictly in Layout phase (`offset { IntOffset(...) }`), added stationary cumulative `VelocityTracker` flick completion (`>= 900.dp/s` after `25%` travel), eliminated duplicate `gestureEnd()` haptic so only single `confirm()` triggers, and exposed semantic `Role.Button` `onClick` + click fallback under `LocalReducedMotion`. Verified by Robolectric click parity test.
- **Status:** `[FIXED]`

#### P0-5. Sorting/Grouping Inside `@Composable` Body + 90 Sub-48dp Clickable Nodes in `ObsidianActivityHeatmapCard`
- **Locations:**
  - `app/src/main/java/com/triack/app/presentation/dashboard/components/ObsidianActivityHeatmapCard.kt`
- **Pattern:** `jetpack-compose-performance` (sorting/grouping inside Composition), `impeccable/android.md:20`.
- **Resolution:** Pre-indexed `PreparedHeatmapGrid` once per `cells` key with `remember(cells)` and rendered the full 90-day grid inside a single hardware-accelerated `Canvas` with `pointerInput` coordinate hit-testing and active ring outline.
- **Status:** `[FIXED]`

#### P0-6. Per-Frame Draw Allocations & Gap Angle Hit-Test Bug in `GenreDonutChartCard`
- **Locations:**
  - `app/src/main/java/com/triack/app/presentation/dashboard/components/GenreDonutChartCard.kt`
- **Pattern:** `jetpack-compose-performance/graphics-performance.md`, off-by-gap hit-testing, ignored reduced motion.
- **Resolution:** Precomputed `DonutSegmentGeometry` list via `remember(slices)` with aligned visual/hit angle bounds accounting for `gapDeg`, pre-allocated `Stroke` instances outside `onDraw`, snapped sweep reveal under `LocalReducedMotion`, and widened legend chips to `minHeight = 48.dp`.
- **Status:** `[FIXED]`

#### P0-7. Composition-Time Allocation Getter & Search Concurrency Race in Search Pipeline
- **Locations:**
  - `app/src/main/java/com/triack/app/presentation/search/SearchContract.kt`
  - `app/src/main/java/com/triack/app/presentation/search/SearchViewModel.kt`
- **Pattern:** `jetpack-compose-performance/state-and-stability.md` + concurrent uncancelled `Flow.collect` race.
- **Resolution:** Moved `visibleSections` into `SearchUiState` computed on state emissions and unified typed debounced + immediate search submission through a buffered `Channel<SearchTrigger>` feeding `debounce { if (it.immediate) 0L else 360L }` -> `flatMapLatest`, avoiding both dropped early events and out-of-order search races. Verified by `SearchViewModel` unit test.
- **Status:** `[FIXED]`

#### P0-8. Composition-Time `.chunked(5)` List Allocation in `AdaptiveMediaLayouts`
- **Locations:**
  - `app/src/main/java/com/triack/app/presentation/detail/components/AdaptiveMediaLayouts.kt`
- **Pattern:** `jetpack-compose-performance/lazy-layouts.md`.
- **Resolution:** Replaced `(1..totalChapters).chunked(5)` with index arithmetic `items(count = (totalChapters + 4) / 5, ...)` computing `[rowStart .. rowStart + 4]` cleanly without intermediate wrapper lists.
- **Status:** `[FIXED]`

#### P0-9. Lazy Feed `CompositionLocal` Lookups, Border `Brush` Re-Allocations & Missing `contentType`
- **Locations:**
  - `app/src/main/java/com/triack/app/core/designsystem/components/TriackSurfaces.kt`
  - `app/src/main/java/com/triack/app/presentation/library/LibraryScreen.kt`
  - `app/src/main/java/com/triack/app/presentation/search/SearchScreen.kt`
  - `app/src/main/java/com/triack/app/presentation/detail/MediaDetailScreen.kt`
  - `app/src/main/java/com/triack/app/presentation/detail/components/AdaptiveMediaLayouts.kt`
  - `app/src/main/java/com/triack/app/presentation/dashboard/DashboardScreen.kt`
- **Pattern:** `jetpack-compose-performance` (`lazy-layouts.md`, `custom-modifiers.md`).
- **Resolution:** Rewrote `specularBorder`, `glassSurface`, and `SpecularCard` background/border gradients via `drawWithCache`; hoisted `LocalSharedTransitionScope`, `LocalAnimatedVisibilityScope`, and `LocalReducedMotion` out of lazy card items in `LibraryScreen`; added explicit `contentType` keys to every `item` and `items` call across Library, Search, Detail, and Dashboard.
- **Status:** `[FIXED]`

---

### P1 — Design System Violations, Motion Discipline, & Accessibility

#### P1-1. Eyebrow Kickers Above Headings (Hard Design Ban)
- **Locations:** `TriackTypography.kt`, `MediaDetailScreen.kt`, `AdaptiveMediaLayouts.kt`, `PrecisionStepperSheet.kt`, `LibraryScreen.kt`, `SearchScreen.kt`, `ApiVaultBottomSheet.kt`, `DashboardScreen.kt`, `DashboardBentoCards.kt`, `WeeklyActivityChartCard.kt`, `GenreDonutChartCard.kt`, `ObsidianActivityHeatmapCard.kt`.
- **Pattern:** `impeccable/reference/craft-floor.md:27`.
- **Resolution:** Deleted `TriackTypography.Eyebrow` completely and replaced eyebrow kickers across every screen, card, snackbar, and bottom sheet with clean headings, readable subtitles, and `>= 12.sp` `ChipLabel` badges.
- **Status:** `[FIXED]`

#### P1-2. Generic Purple/Indigo & Blue Gradients on Decorative Backdrops
- **Locations:** `TriackColors.kt`, `TriackTheme.kt`, `AmbientPosterGlow.kt`, `DashboardScreen.kt`, `LibraryScreen.kt`, `SearchScreen.kt`, `ApiVaultBottomSheet.kt`, `DashboardBentoCards.kt`, `GenreDonutChartCard.kt`, `RoomDashboardAnalyticsRepository.kt`.
- **Pattern:** `baseline-ui:80` & anti-slop Obsidian aesthetic.
- **Resolution:** Removed `TwilightIndigo` and `CyanPrism` palette tokens, updated fallback ambient glows and dashboard/search/library accents to `ChampagneAmber`, `WarmAmberGlow`, `SilverMist`, `SlateCool`, and `JadeMint` while keeping real Palette extraction dynamic strictly for actual media artwork.
- **Status:** `[FIXED]`

#### P1-3. Sub-48dp Interactive Touch Targets & Missing Semantic Button Roles
- **Locations:** `MediaDetailScreen.kt`, `LibraryScreen.kt`, `SearchScreen.kt`, `DashboardScreen.kt`, `PrecisionStepperSheet.kt`, `ApiVaultBottomSheet.kt`, `AdaptiveMediaLayouts.kt`, `GenreDonutChartCard.kt`, `TriackNavHost.kt`.
- **Pattern:** `impeccable/android.md:20` + `ui-ux-pro-max/pro-rules.md:29`.
- **Resolution:** Enforced `>= 48.dp` touch bounds across navigation buttons (`48.dp`), Library `+` button, stepper `-`/`+` circles & jump pills, quick `+1`, filter/genre/status chips, chapter cells, snackbar UNDO action, and floating nav tabs, with semantic `Role.Button` / `Role.Tab` and click labels.
- **Status:** `[FIXED]`

#### P1-4. Typography Scale Drift, Sub-12sp Labels, and `.copy(fontSize = ...)` Sprawl
- **Locations:** `TriackTypography.kt` and all presentation screens/components.
- **Pattern:** `impeccable/android.md:24-26`.
- **Resolution:** Defined semantic typography roles in `TriackTypography` (`HeroTitle`, `DisplayTitle`, `BentoHeroMetric`, `BentoMetricMedium`, `BentoMetricCompact`, `SectionTitle`, `CardTitle`, `CardTitleCompact`, `ButtonLabel`, `Body`, `BodyCompact`, `NumericMeta`, `ChipLabel`), raising every text style to `>= 12.sp` with `tnum` preserved on metrics/timers/counters and removing ad-hoc presentation font-size overrides.
- **Status:** `[FIXED]`

#### P1-5. Inconsistent Border-Radius Hierarchy & Hardcoded Surface Colors
- **Locations:** `TriackShapes.kt` (added), `TriackColors.kt` (`FloatingPillBackdrop`), `TriackSurfaces.kt`, and presentation cards/buttons/chips.
- **Pattern:** `impeccable/craft-floor` & `baseline-ui`.
- **Resolution:** Introduced `TriackShapes` (`HeroCorner = 24.dp`, `CardCorner = 16.dp`, `ControlCorner = 12.dp`, `ChipCorner = 10.dp`, `ActionPillShape = 30.dp`, `PillShape = CircleShape`) and moved `0xEB101016` into `TriackColors.FloatingPillBackdrop`.
- **Status:** `[FIXED]`

#### P1-6. Missing Reduced-Motion Support & Tactile Press States
- **Locations:** `TriackTheme.kt` (`LocalReducedMotion`, `rememberPrefersReducedMotion()`), `TriackMotion.kt` (`triackPressScale`), `TriackNavHost.kt`, `RollingCounter.kt`, `ShimmerEffect.kt`, `AmbientPosterGlow.kt`, `SwipeToMarkPill.kt`, `GenreDonutChartCard.kt`, `AdaptiveMediaLayouts.kt`, `MediaDetailScreen.kt`, `LibraryScreen.kt`, `TriackSurfaces.kt`.
- **Pattern:** `emil-design-eng`, `animate`, `fixing-motion-performance`, `impeccable/android.md:40`.
- **Resolution:** Added OS `ANIMATOR_DURATION_SCALE == 0f` detection via `LocalReducedMotion`, bypassed shimmer/parallax/shared-elements/slide transitions/color-springs under reduced motion, and added graphics-phase `0.97f` `triackPressScale` feedback on interactive cards and CTA buttons.
- **Status:** `[FIXED]`

#### P1-7. Destructive Vault Key Purge Without Confirmation + Unsaved Sheet Drafts + Secret Masking
- **Locations:** `ApiVaultBottomSheet.kt`, `LibraryScreen.kt` (`CustomMediaAddSheet`), `PrecisionStepperSheet.kt`.
- **Pattern:** `web-design-guidelines` + `impeccable/audit.native.md`.
- **Resolution:** Added destructive `AlertDialog` confirmation (`Erase All Vault Keys?`) guarding `onClearVault`, migrated sheet drafts in `ApiVaultBottomSheet`, `CustomMediaAddSheet`, and `PrecisionStepperSheet` to `rememberSaveable`, added show/hide visibility icons on secret fields, and enforced non-blank title enabling on `CustomMediaAddSheet`. Verified by Robolectric UI tests.
- **Status:** `[FIXED]`

#### P1-8. Modal Sheet & Search Screen IME Keyboard Overlap / Insets
- **Locations:** `ApiVaultBottomSheet.kt`, `LibraryScreen.kt` (`CustomMediaAddSheet`), `PrecisionStepperSheet.kt`, `SearchScreen.kt`.
- **Pattern:** `edge-to-edge/SKILL.md:29`.
- **Resolution:** Applied `.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()` to modal sheets and `.imePadding()` to `SearchScreen`'s `LazyColumn`.
- **Status:** `[FIXED]`

#### P1-9. Weekly Chart Axis Label Contrast & Reduced-Motion Vico Guard
- **Locations:** `WeeklyActivityChartCard.kt`, `TriackColors.kt`.
- **Pattern:** `impeccable/android.md` + `fixing-accessibility`.
- **Resolution:** Removed eyebrow kicker, increased Vico axis label size to `12.sp` with high-contrast `MutedTitanium` (`#A6A6B4`), and wired `animationSpec = if (reducedMotion) snap() else TriackMotion.smoothSettleSpring()` + `animateIn = !reducedMotion` on `CartesianChartHost`.
- **Status:** `[FIXED]`

---

### P2 — Humanizer Copy Slop, Dead Defaults & Test Alignment

#### P2-1. AI Marketing & Theatrical Copy Across Screens
- **Locations:** `LibraryScreen.kt`, `LibraryViewModel.kt`, `SearchScreen.kt`, `WeeklyActivityChartCard.kt`, `GenreDonutChartCard.kt`, `DashboardBentoCards.kt`, `DashboardScreen.kt`, `SwipeToMarkPill.kt`, `RoomMediaTrackingRepository.kt`, `MultiSourceSearchRepository.kt`.
- **Pattern:** `humanizer`.
- **Resolution:** Replaced theatrical copy (`"Your obsidian shelf is empty"`, `"curated cross-media showcase"`, `"Unified Multi-Index Engine"`, `"illuminate your weekly trajectory"`, `"unlock your genre signature"`, `"to unlock ... search"`, `"units archived across all formats"`, `"Re-experience"`, Severance teaser fluff) with concise, direct utility copy.
- **Status:** `[FIXED]`

#### P2-2. Unused Imports, String Constants & Code Cleanliness
- **Locations:** `TriackColors.kt`, `TriackTypography.kt`, `MediaDetailScreen.kt`, `AdaptiveMediaLayouts.kt`, `SwipeToMarkPill.kt`, `GenreDonutChartCard.kt`, `DashboardScreen.kt`, `SearchScreen.kt`, `LibraryScreen.kt`.
- **Pattern:** Zero dead code / clean production Kotlin.
- **Resolution:** Removed unused tokens (`Eyebrow`, `TwilightIndigo`, `CyanPrism`), qualified references, and stale `sp`/`RoundedCornerShape`/`FontWeight` imports.
- **Status:** `[FIXED]`

#### P2-3. Verification Tests for Anti-Slop Fixes
- **Locations:**
  - `app/src/test/java/com/triack/app/presentation/ComposeScreensTest.kt`
  - `app/src/test/java/com/triack/app/presentation/ViewModelsUnitTest.kt`
  - `app/src/test/java/com/triack/app/data/repository/MultiSourceSearchAndOAuthTest.kt`
- **Pattern:** `superpowers/verification-before-completion`.
- **Resolution:** Updated `Load Sample Library` UI expectation cleanly and added 6 new behavioral tests covering `runSuspendCatching`, `SearchViewModel` `visibleSections` + submit, `AniListDeepLinkBus` cold-start buffering, `SwipeToMarkPill` click parity under reduced motion, `ApiVaultBottomSheet` purge confirmation dialog, and `CustomMediaAddSheet` blank-title disabling.
- **Status:** `[FIXED]`

---

## Pass 2 — Screening Room Luxury Redesign & Visual Audit

**Design Specification:** `/home/antigravity/Triack/DESIGN.md` (validated cleanly with `npx @google/design.md lint`)

- **Obsidian Surface Discipline (`TriackSurfaces.kt`, `TriackColors.kt`):** Eliminated all `SpecularCard`, vertical specular gradient borders, `AutoAwesome` sparkle icons, and ambient header radial blobs across Library, Discover (`Search`), Pulse (`Dashboard`), and Vault sheets. Replaced multi-card border soup with matte stepped obsidian surfaces (`#08080A` -> `#101014` -> `#17171D` -> `#202028`), flat `0.75.dp` `#22222B` outer hairlines, and grouped list dividers (`#191920`). Scoped `AmbientPosterGlow` strictly behind loaded media artwork in `MediaDetailScreen`.
- **Self-Hosted Editorial Typography (`TriackTypography.kt`, `res/font/`):** Bundled variable OFL `schibsted_grotesk.ttf` and `bodoni_moda.ttf` (`tnum=True` verified), added `formatTabularText` so decimal metrics (`48.5h`, `9.1`) keep tabular numeral alignment without loose period gaps, and replaced generic launcher prism colors with Pearl Ivory (`#F3F1EC`) and Brushed Brass (`#DEC078`).
- **Editorial Surfaces & Poster Craft (`EditorialPosterArtwork.kt`, `LibraryScreen.kt`, `MediaDetailScreen.kt`, `SearchScreen.kt`):** Introduced horizontal 2:3 `Up Next` spotlight rail, grouped hairline `Collection` and `Discover` rows, crisp parallax backdrop stage with zero `LinearProgressIndicator` stop-indicator dot artifact, refined `SwipeToMarkPill`, and sculptural `Bodoni Moda` monogram `ArchivalFolioCover` plates (avoiding duplicate title semantics).
- **Analytics Telemetry (`DashboardBentoCards.kt`, `WeeklyActivityChartCard.kt`, `GenreDonutChartCard.kt`, `ObsidianActivityHeatmapCard.kt`, `RoomDashboardAnalyticsRepository.kt`):** Desaturated genre mineral palette (`GENRE_PALETTE_ARGB`), removed donut outer halo blur and pill chip borders in favor of hairline-divided legend rows, enforced whole-integer Y-axis steps on `WeeklyActivityChartCard`, and sized `ObsidianActivityHeatmapCard` (`19.dp` cells, `6.dp` spacing, lifted `#191921` idle tiles) to span the 13-week grid cleanly.
- **Visual Verification:** Captured and inspected native Robolectric PNG renders across empty/populated Library, Episodic & Chapter Media Detail, Pulse Bento/Charts, Discover Search, and the Crypto Vault bottom sheet (`412x915dp`).

