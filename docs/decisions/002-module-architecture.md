# 002 — Module architecture: api / base / feature

**Status:** Accepted

## Context

A single-module (or impl-only) app couples features to each other and to concrete implementations, which hurts build parallelism and makes features hard to reason about in isolation. The project needed clear boundaries between *what* a layer offers and *how* it's implemented.

## Decision

Modules live under `sources/` in three layers (auto-discovered by `settings.gradle.kts`):

- **`api/`** — interface-only modules. They expose interfaces plus a Dagger **`*Provider`** (e.g. `NetworkProvider`, `DataProvider`, `DomainProvider`) and contain *no* implementations. Includes `model`, `domain_api`, `data_api`, `database_api`, `remote_api`, and one navigation-entry api per feature (e.g. `characters_list_api`).
- **`base/`** — implementation modules: `core`, `core_ui`, `data`, `domain`, `database_room`, `remote_retrofit`, `design_system`, and `dependencies`.
- **`feature/`** — per-screen feature modules that depend only on api modules + `dependencies`.

Supporting rules:
- The **`dependencies`** module aggregates every `*Provider` into one `DependenciesProvider` that features consume (`c595582`).
- `core_impl` was removed; shared base classes live in `core`, and presentation-related commons were later split into `core_ui` (`c595582`, `7a4170b`).
- A feature impl exposes its `_api` with `api(project(":x_api"))` (not `implementation`), so `app` doesn't need to relist api modules; `app` auto-includes all non-`api` base modules via the application convention (`a0d538c`).

## Why (over alternatives)

- Interface-only api modules let features depend on contracts, not implementations — features compile in parallel and can't reach into each other's internals.
- Routing all providers through one `DependenciesProvider` gives features a single, stable DI entry point and keeps the Dagger graph wiring in `app` (see [005](005-navigation.md) for how features build their own scoped components on top of it).
- The api/base/feature split maps onto Clean Architecture layers (`model` → `domain` → `data` → `database`/`remote`) without forcing nested Gradle paths — module names stay flat.

## Notes

- Module/package naming churned several times (network→remote→`remoteretrofit`, storage→database→`databaseroom`; `Response`/`Entity`/`Dto` renames) before settling — see `9b7b45e`, `491084d`, `a6c379e`. The current names are the intended end state.
