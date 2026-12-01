package pl.mankevich.remoteretrofit.api

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class CharacterApiImplTest {

    private val fixture = RnmApiFixture(::characterJson)
    private val characterApi = CharacterApiImpl(fixture.api)

    @After
    fun tearDown() = fixture.shutdown()

    @Test
    fun fetchCharactersByIds_decodes_bare_object_for_a_single_id() = runTest {
        val result = characterApi.fetchCharactersByIds(listOf(7))

        assertEquals("/character/7", fixture.lastRequestPath())
        assertEquals(1, result.size)
        assertEquals(7, result.first().id)
        assertEquals("Character 7", result.first().name)
    }

    @Test
    fun fetchCharactersByIds_decodes_array_for_multiple_ids() = runTest {
        val result = characterApi.fetchCharactersByIds(listOf(7, 8))

        assertEquals("/character/7,8", fixture.lastRequestPath())
        assertEquals(listOf(7, 8), result.map { it.id })
    }
}

private fun characterJson(id: Int) = """
    {
      "id": $id, "name": "Character $id", "status": "Alive", "species": "Human",
      "type": "", "gender": "Male",
      "origin": { "name": "Earth", "url": "https://rickandmortyapi.com/api/location/1" },
      "location": { "name": "Earth", "url": "https://rickandmortyapi.com/api/location/20" },
      "image": "img.jpeg",
      "episode": [ "https://rickandmortyapi.com/api/episode/1" ]
    }
""".trimIndent()
