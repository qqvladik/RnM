package pl.mankevich.coreui.navigation

import dagger.Module
import dagger.Provides
import pl.mankevich.core.di.FeatureScope

// Dagger emits Class-keyed multibindings (a @MapKey KClass value is unwrapped to java.lang.Class), but
// the commonMain FeatureEntries typealias is now KClass-keyed. This bridge adapts the internal
// Class-keyed map to the public KClass-keyed type. Lives in di_dagger (androidMain) where Class exists.
@Module
object FeatureEntriesModule {

    @Provides
    @FeatureScope
    fun provideFeatureEntries(
        entries: Map<Class<out FeatureEntry<*>>, @JvmSuppressWildcards FeatureEntry<*>>
    ): FeatureEntries = entries.mapKeys { (clazz, _) -> clazz.kotlin }
}
