package pl.mankevich.remoteretrofit.api

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeApiImplTest {

    private val fixture = RnmApiFixture(::episodeJson)
    private val episodeApi = EpisodeApiImpl(fixture.api)

    @After
    fun tearDown() = fixture.shutdown()

    @Test
    fun fetchEpisodesByIds_decodes_bare_object_for_a_single_id() = runTest {
        val result = episodeApi.fetchEpisodesByIds(listOf(3))

        assertEquals("/episode/3", fixture.lastRequestPath())
        assertEquals(1, result.size)
        assertEquals(3, result.first().id)
        assertEquals("Episode 3", result.first().name)
        assertEquals(listOf(1), result.first().characterIds)
    }

    @Test
    fun fetchEpisodesByIds_decodes_array_for_multiple_ids() = runTest {
        val result = episodeApi.fetchEpisodesByIds(listOf(3, 4))

        assertEquals("/episode/3,4", fixture.lastRequestPath())
        assertEquals(listOf(3, 4), result.map { it.id })
    }
}

private fun episodeJson(id: Int) = """
    {
      "id": $id, "name": "Episode $id", "air_date": "December 2, 2013",
      "episode": "S01E0$id",
      "characters": [ "https://rickandmortyapi.com/api/character/1" ]
    }
""".trimIndent()
