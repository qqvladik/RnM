package pl.mankevich.episodedetail.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.episodedetail.presentation.viewmodel.EpisodeDetailViewModel
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase

@Module
object EpisodeDetailViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(EpisodeDetailViewModel::class)
    fun provideEpisodeDetailViewModelFactory(
        loadEpisodeDetailUseCase: LoadEpisodeDetailUseCase,
        loadCharactersByEpisodeIdUseCase: LoadCharactersByEpisodeIdUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<EpisodeDetailViewModel> {
            override fun create(handle: SavedStateHandle): EpisodeDetailViewModel =
                EpisodeDetailViewModel(handle, loadEpisodeDetailUseCase, loadCharactersByEpisodeIdUseCase)
        }
}
