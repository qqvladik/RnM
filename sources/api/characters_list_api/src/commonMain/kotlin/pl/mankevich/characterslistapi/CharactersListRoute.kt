package pl.mankevich.characterslistapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_GENDER
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_NAME
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_SPECIES
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_STATUS
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_TYPE

@Serializable
data class CharactersListRoute(
    @SerialName(ARG_NAME)
    val name: String? = null,
    @SerialName(ARG_STATUS)
    val status: String? = null,
    @SerialName(ARG_SPECIES)
    val species: String? = null,
    @SerialName(ARG_GENDER)
    val gender: String? = null,
    @SerialName(ARG_TYPE)
    val type: String? = null
) {
    companion object {
        const val ARG_NAME = "name"
        const val ARG_STATUS = "status"
        const val ARG_SPECIES = "species"
        const val ARG_GENDER = "gender"
        const val ARG_TYPE = "type"
    }
}
