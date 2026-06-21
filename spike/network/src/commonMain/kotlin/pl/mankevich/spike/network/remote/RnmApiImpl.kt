package pl.mankevich.spike.network.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import pl.mankevich.spike.network.remote.dto.CharactersListDto

private const val CHARACTERS_URL = "https://rickandmortyapi.com/api/character"

// Plain Ktor implementation of RnmApi. The R&M API returns 404 for an empty filter result; since
// every DTO field has a default + ignoreUnknownKeys is on, that body deserializes to an empty list
// instead of throwing — good enough for the spike.
class RnmApiImpl(
    private val client: HttpClient,
) : RnmApi {

    override suspend fun fetchCharacters(
        page: Int,
        name: String,
        status: String,
        species: String,
        type: String,
        gender: String,
    ): CharactersListDto = client.get(CHARACTERS_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (status.isNotEmpty()) parameter("status", status)
        if (species.isNotEmpty()) parameter("species", species)
        if (type.isNotEmpty()) parameter("type", type)
        if (gender.isNotEmpty()) parameter("gender", gender)
    }.body()
}
