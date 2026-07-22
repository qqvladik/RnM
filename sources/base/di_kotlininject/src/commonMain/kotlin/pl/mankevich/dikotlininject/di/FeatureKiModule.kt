package pl.mankevich.dikotlininject.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import me.tatarka.inject.annotations.IntoMap
import me.tatarka.inject.annotations.Provides
import pl.mankevich.characterdetail.CharacterDetailEntryImpl
import pl.mankevich.characterdetail.presentation.viewmodel.CharacterDetailViewModel
import pl.mankevich.characterdetailapi.CharacterDetailEntry
import pl.mankevich.characterslist.CharactersListEntryImpl
import pl.mankevich.characterslist.presentation.viewmodel.CharactersListViewModel
import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.coreui.navigation.FeatureEntries
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import pl.mankevich.dikotlininject.viewmodel.KotlinInjectViewModelFactory
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase
import pl.mankevich.episodedetail.EpisodeDetailEntryImpl
import pl.mankevich.episodedetail.presentation.viewmodel.EpisodeDetailViewModel
import pl.mankevich.episodedetailapi.EpisodeDetailEntry
import pl.mankevich.episodeslist.EpisodesListEntryImpl
import pl.mankevich.episodeslist.presentation.viewmodel.EpisodesListViewModel
import pl.mankevich.episodeslistapi.EpisodesListEntry
import pl.mankevich.locationdetail.LocationDetailEntryImpl
import pl.mankevich.locationdetail.presentation.viewmodel.LocationDetailViewModel
import pl.mankevich.locationdetailapi.LocationDetailEntry
import pl.mankevich.locationslist.LocationsListEntryImpl
import pl.mankevich.locationslist.presentation.viewmodel.LocationsListViewModel
import pl.mankevich.locationslistapi.LocationsListEntry
import kotlin.reflect.KClass

interface FeatureKiModule {

    // ---- feature entries (KClass-keyed multibinding — no Class bridge needed on the kmp side) ----

    @Provides
    @IntoMap
    fun charactersListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        CharactersListEntry::class to CharactersListEntryImpl()

    @Provides
    @IntoMap
    fun characterDetailEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        CharacterDetailEntry::class to CharacterDetailEntryImpl()

    @Provides
    @IntoMap
    fun episodesListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        EpisodesListEntry::class to EpisodesListEntryImpl()

    @Provides
    @IntoMap
    fun episodeDetailEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        EpisodeDetailEntry::class to EpisodeDetailEntryImpl()

    @Provides
    @IntoMap
    fun locationsListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        LocationsListEntry::class to LocationsListEntryImpl()

    @Provides
    @IntoMap
    fun locationDetailEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        LocationDetailEntry::class to LocationDetailEntryImpl()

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

    @Provides
    @IntoMap
    fun characterDetailViewModelFactory(
        loadCharacterDetailUseCase: LoadCharacterDetailUseCase,
        loadEpisodesByCharacterIdUseCase: LoadEpisodesByCharacterIdUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        CharacterDetailViewModel::class to object : ViewModelAssistedFactory<CharacterDetailViewModel> {
            override fun create(handle: SavedStateHandle): CharacterDetailViewModel =
                CharacterDetailViewModel(handle, loadCharacterDetailUseCase, loadEpisodesByCharacterIdUseCase)
        }

    @Provides
    @IntoMap
    fun episodesListViewModelFactory(
        loadEpisodesListUseCase: LoadEpisodesListUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        EpisodesListViewModel::class to object : ViewModelAssistedFactory<EpisodesListViewModel> {
            override fun create(handle: SavedStateHandle): EpisodesListViewModel =
                EpisodesListViewModel(handle, loadEpisodesListUseCase)
        }

    @Provides
    @IntoMap
    fun episodeDetailViewModelFactory(
        loadEpisodeDetailUseCase: LoadEpisodeDetailUseCase,
        loadCharactersByEpisodeIdUseCase: LoadCharactersByEpisodeIdUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        EpisodeDetailViewModel::class to object : ViewModelAssistedFactory<EpisodeDetailViewModel> {
            override fun create(handle: SavedStateHandle): EpisodeDetailViewModel =
                EpisodeDetailViewModel(handle, loadEpisodeDetailUseCase, loadCharactersByEpisodeIdUseCase)
        }

    @Provides
    @IntoMap
    fun locationsListViewModelFactory(
        loadLocationsListUseCase: LoadLocationsListUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        LocationsListViewModel::class to object : ViewModelAssistedFactory<LocationsListViewModel> {
            override fun create(handle: SavedStateHandle): LocationsListViewModel =
                LocationsListViewModel(handle, loadLocationsListUseCase)
        }

    @Provides
    @IntoMap
    fun locationDetailViewModelFactory(
        loadLocationDetailUseCase: LoadLocationDetailUseCase,
        loadCharactersByLocationIdUseCase: LoadCharactersByLocationIdUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        LocationDetailViewModel::class to object : ViewModelAssistedFactory<LocationDetailViewModel> {
            override fun create(handle: SavedStateHandle): LocationDetailViewModel =
                LocationDetailViewModel(handle, loadLocationDetailUseCase, loadCharactersByLocationIdUseCase)
        }

    // ---- aggregates exposed to the app via DependenciesProvider ----

    // Both aggregates are @AppScope. They are read from composables — `featureEntries` in
    // Navigation() and `getViewModelFactory()` in every *EntryImpl — so an unscoped provider would
    // rebuild the whole map (6 EntryImpls / 6 assisted factories + their 9 use cases) on every
    // recomposition, and hand NavHost a new FeatureEntries identity each time.
    //
    // Nothing here is per-screen state: the six EntryImpls are stateless no-arg objects, and the
    // assisted factories only close over use cases (themselves stateless wrappers over the
    // @AppScope repositories). ViewModel freshness is NOT affected — it comes from
    // `rememberFeatureViewModel`'s `viewModel { }`, which is keyed on the NavBackStackEntry's
    // ViewModelStore, so each nav entry still gets its own instance from this shared factory.
    //
    // Matches di_dagger, where both are @FeatureScope on the app-lifetime AppComponent.

    @Provides
    @AppScope
    fun provideFeatureEntries(
        entries: Map<KClass<out FeatureEntry<*>>, FeatureEntry<*>>,
    ): FeatureEntries = entries

    @Provides
    @AppScope
    fun provideViewModelFactory(
        factories: Map<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>>,
    ): ViewModelFactory = KotlinInjectViewModelFactory(factories)
}
