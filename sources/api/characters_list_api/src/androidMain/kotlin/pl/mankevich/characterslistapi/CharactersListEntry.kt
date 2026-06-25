package pl.mankevich.characterslistapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_GENDER
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_NAME
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_SPECIES
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_STATUS
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_TYPE
import pl.mankevich.core.API_URL
import pl.mankevich.core.CHARACTER_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry

abstract class CharactersListEntry : TypesafeComposableFeatureEntry<CharactersListRoute>() {

    final override val featureRoute = CharactersListRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$CHARACTER_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$CHARACTER_RELATIVE_PATH/" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_STATUS={$ARG_STATUS}" +
                    "&$ARG_SPECIES={$ARG_SPECIES}" +
                    "&$ARG_GENDER={$ARG_GENDER}" +
                    "&$ARG_TYPE={$ARG_TYPE}"
        },
        // Without slash (/) after relative path
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$CHARACTER_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$CHARACTER_RELATIVE_PATH" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_STATUS={$ARG_STATUS}" +
                    "&$ARG_SPECIES={$ARG_SPECIES}" +
                    "&$ARG_GENDER={$ARG_GENDER}" +
                    "&$ARG_TYPE={$ARG_TYPE}"
        },
    )

    fun destination(
        name: String? = null,
        status: String? = null,
        species: String? = null,
        gender: String? = null,
        type: String? = null
    ) = CharactersListRoute(
        name = name,
        status = status,
        species = species,
        gender = gender,
        type = type
    )
}
