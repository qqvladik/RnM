package pl.mankevich.episodeslistapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.core.API_URL
import pl.mankevich.core.EPISODE_RELATIVE_PATH
import pl.mankevich.core.util.formatSeasonAndEpisode
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_EPISODE
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_NAME

abstract class EpisodesListEntry : TypesafeComposableFeatureEntry<EpisodesListRoute>() {

    final override val featureRoute = EpisodesListRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$EPISODE_RELATIVE_PATH",
        ) {
            uriPattern = "$API_URL/$EPISODE_RELATIVE_PATH/" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_EPISODE={$ARG_EPISODE}"
        },
        // Without slash (/) after relative path
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$EPISODE_RELATIVE_PATH",
        ) {
            uriPattern = "$API_URL/$EPISODE_RELATIVE_PATH" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_EPISODE={$ARG_EPISODE}"
        })

    fun destination(
        name: String? = null,
        season: Int? = null,
        episode: Int? = null,
    ) = EpisodesListRoute(
        name = name,
        episode = formatSeasonAndEpisode(season, episode)
    )
}
