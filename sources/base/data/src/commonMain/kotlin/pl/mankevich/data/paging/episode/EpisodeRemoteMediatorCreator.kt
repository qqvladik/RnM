package pl.mankevich.data.paging.episode

import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.EpisodeFilter
import pl.mankevich.remoteapi.api.EpisodeApi

class EpisodeRemoteMediatorCreator(
    private val episodeRemoteMediatorCreatorOnline: EpisodeRemoteMediatorCreatorOnline,
) {

    fun create(isOnline: Boolean, episodeFilter: EpisodeFilter): EpisodeRemoteMediator? {
        return if (isOnline) {
            episodeRemoteMediatorCreatorOnline.create(episodeFilter)
        } else {
            null
        }
    }
}

class EpisodeRemoteMediatorCreatorOnline(
    private val transaction: Transaction,
    private val episodeDao: EpisodeDao,
    private val relationsDao: RelationsDao,
    private val episodeApi: EpisodeApi,
) {
    fun create(episodeFilter: EpisodeFilter): EpisodeRemoteMediator =
        EpisodeRemoteMediator(transaction, episodeDao, relationsDao, episodeApi, episodeFilter)
}
