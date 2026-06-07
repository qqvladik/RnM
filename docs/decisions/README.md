# Architecture Decision Records

Short records of *why* the project is built the way it is — distilled from the commit history so the reasoning doesn't have to be re-explained. Each file covers one theme. When you rework an area, update that file and flip its **Status** (e.g. `Superseded by …`) rather than deleting the history of the choice.

Format per record: **Context → Decision → Why (over alternatives) → Status**. Commit hashes are anchors into `git log`.

| # | Theme | Status |
|---|-------|--------|
| [001](001-build-system.md) | Build system (version catalogs, convention plugins, KSP) | Accepted |
| [002](002-module-architecture.md) | Module architecture (api / base / feature) | Accepted |
| [003](003-mvi.md) | MVI presentation layer | Accepted |
| [004](004-offline-paging.md) | Offline-first paging | Accepted |
| [005](005-navigation.md) | Navigation system | Accepted |
| [006](006-ui-design-system.md) | UI / design system | Accepted |

Known suboptimal choices and their reasons live in [`../TECH-DEBT.md`](../TECH-DEBT.md).
