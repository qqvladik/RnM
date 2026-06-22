package pl.mankevich.remotektorfit.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

// No expect/actual: HttpClient { } resolves the single engine on each platform's classpath
// (OkHttp on android/desktop, Darwin on iOS). expectSuccess is left at its default (false) so a
// 404 body is deserialized rather than thrown — the list wire DTOs default to empty (see RnmApiImpl).
fun createHttpClient(): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }
        )
    }
    install(Logging) {
        level = LogLevel.INFO
    }
}
