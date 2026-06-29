package pl.mankevich.characterdetail.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterdetail.presentation.viewmodel.CharacterDetailViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase

@Module
object CharacterDetailViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(CharacterDetailViewModel::class)
    fun provideCharacterDetailViewModelFactory(
        loadCharacterDetailUseCase: LoadCharacterDetailUseCase,
        loadEpisodesByCharacterIdUseCase: LoadEpisodesByCharacterIdUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<CharacterDetailViewModel> {
            override fun create(handle: SavedStateHandle): CharacterDetailViewModel =
                CharacterDetailViewModel(handle, loadCharacterDetailUseCase, loadEpisodesByCharacterIdUseCase)
        }
}
