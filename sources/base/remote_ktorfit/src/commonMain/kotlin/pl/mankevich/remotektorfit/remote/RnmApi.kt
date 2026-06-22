package pl.mankevich.remotektorfit.remote

import pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse
import pl.mankevich.remotektorfit.remote.dto.CharactersListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodeKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodesListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationsListKtorResponse

interface RnmApi {

    suspend fun fetchAllCharacters(
        page: Int = 1,
        name: String = "",
        status: String = "",
        species: String = "",
        type: String = "",
        gender: String = "",
    ): CharactersListKtorResponse

    suspend fun fetchAllLocations(
        page: Int = 1,
        name: String = "",
        type: String = "",
        dimension: String = "",
    ): LocationsListKtorResponse

    suspend fun fetchAllEpisodes(
        page: Int = 1,
        name: String = "",
        episode: String = "",
    ): EpisodesListKtorResponse

    suspend fun fetchMultipleCharacters(ids: List<Int>): List<CharacterKtorResponse>

    suspend fun fetchMultipleEpisodes(ids: List<Int>): List<EpisodeKtorResponse>

    suspend fun fetchSingleLocation(id: Int): LocationKtorResponse

    suspend fun fetchSingleCharacter(id: Int): CharacterKtorResponse

    suspend fun fetchSingleEpisode(id: Int): EpisodeKtorResponse
}
