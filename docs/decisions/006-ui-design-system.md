# 006 — UI / design system

**Status:** Accepted

## Context

Three list screens and three detail screens share the same visual language (cards, app bars, filters, loading/empty/error states) and the same transitions. Re-implementing these per feature would drift quickly.

## Decision

- A dedicated **`design_system`** module owns the theme: colors, typography, the Inter font, dimensions, icons (`RnmIcons`), and reusable components — `Card`, `Chip`, `IconText`, `SearchField`, buttons, `EmptyView`/`ErrorView`/`LoadingView`, `FlexibleTopBar`, navigation scaffold (`a6c379e`, `4dd5fd1`, `34af84f`). Built as a custom system based on a Figma community file (see README).
- **Shared-element transitions** between list and detail, with the `SharedTransitionScope` provided per tab `NavHost` and an `AnimatedVisibilityScope` provided per entry (`f7cdd46`, `2b19448`, `e8640ad`).
- App-bar approach evolved from a hand-rolled `AppBarWithOffset` → `CollapseAppBarScaffold` → **`FlexibleTopBar` + `Scaffold` + `scrollBehavior`** on list screens (`a504c6b`, `face43f`).
- **Common list-screen logic** extracted so characters/locations/episodes share one implementation (`585a9d4`, `1b6641e`).
- Cross-cutting UX: full **edge-to-edge** with window insets (`d367597`), **shimmer** placeholders (`6290339`), **pull-to-refresh** + an offline-mode snackbar (`1944cee`, `c5132ce`), keyboard hidden on scroll/tap, splash screen.
- Filtering uses a `Filter` view (single selection per group, selected-first) plus a `FilterDialog`; filter state lives in MVI state, not inside the view (`4dd5fd1`, `31e6f37`, `bfa161b`).

## Why (over alternatives)

- Centralising components and tokens in one module keeps every screen consistent and makes a restyle a one-place change.
- Providing the transition scopes at the `NavHost`/entry level (rather than threading them through every composable) is what lets independent feature modules participate in shared-element animations.
- Extracting common list logic removes three-way duplication across the list features and keeps placeholder/error/refresh behaviour identical.

## Notes / cross-references

- `Detail` screen elements are clickable and navigate to a filtered list (e.g. tapping a species opens the character list filtered by it) — this is why filter state is part of MVI state rather than view-local (`bfa161b`).
- Compose stability / animation issues around Paging are recorded in [`TECH-DEBT.md`](../TECH-DEBT.md).
