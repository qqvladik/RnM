package pl.mankevich.remotektorfit.api

import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.query.EpisodeFilterQuery
import pl.mankevich.remoteapi.response.EpisodeResponse
import pl.mankevich.remoteapi.response.EpisodesListResponse
import pl.mankevich.remotektorfit.remote.RnmApi
import pl.mankevich.remotektorfit.remote.dto.EpisodeKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodesListKtorResponse
import pl.mankevich.remotektorfit.remote.obtainId

class EpisodeApiImpl(
    private val rnmApi: RnmApi,
) : EpisodeApi {

    override suspend fun fetchEpisodeById(id: Int): EpisodeResponse =
        rnmApi.fetchSingleEpisode(id).mapToResponse()

    // The API returns a JSON array for two-or-more ids but a bare object for exactly one, so the
    // single-id case must go through the single-entity endpoint or decoding fails (TECH-DEBT #13).
    override suspend fun fetchEpisodesByIds(ids: List<Int>): List<EpisodeResponse> =
        if (ids.size == 1) listOf(rnmApi.fetchSingleEpisode(ids.single()).mapToResponse())
        else rnmApi.fetchMultipleEpisodes(ids).map { it.mapToResponse() }

    override suspend fun fetchEpisodesList(
        page: Int,
        filter: EpisodeFilterQuery,
    ): EpisodesListResponse = rnmApi.fetchAllEpisodes(
        page = page,
        name = filter.name,
        episode = filter.episode,
    ).mapToResponse()
}

private fun EpisodesListKtorResponse.mapToResponse() = EpisodesListResponse(
    info = info.mapToResponse(),
    episodesResponse = results.map { it.mapToResponse() },
)

private fun EpisodeKtorResponse.mapToResponse() = EpisodeResponse(
    id = id,
    name = name,
    airDate = airDate,
    episode = episode,
    characterIds = characters.map { it.obtainId()!! },
)
