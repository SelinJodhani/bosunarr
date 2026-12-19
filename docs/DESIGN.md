# Bosunarr design direction — "feels like a Google app" (v0.5 revamp)

Goal: a paying user opens Bosunarr and it feels like it came from the team that makes Google Home,
Google TV, Files and Pixel Settings: calm, roomy, expressive, fast, obviously Android 16.
Skills to follow while building: `.claude/skills/material-3` (MD3 + M3 Expressive),
`adaptive`, `edge-to-edge`, `jetpack-compose-performance`.

## Reference apps (what we borrow)
- **Google Home** → Home tab. Big friendly greeting + one-line status ("All 11 services running · 4
  downloading"), then *favourites* as large rounded tiles with live state, then grouped sections.
  Service tiles look like Home's device tiles (tinted container when active, icon in a shape).
- **Google TV / Play Movies** → Library, Discover and detail. Edge-to-edge hero backdrop with gradient
  scrim, big title, metadata line, primary action as a filled button, secondary actions as tonal icon
  buttons; posters with 16 dp radius and shared-element transition poster → detail.
- **Files by Google** → Activity/downloads and disk space. Clear progress rows, wavy progress for
  active downloads, storage bars, selection mode with a floating toolbar.
- **Pixel Settings (Android 16)** → Settings and every "key: value" list. Segmented, grouped lists:
  rounded group container, 2 dp gaps between items, leading icon in a tinted circle, large
  collapsing top bar.
- **Google Clock / Recorder** → empty states and loading: `LoadingIndicator` (morphing shape), calm
  illustration, one clear action.

## System
- **Material 3 Expressive**: compose BOM ≥ 2026.11.01 (material3 1.5.0 stable),
  `MaterialExpressiveTheme`, `MotionScheme.expressive()`. Dynamic colour on 12+, a branded seed
  (Bosunarr teal-blue) below 12. Medium/high contrast respected.
- **Type**: Google Sans Flex via downloadable Google Fonts (fallback Roboto Flex/system). Use the
  emphasized styles for headlines, numbers and selected states. Numbers use tabular figures.
- **Shape**: large radii (cards 24 dp, posters 16 dp, chips full), `MaterialShapes` for service icon
  containers (cookie/clover/sunny per category) and for the selected nav indicator.
- **Spacing**: 8 dp scale, screen margin 16 dp (24 dp on medium+), section gap 24 dp, item gap 2 dp in
  segmented groups, 12 dp between cards.
- **Colour**: only `MaterialTheme.colorScheme` roles. Status colours (online, warning, error, seeding)
  are custom colour roles harmonised to the dynamic scheme, defined once in the theme.
- **Motion**: springs from the motion scheme; fade-through between tabs, container transform into
  details, shape morph on press for primary buttons/toggles, predictive back on every screen.
- **Haptics**: confirm on destructive actions, light tick on toggles and pull-to-refresh trigger.

## App shell
- Bottom bar: `ShortNavigationBar` **with labels**; nav rail / `NavigationSuiteScaffold` on medium
  and expanded widths (tablets, foldables, landscape).
- Top bars: large flexible app bar that collapses on scroll for tab roots; small app bar with
  title + subtitle on detail screens. Same back, action and overflow placement everywhere.
- FABs: extended FAB that shrinks to icon on scroll; lists get bottom padding so nothing hides behind
  it. Multi-action → FAB menu.
- Selection mode: floating toolbar (M3 Expressive) instead of a top-bar swap.

## Shared building blocks (one implementation each, used by every screen)
`ScreenScaffold`, `SectionHeader`, `SegmentedGroup`/`SegmentedItem`, `StatTile` (number + label,
wraps to 2 lines), `ServiceTile`, `PosterCard`, `HeroHeader`, `StatusPill`, `ProgressRow`
(wavy when active), `EmptyState`, `ErrorState`, `LoadingState` (LoadingIndicator + skeletons),
`ConfirmSheet`, `ActionSnackbar` (with Undo). No screen hand-rolls cards, paddings or colours.

## Copy
Plain, friendly, sentence case. Never show raw API names (`UpdateCheck`, `sqLite`), internal URLs or
stack traces in the main UI (technical details behind "Details").

## Quality bar (checked by the emulator UI tour)
Light, dark, 130 % font and a tablet size; no clipped text, nothing under the FAB or system bars,
touch targets ≥ 48 dp, TalkBack labels on every control, 60 fps scroll on Library.
