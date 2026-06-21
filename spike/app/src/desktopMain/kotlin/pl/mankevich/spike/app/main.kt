package pl.mankevich.spike.app

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import pl.mankevich.spike.network.di.NetworkComponent
import pl.mankevich.spike.network.di.create // generated KClass<NetworkComponent>.create()

// Desktop entry point — the one target buildable/runnable on Windows. Proves the whole chain:
// kotlin-inject ::class.create() -> Ktor fetch -> ViewModel -> Compose Multiplatform render.
fun main() = application {
    val appComponent = remember {
        AppComponent::class.create(NetworkComponent::class.create())
    }
    Window(onCloseRequest = ::exitApplication, title = "RnM KMP Spike") {
        App(appComponent)
    }
}
