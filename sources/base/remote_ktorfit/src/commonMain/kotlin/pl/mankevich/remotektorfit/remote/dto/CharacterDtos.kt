package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.Serializable

// List wrapper fully defaulted: a 404 body deserializes to info=zeroed, results=empty (404 -> empty).
@Serializable
data class CharactersListKtorResponse(
    val info: InfoKtorResponse = InfoKtorResponse(),
    val results: List<CharacterKtorResponse> = emptyList(),
)

// `id` is required (no default) so a single-character 404 throws (matches remote_retrofit, which
// does not catch 404 on single fetches). Remaining fields defaulted for robustness.
@Serializable
data class CharacterKtorResponse(
    val id: Int,
    val name: String = "",
    val status: String = "",
    val species: String = "",
    val type: String = "",
    val gender: String = "",
    val origin: LocationShortKtorResponse = LocationShortKtorResponse(),
    val location: LocationShortKtorResponse = LocationShortKtorResponse(),
    val image: String = "",
    val episode: List<String> = emptyList(),
)

@Serializable
data class LocationShortKtorResponse(
    val name: String = "",
    val url: String = "",
)
