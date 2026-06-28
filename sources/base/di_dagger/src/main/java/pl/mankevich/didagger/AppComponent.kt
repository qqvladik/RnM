package pl.mankevich.didagger

import android.app.Application
import android.content.Context
import dagger.Component
import pl.mankevich.characterdetail.di.CharacterDetailViewModelModule
import pl.mankevich.characterslist.di.CharactersListViewModelModule
import pl.mankevich.core.di.AndroidDependenciesComponent
import pl.mankevich.core.di.AndroidDependenciesProvider
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.viewmodel.di.ViewModelFactoryModule
import pl.mankevich.data.di.DataComponent
import pl.mankevich.databaseroom.di.StorageRoomComponent
import pl.mankevich.dependencies.DependenciesProvider
import pl.mankevich.domain.di.DomainComponent
import pl.mankevich.domainapi.di.DomainProvider
import pl.mankevich.episodedetail.di.EpisodeDetailViewModelModule
import pl.mankevich.episodeslist.di.EpisodesListViewModelModule
import pl.mankevich.locationdetail.di.LocationDetailViewModelModule
import pl.mankevich.locationslist.di.LocationsListViewModelModule
import pl.mankevich.coreui.navigation.FeatureEntriesModule
import pl.mankevich.remoteretrofit.di.NetworkRetrofitComponent

@FeatureScope
@Component(
    dependencies = [
        AndroidDependenciesProvider::class,
        DomainProvider::class
    ],
    modules = [
        NavigationModule::class,
        FeatureEntriesModule::class,
        ViewModelFactoryModule::class,
        CharactersListViewModelModule::class,
        CharacterDetailViewModelModule::class,
        EpisodesListViewModelModule::class,
        EpisodeDetailViewModelModule::class,
        LocationsListViewModelModule::class,
        LocationDetailViewModelModule::class,
    ]
)
interface AppComponent : DependenciesProvider {

    companion object {

        fun init(
            context: Context
        ): AppComponent {
            val androidDependenciesProvider = AndroidDependenciesComponent.init(context)
            val networkProvider = NetworkRetrofitComponent.init(androidDependenciesProvider)
            val storageProvider = StorageRoomComponent.init(androidDependenciesProvider)
            val dataProvider = DataComponent.init(storageProvider, networkProvider)
            val domainProvider = DomainComponent.init(dataProvider)
            return DaggerAppComponent.factory()
                .create(
                    androidDependenciesProvider,
                    domainProvider
                )
        }
    }

    @Component.Factory
    interface Factory {

        fun create(
            androidDependenciesProvider: AndroidDependenciesProvider,
            domainProvider: DomainProvider
        ): AppComponent
    }

    fun inject(app: Application)
}
