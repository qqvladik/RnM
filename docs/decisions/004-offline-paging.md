# 004 — Offline-first paging

**Status:** Accepted

## Context

Lists (characters, locations, episodes) are paginated from the Rick & Morty REST API but must remain browsable offline. Paging 3's `RemoteMediator` assumes a network is reachable; reads need to fall back to whatever is cached, and the cache must respect the active **filter** (search/status/species/…), not just a global page index.

## Decision

Each entity type ships a pair of paging sources plus a mediator (`8097eff`):

- **`*PagingSourceOnline` + `*RemoteMediator`** — used when online. The mediator fetches a page from the network and writes rows into Room together with **`*PageKeyEntity`** records that store `previousPageKey`/`nextPageKey` alongside the `*FilterEntity` (and entity id). The online PagingSource then reads from Room, backed by the mediator.
- **`*PagingSourceOffline`** — used when offline; reads from Room only.
- The repository picks online vs offline using `isOnline` (`ConnectionCheckUtil`, `e67cea8`).
- `*PagingSourceCreator` / `*RemoteMediatorCreator` are assisted-inject factories that bind the chosen filter.
- A custom offset/limit `PagingSource` base in `core` handles `getCount`/`getData`/refresh-key clipping.
- DAOs return **nullable** entities and repositories filter the nulls out (`224b658`).

## Why (over alternatives)

- Storing `PageKey`s keyed by `Filter` makes pagination resumable *per filter* straight from the cache — a filtered search can page through cached results offline, which a single global remote-key table couldn't do.
- Splitting online/offline PagingSources keeps each path simple instead of branching inside one source, and lets the offline path skip the mediator entirely.
- Writing rows + page keys in one Room transaction keeps the cache and its pagination metadata consistent.

## Notes / cross-references

- The `RemoteMediator` always starts `REFRESH` at `page = 1` instead of deriving the page from the anchor item, because Room's `PagingSource` mishandles `PREPEND` when the remote key is > 1 (it scrolls to top and prepends infinitely). The workaround and its consequence (no `Prepend` UI state) are recorded in [`TECH-DEBT.md`](../TECH-DEBT.md); see also the comment in `CharacterRemoteMediator`.
