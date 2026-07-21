# KMP Migration — Plan 08: `app` → composeApp + per-platform entry points

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> **Status: SPEC / DRAFT.** Task steps are specified at design granularity, not yet expanded to the
> copy-paste code blocks of Plans 04–07d. Expand each task before executing it.

**Goal:** Turn `app` into a **composeApp** — a shared `commonMain` root `App()` + the three nested
NavHosts, plus thin per-platform launchers — and **run the kmp DI graph in a real application for the
first time**. At the end of this plan `-Pstack=kmp` produces (a) a working Android APK wired to
`RnmKmpComponent` and (b) a working Desktop app, both reading live data through Ktor + Room-KMP;
`-Pstack=legacy` still produces the identical Dagger/Retrofit APK it does today.

**Architecture:** ADR [007](../decisions/007-kmp-migration.md) — "the `app` module becomes a shared
`composeApp` (root `@Composable App()`) plus thin per-platform launchers … and an `iosApp` Xcode
project". Plan 07d built `di_kotlininject` and proved the graph resolves (`compileKotlinDesktop`) and
constructs (`RnmKmpComponentTest`), but **nothing runs it** — this plan supplies the missing consumer.
It is the last plan before iOS: Plan 09 compiles/links iOS on macOS CI, Plan 10 does iOS QA.

**Tech Stack:** Kotlin 2.2.20 / KSP2, CMP 1.11.1, `org.jetbrains.androidx.navigation` 2.9.2,
lifecycle 2.9.x, Room 2.8.4 (`BundledSQLiteDriver`), Ktor 3.0.3, kotlin-inject 0.9.0, AGP 8.8.2,
compileSdk 35 / minSdk 23. Compose Desktop (`compose.desktop.currentOs`) is new in this plan.

---

## Global Constraints

- **Both stacks stay green, and `legacy` stays the default.** `./gradlew.bat :app:assembleDebug`
  (legacy, Dagger + Retrofit) is a gate on **every** task, not just the last one. The flip of the
  default to `kmp` is **not** in this plan — it is a separate decision once iOS is green (Plan 10+).
- **One `App()`, one `Navigation.kt`.** Do not fork the navigation graph per stack. Both stacks
  render the *same* `commonMain` composables; only the `DependenciesProvider` construction differs.
  This is what makes the A/B meaningful.
- **`app` becomes a KMP module but declares non-Android targets only under `-Pstack=kmp`.** The
  legacy stack is Android-only by design (ADR §2) — there is no Dagger on desktop to keep working.
- **iOS is written, not compiled.** Follow the 07d precedent: `iosMain` entry source exists so the
  structure is real, but only `android` + `desktop` leaf-compile on Windows. The `iosApp/` Xcode
  project and the first `linkDebugFrameworkIos*` are **Plan 09**. Do not attempt Xcode work here.
- **Behaviour parity is the bar.** `Navigation.kt`, `TopLevelDestination`, `MainRoute` move source
  set with the minimum edits needed to compile in `commonMain`. Any behaviour change (splash timing,
  tab re-click, shared transitions, deep links) is a defect, not an improvement.
- **`commonMain` stays framework-free.** No `android.*`, no JVM-only stdlib. `Intent`/`Uri`,
  `installSplashScreen`, `enableEdgeToEdge` live in `androidMain` only.

---

## Design overview

### Module shape after this plan

```
app/
  build.gradle.kts                  ← scripts.kmp-application-convention (new)
  src/commonMain/kotlin/…/App.kt              ← RnmTheme { Surface { CompositionLocalProvider { Navigation() } } }
  src/commonMain/kotlin/…/Navigation.kt       ← moved from src/main, 3 nested NavHosts
  src/commonMain/kotlin/…/TopLevelDestination.kt
  src/commonMain/kotlin/…/DeepLink.kt         ← expect fun NavHostController.navigateToDeepLink(String)
  src/androidMain/AndroidManifest.xml         ← moved from src/main
  src/androidMain/res/…                       ← launcher icons, themes.xml, colors.xml (stay Android)
  src/androidMain/kotlin/…/MainActivity.kt    ← splash + edge-to-edge + setContent { App(...) } + onNewIntent
  src/androidMain/kotlin/…/MainApp.kt         ← Application, delegates to createDependenciesProvider(ctx)
  src/androidLegacyMain/kotlin/…/DependenciesBootstrap.kt   ← AppComponent.init(context)          [stack=legacy]
  src/androidKmpMain/kotlin/…/DependenciesBootstrap.kt      ← RnmKmpComponent::class.create(...)  [stack=kmp]
  src/desktopMain/kotlin/…/Main.kt            ← application { Window { App(...) } }               [stack=kmp]
  src/iosMain/kotlin/…/MainViewController.kt  ← ComposeUIViewController { App(...) }   [written, Plan 09 compiles]
```

`src/androidLegacyMain` / `src/androidKmpMain` are **not** Kotlin source sets — they are extra
`srcDir`s added to `androidMain` by the convention plugin based on `isKmpStack`. They hold exactly
one function each:

```kotlin
// the only stack-dependent code in the whole app module
fun createDependenciesProvider(context: Context): DependenciesProvider
```

This keeps `MainApp`/`MainActivity` themselves identical across stacks, so any Android behaviour
difference between legacy and kmp is provably a DI/impl difference, not an entry-point difference.

### What each entry point supplies

| Entry | DI bootstrap | Platform extras |
|---|---|---|
| Android (`MainActivity` + `MainApp`) | `createDependenciesProvider(applicationContext)` (stack-selected srcDir) | splash (300 ms), `enableEdgeToEdge()`, `onNewIntent` deep link |
| Desktop (`Main.kt`) | `RnmKmpComponent::class.create(PlatformContext())` | `Window(onCloseRequest = ::exitApplication, title = "RnM")`, no splash, no deep links |
| iOS (`MainViewController.kt`, Plan 09) | `RnmKmpComponent::class.create(PlatformContext())` | deep links via SwiftUI `onOpenURL` (Plan 09) |

### Seams introduced

| Seam | android | desktop | ios |
|---|---|---|---|
| `createDependenciesProvider` | stack-selected srcDir (Dagger or kotlin-inject) | n/a (kmp only, inline in `Main.kt`) | n/a (inline) |
| `NavHostController.navigateToDeepLink(url: String)` | `navigate(Uri.parse(url))` | no-op / URI-scheme stub | Plan 09 |

`PlatformContext` and `rnmDatabaseBuilder` already exist (07d) and are **not** re-designed here.

---

## Risk register

Each risk is gated with **STOP-and-report** — do not work around it silently.

1. **`com.android.application` + `org.jetbrains.kotlin.multiplatform` on one module.** Supported
   (`androidTarget()` works with the application plugin), but this repo has never done it. The
   existing `application-convention` also auto-adds every non-api module as `implementation(project)`
   — that loop must be re-expressed as `commonMainImplementation` / `androidMain` depending on
   whether the module is kmp-capable. **Gate:** Task 1 must end with legacy `:app:assembleDebug`
   green *before* any source moves. If the plugin combination fights AGP 8.8.2, fall back to a
   separate kmp-only `composeApp` module and leave `app` legacy-only (accepting a duplicated
   `Navigation.kt` for the coexistence period) — but only after reporting.
2. **Deep-link navigation in `commonMain`.** Today `MainActivity.onNewIntent` calls
   `navController.navigate(data: Uri)` — an Android overload. `org.jetbrains.androidx.navigation`
   2.9.2 exposes `NavUri`/`NavController.navigate(NavUri)` in common, but this is **unverified
   offline**. If the common overload exists, use it directly and skip the `expect/actual`; if not,
   the `navigateToDeepLink(String)` seam above is the fallback. **Gate:** Task 3, verify before
   writing the seam — do not add an `expect/actual` that a common API makes redundant.
3. **`RnmNavigationSuiteScaffold` on desktop.** `material3-adaptive-navigation-suite` is pinned to
   `1.11.0-alpha07` ([TECH-DEBT #12](../TECH-DEBT.md)) and its desktop behaviour is unproven — ADR
   007 lists CMP parity for the adaptive scaffold as an open question. A desktop window is a
   large/expanded window class, so it will render the *rail*, not the bottom bar; that is expected,
   but a crash or a broken layout is a STOP. **Gate:** Task 5 (first desktop run).
4. **Room upgrade-install on Android ([TECH-DEBT #9](../TECH-DEBT.md)).** Plan 05 put Android on
   `BundledSQLiteDriver`; nobody has yet installed such a build **over** a pre-Plan-05
   framework-driver install. This plan is where that gets proven. It is manual QA — it cannot be
   automated here. **Gate:** Task 6.
5. **kotlin-inject scoping under a real lifecycle.** 07d deferred a scoping review: the graph is a
   single `@AppScope` component created per `Application`. Verify no per-screen object is
   accidentally application-scoped (leaks) and that `ViewModelFactory` still yields a fresh VM per
   nav entry. **Gate:** Task 6.

---

## Task 1: `kmp-application-convention` — make `app` multiplatform, no source moves

**Files:** `build-logic/src/main/java/scripts/kmp-application-convention.gradle.kts` (create),
`build-logic/src/main/java/extensions/Stack.kt`, `app/build.gradle.kts`, `gradle/libs.versions.toml`

- [ ] **Step 1:** Add the Compose Desktop catalog entry (`compose.desktop.currentOs` comes from the
      `org.jetbrains.compose` plugin's `ComposeExtension`, like `kmp-compose-convention` resolves it).
- [ ] **Step 2:** Create `kmp-application-convention`: applies `com.android.application` +
      `org.jetbrains.kotlin.multiplatform` + the CMP plugins; declares `androidTarget()` always, and
      `jvm("desktop")` + `iosArm64()`/`iosSimulatorArm64()` **only when `isKmpStack`**; carries over the
      `android { }` block from `application-convention` verbatim (namespace, applicationId, versionCode/Name,
      the two build types incl. `isMinifyEnabled = false` — TECH-DEBT #1 is untouched here).
- [ ] **Step 3:** Re-express the module auto-dependency loop: iterate `sources/*` as today, skip the
      other stack's modules, and add each to `commonMainImplementation` (kmp modules) or
      `androidMain` (legacy-only modules — `di_dagger`, `remote_retrofit`).
- [ ] **Step 4:** Register the two stack-selected srcDirs on `androidMain`
      (`src/androidKmpMain/kotlin` when `isKmpStack`, else `src/androidLegacyMain/kotlin`).
- [ ] **Step 5:** Switch `app/build.gradle.kts` to the new plugin; keep the
      `ExperimentalSharedTransitionApi` opt-in and the splashscreen/activity-compose deps on `androidMain`.

**Gate:** `:app:assembleDebug` (legacy) green **with sources still in `src/main`** — AGP maps
`src/main` for the android target, so this task must not require moving a single file. Also
`:app:assembleDebug -Pstack=kmp` may legitimately fail here (no `createDependenciesProvider` yet);
that is expected and is fixed in Task 3.

## Task 2: Move the shared UI to `commonMain`

**Files:** `Navigation.kt`, `TopLevelDestination.kt` → `app/src/commonMain/…`; new `App.kt`;
`AndroidManifest.xml` + `res/` → `app/src/androidMain/`

- [ ] **Step 1:** Move `AndroidManifest.xml` and `res/` to `androidMain` (no content change).
- [ ] **Step 2:** Move `Navigation.kt` and `TopLevelDestination.kt` to `commonMain`. Expect **zero**
      import changes for navigation (already on `libs.navigation.compose.mp` per Plan 07b) — audit for
      any residual Android-only import and report rather than silently rewriting.
- [ ] **Step 3:** Create `App.kt` in `commonMain`, lifting the body of `MainActivity.setContent`:
      `App(dependenciesProvider)` → `RnmTheme { Surface { CompositionLocalProvider(LocalDependenciesProvider provides …) { Navigation(navController) } } }`,
      hoisting `navController` as a defaulted parameter so Android can hold the reference for deep links.

**Gate:** `:app:assembleDebug` (legacy) green; `compileCommonMainKotlinMetadata` +
`compileIosMainKotlinMetadata` green (both are CI gates — `.github/workflows/continuous-integration.yml`).

## Task 3: Android entry points on both stacks

**Files:** `MainActivity.kt`, `MainApp.kt` → `androidMain`; `DependenciesBootstrap.kt` ×2

- [ ] **Step 1:** Move `MainActivity`/`MainApp` to `androidMain`; `MainActivity.setContent` becomes
      `App(application.dependenciesProvider, navController)`. Splash + edge-to-edge + `onNewIntent`
      stay exactly as they are.
- [ ] **Step 2:** Write `androidLegacyMain/DependenciesBootstrap.kt` — `AppComponent.init(context)`,
      i.e. today's `MainApp.getAppComponent()` body, and keep `AppComponent.inject(this)`.
- [ ] **Step 3:** Write `androidKmpMain/DependenciesBootstrap.kt` —
      `RnmKmpComponent::class.create(PlatformContext(context))`.
- [ ] **Step 4:** Resolve risk #2 (deep links) and implement whichever branch applies.

**Gate:** `:app:assembleDebug` **and** `:app:assembleDebug -Pstack=kmp` both green. Then install the
kmp APK and smoke it by hand: all three tabs load, one detail screen, one filter, one deep link.
**This is the first time the kotlin-inject graph has ever served a screen** — budget debugging time.

## Task 4: Legacy A/B verification

- [ ] Run both APKs side by side against the same scenarios (cold start, list scroll/paging, filter,
      detail, offline mode with airplane mode, deep link, tab re-click → scroll-to-top). Record any
      divergence in the plan's completion notes. Divergences are Ktor-vs-Retrofit or
      kotlin-inject-vs-Dagger findings and must be understood, not papered over.

## Task 5: Desktop entry point

**Files:** `app/src/desktopMain/kotlin/…/Main.kt`

- [ ] **Step 1:** `application { Window(onCloseRequest = ::exitApplication, title = "RnM") { App(RnmKmpComponent::class.create(PlatformContext())) } }`;
      add `compose.desktop.currentOs` to `desktopMain` in the convention plugin; configure
      `mainClass`/`nativeDistributions` minimally (a runnable `:app:run` is the deliverable, not an installer).
- [ ] **Step 2:** `./gradlew.bat :app:run -Pstack=kmp` — the app must window, fetch over Ktor/OkHttp,
      and persist to the desktop Room file. Resolve risk #3 here.
- [ ] **Step 3:** Write `iosMain/MainViewController.kt` (`ComposeUIViewController { App(...) }`).
      Do **not** try to compile it; Plan 09 owns that.

**Gate:** desktop app runs and shows real characters; ADR 007's "Desktop: product or CI smoke target?"
open question gets an answer recorded in the ADR.

## Task 6: Debt closure + documentation

- [ ] **Step 1:** TECH-DEBT #9 QA — install a **pre-Plan-05** framework-driver build, populate the
      cache, then install the current kmp build over it and confirm no data loss. Mark #9 resolved (or
      escalate to a migration if it wipes).
- [ ] **Step 2:** 07d follow-up — kotlin-inject scoping review (risk #5) + a runtime DB test on
      desktop that writes and reads back through the real `RnmDatabase`.
- [ ] **Step 3:** Update the CI workflow: add the kmp Android assemble (`app:assembleDebug -Pstack=kmp`)
      and the desktop compile as gates alongside the existing metadata gates.
- [ ] **Step 4:** Update ADR 007 (Consequences: composeApp shipped; desktop question answered),
      `docs/kmp/per-module-checklist.md` (tick the `app` row), and TECH-DEBT (#9, and #12/#10/#11 if
      desktop changed anything).

---

## Definition of done

- `./gradlew.bat :app:assembleDebug` — legacy APK, behaviour unchanged. ✅
- `./gradlew.bat :app:assembleDebug -Pstack=kmp` — kmp APK, manually smoked, A/B'd against legacy. ✅
- `./gradlew.bat :app:run -Pstack=kmp` — desktop app runs against live data. ✅
- `./gradlew.bat compileCommonMainKotlinMetadata compileIosMainKotlinMetadata` — green. ✅
- TECH-DEBT #9 resolved or escalated; iOS entry source written and waiting for Plan 09.

## Explicitly out of scope

- Flipping the default stack to `kmp` (needs iOS green — Plan 10+).
- The `iosApp/` Xcode project and any iOS compile/link (Plan 09).
- anvil decentralisation of the DI graph (post-legacy-retirement, ADR §3).
- Deleting `di_dagger` / `remote_retrofit` (legacy retirement).
- TECH-DEBT #1 (minify), #2/#3/#6 (paging/stability), #7 (Ktor 3.3.x bump).
