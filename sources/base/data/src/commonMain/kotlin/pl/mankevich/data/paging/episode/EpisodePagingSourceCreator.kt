package pl.mankevich.data.paging.episode

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Episode
import pl.mankevich.model.EpisodeFilter

class EpisodePagingSourceCreator(
    private val episodePagingSourceCreatorOnline: EpisodePagingSourceCreatorOnline,
    private val episodePagingSourceCreatorOffline: EpisodePagingSourceCreatorOffline,
) {

    fun create(isOnline: Boolean, episodeFilter: EpisodeFilter): PagingSource<Episode> {
        return if (isOnline) {
            episodePagingSourceCreatorOnline.create(episodeFilter)
        } else {
            episodePagingSourceCreatorOffline.create(episodeFilter)
        }
    }
}

class EpisodePagingSourceCreatorOnline(
    private val episodeDao: EpisodeDao,
    private val transaction: Transaction,
) {
    fun create(episodeFilter: EpisodeFilter): EpisodePagingSourceOnline =
        EpisodePagingSourceOnline(episodeDao, transaction, episodeFilter)
}

class EpisodePagingSourceCreatorOffline(
    private val episodeDao: EpisodeDao,
    private val transaction: Transaction,
) {
    fun create(episodeFilter: EpisodeFilter): EpisodePagingSourceOffline =
        EpisodePagingSourceOffline(episodeDao, transaction, episodeFilter)
}
