package pl.mankevich.remotektorfit.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import pl.mankevich.remotektorfit.remote.RnmApiImpl
import kotlin.test.Test
import kotlin.test.assertEquals

class EpisodeApiImplTest {

    // The R&M API returns an array for two-or-more ids but a *bare object* for exactly one id.
    // This engine reproduces that contract so the single-id path is exercised honestly (TECH-DEBT #13).
    private fun idAwareEpisodeApi(): EpisodeApiImpl {
        val engine = MockEngine { request ->
            val ids = request.url.segments.last()
            val body = if (ids.contains(",")) {
                "[" + ids.split(",").joinToString(",") { episodeJson(it.toInt()) } + "]"
            } else {
                episodeJson(ids.toInt())
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
        }
        return EpisodeApiImpl(RnmApiImpl(client))
    }

    private fun episodeJson(id: Int) = """
        {
          "id": $id, "name": "Episode $id", "air_date": "December 2, 2013",
          "episode": "S01E0$id",
          "characters": [ "https://rickandmortyapi.com/api/character/1" ]
        }
    """.trimIndent()

    @Test
    fun fetchEpisodesByIds_decodes_bare_object_for_a_single_id() = runTest {
        val result = idAwareEpisodeApi().fetchEpisodesByIds(listOf(3))

        assertEquals(1, result.size)
        assertEquals(3, result.first().id)
        assertEquals("Episode 3", result.first().name)
        assertEquals(listOf(1), result.first().characterIds)
    }

    @Test
    fun fetchEpisodesByIds_decodes_array_for_multiple_ids() = runTest {
        val result = idAwareEpisodeApi().fetchEpisodesByIds(listOf(3, 4))

        assertEquals(listOf(3, 4), result.map { it.id })
    }
}
