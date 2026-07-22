package pl.mankevich.dikotlininject.di

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import me.tatarka.inject.annotations.Provides
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.databaseroom.dao.CharacterDaoImpl
import pl.mankevich.databaseroom.dao.EpisodeDaoImpl
import pl.mankevich.databaseroom.dao.LocationDaoImpl
import pl.mankevich.databaseroom.dao.RelationsDaoImpl
import pl.mankevich.databaseroom.room.RnmDatabase
import pl.mankevich.databaseroom.room.buildRnmDatabase

interface StorageKiModule {

    @Provides
    @AppScope
    fun database(platformContext: PlatformContext): RnmDatabase =
        rnmDatabaseBuilder(platformContext).buildRnmDatabase(ioDispatcher)

    @Provides
    @AppScope
    fun characterDao(db: RnmDatabase): CharacterDao =
        CharacterDaoImpl(db.getCharacterDao(), db.getCharacterPageKeyDao())

    @Provides
    @AppScope
    fun episodeDao(db: RnmDatabase): EpisodeDao =
        EpisodeDaoImpl(db.getEpisodeDao(), db.getEpisodePageKeyDao())

    @Provides
    @AppScope
    fun locationDao(db: RnmDatabase): LocationDao =
        LocationDaoImpl(db.getLocationDao(), db.getEpisodeCharacterDao())

    @Provides
    @AppScope
    fun relationsDao(db: RnmDatabase): RelationsDao =
        RelationsDaoImpl(db.getRelationsDao())

    // @AppScope where di_dagger's RoomModule leaves this unscoped — an intentional divergence.
    // The Transaction is a stateless closure over the @AppScope database, so one instance per
    // process is observationally identical to one per injection point, and avoids allocating a
    // fresh object for each of the three repositories and their paging creators.
    @Provides
    @AppScope
    fun transaction(db: RnmDatabase): Transaction = object : Transaction {
        override suspend fun <R> invoke(block: suspend () -> R): R =
            db.useWriterConnection { transactor ->
                transactor.immediateTransaction { block() }
            }
    }
}
