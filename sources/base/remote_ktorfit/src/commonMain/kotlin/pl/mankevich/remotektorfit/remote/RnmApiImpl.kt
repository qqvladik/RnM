package pl.mankevich.remotektorfit.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse
import pl.mankevich.remotektorfit.remote.dto.CharactersListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodeKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodesListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationsListKtorResponse

private const val CHARACTER_URL = "$API_URL/$CHARACTER_RELATIVE_PATH"
private const val EPISODE_URL = "$API_URL/$EPISODE_RELATIVE_PATH"
private const val LOCATION_URL = "$API_URL/$LOCATION_RELATIVE_PATH"

// Plain Ktor implementation of RnmApi. The R&M API returns 404 for an empty filter result; with
// expectSuccess=false (default) + lenient JSON + fully-defaulted list DTOs, that body deserializes
// to an empty list instead of throwing — replacing remote_retrofit's explicit `catch (404)`.
class RnmApiImpl(
    private val client: HttpClient,
) : RnmApi {

    override suspend fun fetchAllCharacters(
        page: Int, name: String, status: String, species: String, type: String, gender: String,
    ): CharactersListKtorResponse = client.get(CHARACTER_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (status.isNotEmpty()) parameter("status", status)
        if (species.isNotEmpty()) parameter("species", species)
        if (type.isNotEmpty()) parameter("type", type)
        if (gender.isNotEmpty()) parameter("gender", gender)
    }.body()

    override suspend fun fetchAllLocations(
        page: Int, name: String, type: String, dimension: String,
    ): LocationsListKtorResponse = client.get(LOCATION_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (type.isNotEmpty()) parameter("type", type)
        if (dimension.isNotEmpty()) parameter("dimension", dimension)
    }.body()

    override suspend fun fetchAllEpisodes(
        page: Int, name: String, episode: String,
    ): EpisodesListKtorResponse = client.get(EPISODE_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (episode.isNotEmpty()) parameter("episode", episode)
    }.body()

    override suspend fun fetchMultipleCharacters(ids: List<Int>): List<CharacterKtorResponse> =
        client.get("$CHARACTER_URL/${ids.joinToString(",")}").body()

    override suspend fun fetchMultipleEpisodes(ids: List<Int>): List<EpisodeKtorResponse> =
        client.get("$EPISODE_URL/${ids.joinToString(",")}").body()

    override suspend fun fetchSingleLocation(id: Int): LocationKtorResponse =
        client.get("$LOCATION_URL/$id").body()

    override suspend fun fetchSingleCharacter(id: Int): CharacterKtorResponse =
        client.get("$CHARACTER_URL/$id").body()

    override suspend fun fetchSingleEpisode(id: Int): EpisodeKtorResponse =
        client.get("$EPISODE_URL/$id").body()
}
