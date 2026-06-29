package pl.mankevich.locationslist.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase
import pl.mankevich.locationslist.presentation.viewmodel.LocationsListViewModel

@Module
object LocationsListViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(LocationsListViewModel::class)
    fun provideLocationsListViewModelFactory(
        loadLocationsListUseCase: LoadLocationsListUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<LocationsListViewModel> {
            override fun create(handle: SavedStateHandle): LocationsListViewModel =
                LocationsListViewModel(handle, loadLocationsListUseCase)
        }
}
