# 005 — Navigation system

**Status:** Accepted

## Context

The app has bottom-nav tabs that each need an independent backstack, deep links into detail screens, and shared-element transitions between list and detail — all while features stay in separate modules that `app` must not depend on directly.

## Decision

- **Type-safe, non-reified** routes: `@Serializable` route classes/objects with `NavController.navigate(route)` and `SavedStateHandle.toRoute<Route>()`. The non-reified `composable(route = KClass, …)` overloads are used so routes can be registered generically from feature modules (`cfc9cac`).
- **Three nested `NavHost` levels** (`cfc9cac`): root (→ `MainRoute` or the deep-link graph) → main (`RnmNavigationSuiteScaffold` with the `TopLevelDestination` tabs) → one per-tab `NavHost` with its own backstack.
- **`FeatureEntry`** registration: each screen implements a `*Entry` (a `ComposableFeatureEntry`), bound into a Dagger **multibinding map** `FeatureEntries`, injected via `LocalDependenciesProvider`. Each feature spins up its own `@FeatureScope` component on the fly inside its `*EntryImpl` composable.
- **Deep links** are layered onto the same entries via a separate deep-link graph (`87f4958`, `3c7f36a`).
- **Instagram-style tab re-click** via `CurrentTabClickDispatcher`: first re-click clears the tab to its root, second scrolls to top, third refreshes (`3b6d564`, `9d62a4f`).
- **Predictive back gesture** enabled (`557ef22`).

## Why (over alternatives)

- Non-reified type-safe routes give compile-time-checked navigation arguments while still letting `app` collect screens generically from the `FeatureEntries` map — features register themselves, `app` doesn't import them.
- Per-tab `NavHost`es are the only clean way to give each tab a truly independent backstack.
- A Dagger multibinding map decouples "which screens exist" from `app`; adding a screen is binding one more entry, not editing a central navigation file.

## Notes / cross-references

- Shared-element transitions require a `SharedTransitionScope`; it is provided per tab `NavHost` (`2b19448`) — see [006](006-ui-design-system.md).
- Navigation Compose is pinned to a **pre-release** version (`2.9.0-rc01`) because the type-safe non-reified APIs landed there; there was a temporary downgrade to `alpha04` to dodge a regression (`8220f4c`). Tracked in [`TECH-DEBT.md`](../TECH-DEBT.md).
