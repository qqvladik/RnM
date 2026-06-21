package pl.mankevich.spike.network.data

import pl.mankevich.spike.network.model.Character
import pl.mankevich.spike.network.model.LocationShort
import pl.mankevich.spike.network.remote.RnmApi
import pl.mankevich.spike.network.remote.dto.CharacterDto
import pl.mankevich.spike.network.remote.dto.LocationShortDto
import pl.mankevich.spike.network.remote.obtainId

/**
 * DI-agnostic implementation (007 §3): a plain constructor, NO framework annotations.
 * Both the Dagger (legacy) and kotlin-inject (new) wiring construct it explicitly — here the
 * kotlin-inject wiring lives in [pl.mankevich.spike.network.di.NetworkComponent].
 */
class CharactersRepositoryImpl(
    private val api: RnmApi,
) : CharactersRepository {

    override suspend fun getCharacters(name: String): List<Character> =
        api.fetchCharacters(name = name).results.map { it.toCharacter() }
}

private fun CharacterDto.toCharacter() = Character(
    id = id,
    name = name,
    status = status,
    species = species,
    type = type,
    gender = gender,
    origin = origin.toLocationShort(),
    location = location.toLocationShort(),
    image = image,
)

private fun LocationShortDto.toLocationShort() = LocationShort(
    id = url.obtainId(),
    name = name,
)
