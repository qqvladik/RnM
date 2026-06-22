package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class LocationsListKtorResponse(
    val info: InfoKtorResponse = InfoKtorResponse(),
    val results: List<LocationKtorResponse> = emptyList(),
)

@Serializable
data class LocationKtorResponse(
    val id: Int,
    val name: String = "",
    val type: String = "",
    val dimension: String = "",
    val residents: List<String> = emptyList(),
)
