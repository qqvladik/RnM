package pl.mankevich.rnm.presentation

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController
import pl.mankevich.dependencies.DependenciesProvider

/**
 * iOS entry point — the counterpart of the desktop `main()` and of Android's `MainActivity`, and just
 * as thin: it wraps the shared [App] in a `UIViewController` for Swift to host inside a
 * `UIViewControllerRepresentable`.
 *
 * Plan 08 only *writes* the iOS side — the Xcode project, the framework link
 * (`linkDebugFrameworkIos*`) and the actual run are owned by Plan 09. Nothing here can be compiled to
 * a binary on a non-Apple host, but keeping the composable wrapper in `iosMain` (rather than in the
 * platform source sets) means `compileIosMainKotlinMetadata` type-checks it on Windows CI — which is
 * what proves the Compose-for-iOS surface is actually on `app`'s iOS classpath.
 *
 * The DI graph is deliberately a *parameter* here: `RnmKmpComponent::class.create(...)` is generated
 * per target by KSP and does not exist in an intermediate metadata compilation, so that call lives in
 * `IosEntryPoint.kt` under `src/iosAppMain` instead.
 */
fun MainViewController(dependenciesProvider: DependenciesProvider): UIViewController =
    ComposeUIViewController {
        App(dependenciesProvider)
    }
