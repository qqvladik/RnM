package pl.mankevich.databaseapi.dao

import kotlinx.coroutines.flow.Flow

interface RelationsDao {

    suspend fun insertCharacterEpisodes(characterId: Int, episodeIds: List<Int>)

    suspend fun insertLocationCharacters(locationId: Int, characterIds: List<Int>)

    suspend fun insertEpisodeCharacters(episodeId: Int, characterIds: List<Int>)

    fun getEpisodeIdsByCharacterId(characterId: Int): Flow<List<Int>>

    fun getCharacterIdsByEpisodeId(episodeId: Int): Flow<List<Int>>

    fun getCharacterIdsByLocationId(locationId: Int): Flow<List<Int>>
}