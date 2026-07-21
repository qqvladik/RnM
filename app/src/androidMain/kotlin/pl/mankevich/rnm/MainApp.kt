package pl.mankevich.rnm

import android.app.Application
import pl.mankevich.dependencies.App
import pl.mankevich.dependencies.DependenciesProvider

/**
 * Stack-agnostic Android [Application]. The only difference between the legacy (Dagger) and kmp
 * (kotlin-inject) stacks is how the [DependenciesProvider] is built, which is delegated to the
 * stack-selected [createDependenciesProvider] seam (`androidLegacyMain` vs `androidKmpMain`).
 *
 * This file is byte-identical across both stacks: any Android behaviour difference between legacy
 * and kmp is therefore provably a DI/impl difference, never an entry-point difference.
 *
 * The graph is built eagerly in [onCreate] (parity with the legacy behaviour, which initialised the
 * Dagger component in `onCreate`) and cached; [getDependenciesProvider] returns the cached instance.
 */
class MainApp : Application(), App {

    private var dependenciesProvider: DependenciesProvider? = null

    override fun onCreate() {
        super.onCreate()
        getDependenciesProvider()
    }

    override fun getDependenciesProvider(): DependenciesProvider =
        dependenciesProvider ?: createDependenciesProvider(applicationContext).also {
            dependenciesProvider = it
        }
}
