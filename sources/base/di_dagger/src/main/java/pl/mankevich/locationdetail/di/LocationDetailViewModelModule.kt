package pl.mankevich.locationdetail.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.locationdetail.presentation.viewmodel.LocationDetailViewModel
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase

@Module
object LocationDetailViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(LocationDetailViewModel::class)
    fun provideLocationDetailViewModelFactory(
        loadLocationDetailUseCase: LoadLocationDetailUseCase,
        loadCharactersByLocationIdUseCase: LoadCharactersByLocationIdUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<LocationDetailViewModel> {
            override fun create(handle: SavedStateHandle): LocationDetailViewModel =
                LocationDetailViewModel(handle, loadLocationDetailUseCase, loadCharactersByLocationIdUseCase)
        }
}
