package pl.mankevich.dikotlininject.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import me.tatarka.inject.annotations.IntoMap
import me.tatarka.inject.annotations.Provides
import pl.mankevich.characterslist.CharactersListEntryImpl
import pl.mankevich.characterslist.presentation.viewmodel.CharactersListViewModel
import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.coreui.navigation.FeatureEntries
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import pl.mankevich.dikotlininject.viewmodel.KotlinInjectViewModelFactory
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import kotlin.reflect.KClass

interface FeatureKiModule {

    // ---- feature entries (KClass-keyed multibinding — no Class bridge needed on the kmp side) ----

    @Provides
    @IntoMap
    fun charactersListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        CharactersListEntry::class to CharactersListEntryImpl()

    // ---- ViewModel assisted factories ----

    @Provides
    @IntoMap
    fun charactersListViewModelFactory(
        loadCharactersListUseCase: LoadCharactersListUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        CharactersListViewModel::class to object : ViewModelAssistedFactory<CharactersListViewModel> {
            override fun create(handle: SavedStateHandle): CharactersListViewModel =
                CharactersListViewModel(handle, loadCharactersListUseCase)
        }

    // ---- aggregates exposed to the app via DependenciesProvider ----

    @Provides
    fun provideFeatureEntries(
        entries: Map<KClass<out FeatureEntry<*>>, FeatureEntry<*>>,
    ): FeatureEntries = entries

    @Provides
    fun provideViewModelFactory(
        factories: Map<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>>,
    ): ViewModelFactory = KotlinInjectViewModelFactory(factories)
}
