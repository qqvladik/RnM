package pl.mankevich.spike.network.remote

import pl.mankevich.spike.network.remote.dto.CharactersListDto

// Same shape as the legacy Retrofit RnmApi. With Ktorfit this would carry @GET/@Query annotations
// and be implemented by generated code; here it's a hand-written Ktor impl (see RnmApiImpl).
interface RnmApi {

    suspend fun fetchCharacters(
        page: Int = 1,
        name: String = "",
        status: String = "",
        species: String = "",
        type: String = "",
        gender: String = "",
    ): CharactersListDto
}
