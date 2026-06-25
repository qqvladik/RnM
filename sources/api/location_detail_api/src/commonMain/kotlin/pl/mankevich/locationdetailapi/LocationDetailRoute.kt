package pl.mankevich.locationdetailapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.locationdetailapi.LocationDetailRoute.Companion.ARG_LOCATION_ID

@Serializable
data class LocationDetailRoute(
    @SerialName(ARG_LOCATION_ID)
    val locationId: Int
) {
    companion object {
        const val ARG_LOCATION_ID = "locationId"
    }
}
