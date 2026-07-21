package pl.mankevich.databaseroom.di

import android.content.Context
import androidx.room.Room
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import dagger.Module
import dagger.Provides
import kotlinx.coroutines.Dispatchers
import pl.mankevich.core.di.FeatureScope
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

@Module
class RoomModule {

    @FeatureScope
    @Provides
    fun provideDataBase(context: Context): RnmDatabase =
        Room.databaseBuilder<RnmDatabase>(context, RnmDatabase.DATABASE_NAME)
            .buildRnmDatabase(Dispatchers.IO)

    @FeatureScope
    @Provides
    fun provideCharacterDao(rnmDatabase: RnmDatabase): CharacterDao =
        CharacterDaoImpl(rnmDatabase.getCharacterDao(), rnmDatabase.getCharacterPageKeyDao())

    @FeatureScope
    @Provides
    fun provideEpisodeDao(rnmDatabase: RnmDatabase): EpisodeDao =
        EpisodeDaoImpl(rnmDatabase.getEpisodeDao(), rnmDatabase.getEpisodePageKeyDao())

    @FeatureScope
    @Provides
    fun provideLocationDao(rnmDatabase: RnmDatabase): LocationDao =
        LocationDaoImpl(rnmDatabase.getLocationDao(), rnmDatabase.getEpisodeCharacterDao())

    @FeatureScope
    @Provides
    fun provideRelationsDao(rnmDatabase: RnmDatabase): RelationsDao =
        RelationsDaoImpl(rnmDatabase.getRelationsDao())

    @Provides
    fun provideTransaction(rnmDatabase: RnmDatabase): Transaction =
        object : Transaction {
            override suspend fun <R> invoke(block: suspend () -> R): R =
                rnmDatabase.useWriterConnection { transactor ->
                    transactor.immediateTransaction { block() }
                }
        }
}
