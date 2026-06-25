package pl.mankevich.characterslistapi

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class CharactersListRouteTest {

    // Proves the @Serializable route + @SerialName keys work in common code (and therefore on every
    // target, not just Android's navigation runtime). Round-trips a populated and a default instance.
    @Test
    fun routeRoundTripsThroughJson() {
        val route = CharactersListRoute(name = "Rick", status = "Alive", species = "Human")

        val json = Json.encodeToString(CharactersListRoute.serializer(), route)
        val restored = Json.decodeFromString(CharactersListRoute.serializer(), json)

        assertEquals(route, restored)
        // @SerialName keys are honoured in the encoded form.
        assertEquals(true, json.contains("\"name\""))
        assertEquals(true, json.contains("\"status\""))
    }

    @Test
    fun defaultRouteRoundTrips() {
        val route = CharactersListRoute()
        val restored = Json.decodeFromString(
            CharactersListRoute.serializer(),
            Json.encodeToString(CharactersListRoute.serializer(), route)
        )
        assertEquals(route, restored)
    }
}
