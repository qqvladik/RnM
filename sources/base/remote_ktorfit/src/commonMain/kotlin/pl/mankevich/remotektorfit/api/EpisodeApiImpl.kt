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

    override suspend fun fetchEpisodesByIds(ids: List<Int>): List<EpisodeResponse> =
        rnmApi.fetchMultipleEpisodes(ids).map { it.mapToResponse() }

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
