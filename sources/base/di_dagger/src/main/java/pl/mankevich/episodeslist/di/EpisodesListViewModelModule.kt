package pl.mankevich.episodeslist.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.episodeslist.presentation.viewmodel.EpisodesListViewModel
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase

@Module
object EpisodesListViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(EpisodesListViewModel::class)
    fun provideEpisodesListViewModelFactory(
        loadEpisodesListUseCase: LoadEpisodesListUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<EpisodesListViewModel> {
            override fun create(handle: SavedStateHandle): EpisodesListViewModel =
                EpisodesListViewModel(handle, loadEpisodesListUseCase)
        }
}
