package pl.mankevich.episodedetailapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.episodedetailapi.EpisodeDetailRoute.Companion.ARG_EPISODE_ID

@Serializable
data class EpisodeDetailRoute(
    @SerialName(ARG_EPISODE_ID)
    val episodeId: Int
) {
    companion object {
        const val ARG_EPISODE_ID = "episodeId"
    }
}
