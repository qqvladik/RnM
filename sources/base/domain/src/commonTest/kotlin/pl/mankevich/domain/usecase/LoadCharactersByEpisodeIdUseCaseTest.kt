package pl.mankevich.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import pl.mankevich.dataapi.dto.CharacterDetailResultDto
import pl.mankevich.dataapi.dto.CharactersResultDto
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter
import pl.mankevich.model.LocationShort
import kotlin.test.Test
import kotlin.test.assertEquals

class LoadCharactersByEpisodeIdUseCaseTest {

    private fun character(id: Int) = Character(
        id = id,
        name = "Name $id",
        status = "Alive",
        species = "Human",
        type = "",
        gender = "Male",
        origin = LocationShort(id = 1, name = "Earth"),
        location = LocationShort(id = 20, name = "Earth"),
        image = "",
    )

    private val repository = object : CharacterRepository {
        override suspend fun getCharactersPageFlow(characterFilter: CharacterFilter): CharactersResultDto =
            throw UnsupportedOperationException("not needed")

        override fun getCharacterDetail(characterId: Int): Flow<CharacterDetailResultDto> =
            throw UnsupportedOperationException("not needed")

        override fun getCharactersByEpisodeId(episodeId: Int): Flow<List<Character>> =
            flowOf(listOf(character(1), character(2)))

        override fun getCharactersByLocationId(locationId: Int): Flow<List<Character>> =
            throw UnsupportedOperationException("not needed")
    }

    @Test
    fun invoke_delegates_to_repository_getCharactersByEpisodeId() = runTest {
        val useCase = LoadCharactersByEpisodeIdUseCaseImpl(repository)

        val result = useCase(episodeId = 42).first()

        assertEquals(listOf(1, 2), result.map { it.id })
    }
}
