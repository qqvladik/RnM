package pl.mankevich.characterslist.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterslist.presentation.viewmodel.CharactersListViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase

@Module
object CharactersListViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(CharactersListViewModel::class)
    fun provideCharactersListViewModelFactory(
        loadCharactersListUseCase: LoadCharactersListUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<CharactersListViewModel> {
            override fun create(handle: SavedStateHandle): CharactersListViewModel =
                CharactersListViewModel(handle, loadCharactersListUseCase)
        }
}
