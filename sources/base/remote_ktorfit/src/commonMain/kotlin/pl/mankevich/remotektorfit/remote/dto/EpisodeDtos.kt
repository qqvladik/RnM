package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EpisodesListKtorResponse(
    val info: InfoKtorResponse = InfoKtorResponse(),
    val results: List<EpisodeKtorResponse> = emptyList(),
)

@Serializable
data class EpisodeKtorResponse(
    val id: Int,
    val name: String = "",
    @SerialName("air_date") val airDate: String = "",
    val episode: String = "",
    val characters: List<String> = emptyList(),
)
