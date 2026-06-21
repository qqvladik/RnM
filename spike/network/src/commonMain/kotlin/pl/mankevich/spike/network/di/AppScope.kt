package pl.mankevich.spike.network.di

import me.tatarka.inject.annotations.Scope

// kotlin-inject scope marker (analogous to Dagger's @FeatureScope / @Singleton). Put on the
// component and on the @Provides whose result should be a singleton within that component.
@Scope
annotation class AppScope
