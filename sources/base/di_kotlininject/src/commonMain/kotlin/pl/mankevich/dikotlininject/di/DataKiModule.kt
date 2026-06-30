package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Provides
import pl.mankevich.data.paging.character.CharacterPagingSourceCreator
import pl.mankevich.data.paging.character.CharacterPagingSourceCreatorOffline
import pl.mankevich.data.paging.character.CharacterPagingSourceCreatorOnline
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreator
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreatorOnline
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreator
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreatorOffline
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreatorOnline
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreator
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreatorOnline
import pl.mankevich.data.paging.location.LocationPagingSourceCreator
import pl.mankevich.data.paging.location.LocationPagingSourceCreatorOffline
import pl.mankevich.data.paging.location.LocationPagingSourceCreatorOnline
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreator
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreatorOnline
import pl.mankevich.data.repository.CharacterRepositoryImpl
import pl.mankevich.data.repository.EpisodeRepositoryImpl
import pl.mankevich.data.repository.LocationRepositoryImpl
import pl.mankevich.data.repository.NetworkManager
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi

interface DataKiModule {

    @Provides
    @AppScope
    fun networkManager(): NetworkManager = NetworkManager(ioDispatcher)

    @Provides
    @AppScope
    fun characterRepository(
        characterApi: CharacterApi,
        characterDao: CharacterDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
    ): CharacterRepository = CharacterRepositoryImpl(
        characterApi = characterApi,
        characterDao = characterDao,
        relationsDao = relationsDao,
        transaction = transaction,
        characterPagingSourceCreator = CharacterPagingSourceCreator(
            CharacterPagingSourceCreatorOnline(characterDao, transaction),
            CharacterPagingSourceCreatorOffline(characterDao, transaction),
        ),
        characterRemoteMediatorCreator = CharacterRemoteMediatorCreator(
            CharacterRemoteMediatorCreatorOnline(transaction, characterDao, relationsDao, characterApi),
        ),
        networkManager = networkManager,
        dispatcher = ioDispatcher,
    )

    @Provides
    @AppScope
    fun episodeRepository(
        episodeApi: EpisodeApi,
        episodeDao: EpisodeDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
    ): EpisodeRepository = EpisodeRepositoryImpl(
        episodeApi = episodeApi,
        episodeDao = episodeDao,
        relationsDao = relationsDao,
        transaction = transaction,
        episodePagingSourceCreator = EpisodePagingSourceCreator(
            EpisodePagingSourceCreatorOnline(episodeDao, transaction),
            EpisodePagingSourceCreatorOffline(episodeDao, transaction),
        ),
        episodeRemoteMediatorCreator = EpisodeRemoteMediatorCreator(
            EpisodeRemoteMediatorCreatorOnline(transaction, episodeDao, relationsDao, episodeApi),
        ),
        networkManager = networkManager,
        dispatcher = ioDispatcher,
    )

    @Provides
    @AppScope
    fun locationRepository(
        locationApi: LocationApi,
        locationDao: LocationDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
    ): LocationRepository = LocationRepositoryImpl(
        locationApi = locationApi,
        locationDao = locationDao,
        relationsDao = relationsDao,
        locationPagingSourceCreator = LocationPagingSourceCreator(
            LocationPagingSourceCreatorOnline(locationDao, transaction),
            LocationPagingSourceCreatorOffline(locationDao, transaction),
        ),
        locationRemoteMediatorCreator = LocationRemoteMediatorCreator(
            LocationRemoteMediatorCreatorOnline(transaction, locationDao, relationsDao, locationApi),
        ),
        networkManager = networkManager,
        dispatcher = ioDispatcher,
    )
}
