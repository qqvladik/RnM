package pl.mankevich.characterdetailapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.characterdetailapi.CharacterDetailRoute.Companion.ARG_CHARACTER_ID

@Serializable
data class CharacterDetailRoute(
    @SerialName(ARG_CHARACTER_ID)
    val characterId: Int
) {
    companion object {
        const val ARG_CHARACTER_ID = "characterId"
    }
}
