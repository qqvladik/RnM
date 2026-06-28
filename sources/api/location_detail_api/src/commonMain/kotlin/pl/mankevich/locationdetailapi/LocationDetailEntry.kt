package pl.mankevich.locationdetailapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.core.API_URL
import pl.mankevich.core.LOCATION_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry
import pl.mankevich.locationdetailapi.LocationDetailRoute.Companion.ARG_LOCATION_ID

abstract class LocationDetailEntry : TypesafeComposableFeatureEntry<LocationDetailRoute>() {

    final override val featureRoute = LocationDetailRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(navDeepLink(
        route = featureRoute,
        basePath = "$API_URL/$LOCATION_RELATIVE_PATH"
    ) {
        uriPattern = "$API_URL/$LOCATION_RELATIVE_PATH/{$ARG_LOCATION_ID}"
    })

    fun destination(locationId: Int) = LocationDetailRoute(locationId)
}
