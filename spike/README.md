# RnM — KMP/CMP end-to-end spike

A throwaway sandbox that **de-risks the new stack** from
[decision 007](../docs/decisions/007-kmp-migration.md) end-to-end, isolated from the real build.

## What it proves

A single vertical — fetch the Rick & Morty character list and render it — running on **Compose
Multiplatform**, wired entirely with the *new* stack:

| Concern | Proven here | Real-module equivalent |
|---|---|---|
| KMP build + source sets | `commonMain` + `desktopMain` (+ declared iOS targets) | every `shared` module |
| HTTP | **Ktor 3 + kotlinx.serialization** in `commonMain` (Ktorfit dropped — see Findings) | `remote_ktorfit` |
| DI | **kotlin-inject**, cross-module via `@Component` dependency (`NetworkComponent` → `AppComponent`) | `di_kotlininject` |
| DI-agnostic impls | `CharactersRepositoryImpl` / `CharactersListViewModel` have **no DI annotations**; wiring is separate | 007 §3 |
| ViewModel | multiplatform `androidx.lifecycle.ViewModel` + `viewModel { }` | `core_ui` MVI |
| UI | Compose Multiplatform `material3` | `design_system` / features |

## Deliberately out of scope (NOT toolchain risks)

- **Paging 3 + Room offline cache** — the real `CharactersListViewModel` uses `Flow<PagingData>`;
  here the repository calls Ktorfit directly. Paging/Room is a separate follow-up spike.
- **kotlin-inject-anvil** `@ContributesBinding` decentralisation — this spike uses plain
  kotlin-inject component-dependencies (closest to today's Dagger `dependencies = [...]`). Anvil is
  the later step that re-decentralises wiring (007 §3).
- **Coil image loading**, the full design system, filters, shared-element transitions, navigation.
- **Android target** — omitted from this *sandbox* only (it's the known-good baseline and would need
  SDK wiring in a standalone project). The real plan keeps Android; see doc (c).

## Findings (from getting `:app:compileKotlinDesktop` green)

Status: **compiles, zero warnings**, on Kotlin 2.1.10 / Gradle 8.12 / Compose Multiplatform 1.7.3.
Four real issues surfaced — each is a concrete input to the migration docs:

1. **Ktorfit needs KSP2 on this Kotlin.** Ktorfit's KSP processor used a `<ktorfit>-<ksp>` coordinate
   up to 2.3.0 (max `…-1.0.30`); 2.4.0+ switched to plain semver **but requires KSP ≥ 2.0.2 (KSP2)**.
   Kotlin 2.1.10 ships KSP `1.0.31`, which satisfies neither. → For `remote_ktorfit`, either enable
   KSP2 (`ksp.useKSP2=true` + a compatible ktorfit) or use **plain Ktor** (done here). Plain Ktor
   keeps `RnmApi` as a hand-written interface + impl — only the call site changes vs. Retrofit.
2. **kotlin-inject forbids a child component repeating the parent's scope.** `NetworkComponent` is
   `@AppScope`; `AppComponent` (which depends on it via a `@Component` parameter) had to be left
   **unscoped**. In the real `di_kotlininject`, give each layer a distinct scope.
3. **The generated factory is `KClass<T>.create(...)`,** so call it as
   `AppComponent::class.create(NetworkComponent::class.create())` (importing the generated `create`
   from the component's package), not `AppComponent.create(...)`.
4. **`HttpClient { }` needs no `expect/actual`** — it resolves the single engine on each platform's
   classpath (OkHttp on desktop, Darwin on iOS), so only the engine dependency differs per source set.

## Run it (Desktop — the Windows-buildable target)

From the repo root, using the root Gradle wrapper with the sandbox as the project dir:

```powershell
.\gradlew.bat --project-dir spike :app:run
```

Compile-only check (no window / no runtime network):

```powershell
.\gradlew.bat --project-dir spike :app:compileKotlinDesktop
```

iOS targets are declared in the build files but compile on **macOS/CI** only.

## Layout

```
spike/
  settings.gradle.kts      # standalone; NOT included by the root build
  build.gradle.kts         # plugin versions
  gradle/libs.versions.toml
  network/                 # KMP lib: model, Ktorfit RnmApi, DTOs, repo (DI-agnostic) + kotlin-inject wiring
  app/                     # KMP+CMP: ViewModel, AppComponent, Compose UI, desktop entry
```
