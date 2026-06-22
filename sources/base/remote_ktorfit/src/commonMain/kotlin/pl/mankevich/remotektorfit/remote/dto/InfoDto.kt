package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.Serializable

// All fields defaulted so a 404 error body ({"error": "..."}) deserializes to a zeroed Info.
@Serializable
data class InfoKtorResponse(
    val count: Int = 0,
    val pages: Int = 0,
    val next: String? = null,
    val prev: String? = null,
)
