package pl.mankevich.remotektorfit.api

import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.query.CharacterFilterQuery
import pl.mankevich.remoteapi.response.CharacterResponse
import pl.mankevich.remoteapi.response.CharactersListResponse
import pl.mankevich.remoteapi.response.InfoResponse
import pl.mankevich.remoteapi.response.LocationShortResponse
import pl.mankevich.remotektorfit.remote.RnmApi
import pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse
import pl.mankevich.remotektorfit.remote.dto.CharactersListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.InfoKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationShortKtorResponse
import pl.mankevich.remotektorfit.remote.obtainId
import pl.mankevich.remotektorfit.remote.obtainPage

// DI-agnostic: plain constructor, no @Inject (ADR 007 §3). Wiring lives in di_kotlininject (Plan 07).
class CharacterApiImpl(
    private val rnmApi: RnmApi,
) : CharacterApi {

    override suspend fun fetchCharacterById(id: Int): CharacterResponse =
        rnmApi.fetchSingleCharacter(id).mapToResponse()

    // The API returns a JSON array for two-or-more ids but a bare object for exactly one, so the
    // single-id case must go through the single-entity endpoint or decoding fails (TECH-DEBT #13).
    override suspend fun fetchCharactersByIds(ids: List<Int>): List<CharacterResponse> =
        if (ids.size == 1) listOf(rnmApi.fetchSingleCharacter(ids.single()).mapToResponse())
        else rnmApi.fetchMultipleCharacters(ids).map { it.mapToResponse() }

    override suspend fun fetchCharactersList(
        page: Int,
        filter: CharacterFilterQuery,
    ): CharactersListResponse = rnmApi.fetchAllCharacters(
        page = page,
        name = filter.name,
        status = filter.status,
        species = filter.species,
        type = filter.type,
        gender = filter.gender,
    ).mapToResponse()
}

internal fun InfoKtorResponse.mapToResponse() = InfoResponse(
    count = count,
    pages = pages,
    next = next.obtainPage(),
    prev = prev.obtainPage(),
)

private fun CharactersListKtorResponse.mapToResponse() = CharactersListResponse(
    info = info.mapToResponse(),
    charactersResponse = results.map { it.mapToResponse() },
)

private fun CharacterKtorResponse.mapToResponse() = CharacterResponse(
    id = id,
    name = name,
    status = status,
    species = species,
    type = type,
    gender = gender,
    origin = origin.mapToResponse(),
    location = location.mapToResponse(),
    image = image,
    episodeIds = episode.map { it.obtainId()!! },
)

private fun LocationShortKtorResponse.mapToResponse() = LocationShortResponse(
    id = url.obtainId(),
    name = name,
)
