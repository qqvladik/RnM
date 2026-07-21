package pl.mankevich.rnm

import android.content.Context
import pl.mankevich.dependencies.DependenciesProvider
import pl.mankevich.dikotlininject.di.PlatformContext
import pl.mankevich.dikotlininject.di.RnmKmpComponent
import pl.mankevich.dikotlininject.di.create

/**
 * KMP (kotlin-inject) stack seam. Builds the single [RnmKmpComponent] graph via the kotlin-inject
 * generated `create` extension, wrapping the Android [Context] in the [PlatformContext] android actual.
 */
fun createDependenciesProvider(context: Context): DependenciesProvider =
    RnmKmpComponent::class.create(PlatformContext(context))
