package pl.mankevich.spike.network.data

import pl.mankevich.spike.network.model.Character

interface CharactersRepository {
    suspend fun getCharacters(name: String = ""): List<Character>
}
