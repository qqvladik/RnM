package pl.mankevich.episodeslistapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_EPISODE
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_NAME

@Serializable
data class EpisodesListRoute(
    @SerialName(ARG_NAME)
    val name: String? = null,
    @SerialName(ARG_EPISODE)
    val episode: String? = null,
) {
    companion object {
        const val ARG_NAME = "name"
        const val ARG_EPISODE = "episode"
    }
}
