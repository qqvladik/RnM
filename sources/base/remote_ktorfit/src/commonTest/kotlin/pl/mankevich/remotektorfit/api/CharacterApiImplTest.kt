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
import pl.mankevich.remoteapi.query.CharacterFilterQuery
import pl.mankevich.remotektorfit.remote.RnmApiImpl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CharacterApiImplTest {

    private fun characterApi(status: HttpStatusCode, body: String): CharacterApiImpl {
        val engine = MockEngine {
            respond(
                content = body,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
        }
        return CharacterApiImpl(RnmApiImpl(client))
    }

    // The R&M API returns an array for two-or-more ids but a *bare object* for exactly one id.
    // This engine reproduces that contract so the single-id path is exercised honestly (TECH-DEBT #13).
    private fun idAwareCharacterApi(): CharacterApiImpl {
        val engine = MockEngine { request ->
            val ids = request.url.segments.last()
            val body = if (ids.contains(",")) {
                "[" + ids.split(",").joinToString(",") { characterJson(it.toInt()) } + "]"
            } else {
                characterJson(ids.toInt())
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
        return CharacterApiImpl(RnmApiImpl(client))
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

    @Test
    fun fetchCharactersList_parses_results_and_maps_urls_to_ids() = runTest {
        val json = """
            {
              "info": { "count": 1, "pages": 2, "next": "https://rickandmortyapi.com/api/character?page=2", "prev": null },
              "results": [
                {
                  "id": 1, "name": "Rick Sanchez", "status": "Alive", "species": "Human",
                  "type": "", "gender": "Male",
                  "origin": { "name": "Earth", "url": "https://rickandmortyapi.com/api/location/1" },
                  "location": { "name": "Earth", "url": "https://rickandmortyapi.com/api/location/20" },
                  "image": "img.jpeg",
                  "episode": [
                    "https://rickandmortyapi.com/api/episode/1",
                    "https://rickandmortyapi.com/api/episode/2"
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = characterApi(HttpStatusCode.OK, json)
            .fetchCharactersList(page = 1, filter = CharacterFilterQuery())

        assertEquals(1, result.info.count)
        assertEquals(2, result.info.next)            // page number extracted from the next url
        assertEquals(null, result.info.prev)
        assertEquals(1, result.charactersResponse.size)
        val rick = result.charactersResponse.first()
        assertEquals("Rick Sanchez", rick.name)
        assertEquals(1, rick.origin.id)              // location url -> id
        assertEquals(20, rick.location.id)
        assertEquals(listOf(1, 2), rick.episodeIds)  // episode urls -> ids
    }

    @Test
    fun fetchCharactersByIds_decodes_bare_object_for_a_single_id() = runTest {
        val result = idAwareCharacterApi().fetchCharactersByIds(listOf(7))

        assertEquals(1, result.size)
        assertEquals(7, result.first().id)
        assertEquals("Character 7", result.first().name)
    }

    @Test
    fun fetchCharactersByIds_decodes_array_for_multiple_ids() = runTest {
        val result = idAwareCharacterApi().fetchCharactersByIds(listOf(7, 8))

        assertEquals(listOf(7, 8), result.map { it.id })
    }

    @Test
    fun fetchCharactersList_returns_empty_on_404() = runTest {
        val notFoundBody = """{ "error": "There is nothing here" }"""

        val result = characterApi(HttpStatusCode.NotFound, notFoundBody)
            .fetchCharactersList(page = 1, filter = CharacterFilterQuery(name = "zzz"))

        assertTrue(result.charactersResponse.isEmpty())
        assertEquals(0, result.info.count)
        assertEquals(null, result.info.next)
    }
}
