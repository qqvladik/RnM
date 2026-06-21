package pl.mankevich.spike.network.remote.dto

import kotlinx.serialization.Serializable

// kotlinx.serialization replaces Gson. @Serializable is ignored by the legacy Gson stack, so the
// same DTO shape would work in remote_api for both stacks (see 007 §2).
@Serializable
data class CharactersListDto(
    val info: InfoDto = InfoDto(),
    val results: List<CharacterDto> = emptyList(),
)

@Serializable
data class InfoDto(
    val count: Int = 0,
    val pages: Int = 0,
    val next: String? = null,
    val prev: String? = null,
)

@Serializable
data class CharacterDto(
    val id: Int,
    val name: String,
    val status: String,
    val species: String,
    val type: String,
    val gender: String,
    val origin: LocationShortDto = LocationShortDto(),
    val location: LocationShortDto = LocationShortDto(),
    val image: String = "",
    val episode: List<String> = emptyList(),
)

@Serializable
data class LocationShortDto(
    val name: String = "",
    val url: String = "",
)
