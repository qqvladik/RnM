package pl.mankevich.locationslistapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_DIMENSION
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_NAME
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_TYPE

@Serializable
data class LocationsListRoute(
    @SerialName(ARG_NAME)
    val name: String? = null,
    @SerialName(ARG_TYPE)
    val type: String? = null,
    @SerialName(ARG_DIMENSION)
    val dimension: String? = null
) {
    companion object {
        const val ARG_NAME = "name"
        const val ARG_TYPE = "type"
        const val ARG_DIMENSION = "dimension"
    }
}
