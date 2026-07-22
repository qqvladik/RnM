package pl.mankevich.rnm.presentation

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import pl.mankevich.dikotlininject.di.PlatformContext
import pl.mankevich.dikotlininject.di.RnmKmpComponent
import pl.mankevich.dikotlininject.di.create

/**
 * Desktop (JVM) entry point — the counterpart of `MainActivity` on Android, and deliberately as thin.
 *
 * It only builds the kmp DI graph and hands it to the shared [App]; there is no desktop-specific UI,
 * no extra windows and no window-state persistence. The desktop target exists only under
 * `-Pstack=kmp` (the legacy Dagger/Retrofit stack is Android-only by design), so the kotlin-inject
 * [RnmKmpComponent] is always the graph here — no stack seam is needed.
 *
 * The desktop [PlatformContext] actual is no-arg: the Room database path is derived from the OS
 * inside the `rnmDatabaseBuilder` desktop actual.
 */
fun main() {
    val dependenciesProvider =
        RnmKmpComponent::class.create(PlatformContext())
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "RnM",
        ) {
            App(dependenciesProvider)
        }
    }
}
