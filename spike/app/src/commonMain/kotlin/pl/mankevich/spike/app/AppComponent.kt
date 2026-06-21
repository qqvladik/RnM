package pl.mankevich.spike.app

import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides
import pl.mankevich.spike.network.data.CharactersRepository
import pl.mankevich.spike.network.di.NetworkComponent

/**
 * App-level kotlin-inject graph. It pulls bindings from [NetworkComponent] across the module
 * boundary via the `@Component` parameter — the kotlin-inject equivalent of Dagger's
 * `@Component(dependencies = [...])` pattern this project already uses (see the feature
 * `*Component`s). KSP generates `AppComponent.create(networkComponent)`.
 *
 * This is the "centralised wiring" of 007 §3: the feature's ViewModel is constructed here from the
 * DI-agnostic [CharactersListViewModel] class, not inside the feature module.
 *
 * Unscoped on purpose: kotlin-inject forbids a child component repeating its parent's scope
 * (@AppScope lives on NetworkComponent). The ViewModel is created fresh and cached by viewModel{}.
 */
@Component
abstract class AppComponent(
    @Component val networkComponent: NetworkComponent,
) {

    abstract val charactersListViewModel: CharactersListViewModel

    @Provides
    fun provideCharactersListViewModel(repository: CharactersRepository): CharactersListViewModel =
        CharactersListViewModel(repository)

    companion object
}
