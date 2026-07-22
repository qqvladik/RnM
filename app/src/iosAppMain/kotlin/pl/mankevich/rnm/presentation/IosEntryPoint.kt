package pl.mankevich.rnm.presentation

import platform.UIKit.UIViewController
import pl.mankevich.dikotlininject.di.PlatformContext
import pl.mankevich.dikotlininject.di.RnmKmpComponent
import pl.mankevich.dikotlininject.di.create

/**
 * The zero-argument entry point Swift calls: `IosEntryPointKt.createMainViewController()`.
 *
 * It is the iOS twin of `androidKmpMain`'s `createDependenciesBootstrap` seam and of the desktop
 * `main()` — build the kmp DI graph, hand it to the shared UI. The iOS [PlatformContext] actual is
 * no-arg; the Room database path is derived inside the `rnmDatabaseBuilder` iOS actual.
 *
 * Lives in `src/iosAppMain` — a srcDir shared by the iosArm64 / iosSimulatorArm64 *platform* source
 * sets, wired in `kmp-application-convention` — because kotlin-inject's `create` extension is a
 * per-target KSP artifact (kspIosArm64 / kspIosSimulatorArm64, never kspCommonMainMetadata; spike
 * finding #3) and therefore unresolvable in the intermediate `iosMain` metadata compilation.
 *
 * Consequence: this file is the one piece of the app that no gate on a Windows host can compile.
 * Plan 09 (Xcode project + `linkDebugFrameworkIos*`) is the first thing that will actually build it.
 */
fun createMainViewController(): UIViewController =
    MainViewController(RnmKmpComponent::class.create(PlatformContext()))
