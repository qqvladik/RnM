package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides
import pl.mankevich.dependencies.DependenciesProvider

// The single kmp DI graph. Implements DependenciesProvider (the only Provider the UI needs):
// kotlin-inject generates its accessors — featureEntries (NavigationProvider), getViewModelFactory(),
// and the nine provideLoad…UseCase() (DomainProvider) — from the module @Provides above.
// Construct with `RnmKmpComponent::class.create(platformContext)` (spike finding #3).
@Component
@AppScope
abstract class RnmKmpComponent(
    @get:Provides val platformContext: PlatformContext,
) : DependenciesProvider,
    StorageKiModule,
    NetworkKiModule,
    DataKiModule,
    DomainKiModule,
    FeatureKiModule {

    companion object
}
