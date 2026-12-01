package pl.mankevich.remoteretrofit.api

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import pl.mankevich.remoteretrofit.retrofit.RnmApi
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.net.URLDecoder

/**
 * A MockWebServer standing in for rickandmortyapi, wired through the *same* converter chain as
 * [pl.mankevich.remoteretrofit.di.RetrofitModule] (Scalars then Gson) so decoding is exercised for real.
 *
 * The real API returns a JSON **array** for two-or-more ids but a **bare object** for exactly one id;
 * the dispatcher reproduces that contract so the single-id path is tested honestly (TECH-DEBT #13).
 */
class RnmApiFixture(
    private val jsonFor: (Int) -> String,
) {
    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val segment = URLDecoder.decode(request.path.orEmpty(), "UTF-8").substringAfterLast('/')
                // Lenient id extraction: never throw out of the dispatcher, or the client would hang
                // on a socket timeout and hide whatever the real (possibly malformed) path was.
                val ids = Regex("\\d+").findAll(segment).map { it.value.toInt() }.toList()
                if (ids.isEmpty()) return MockResponse().setResponseCode(404)

                val body = if (ids.size > 1) {
                    ids.joinToString(",", prefix = "[", postfix = "]") { jsonFor(it) }
                } else {
                    jsonFor(ids.single())
                }
                return MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody(body)
            }
        }
    }

    val api: RnmApi = Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ScalarsConverterFactory.create())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(RnmApi::class.java)

    /** Path of the last request the server received, percent-decoded. */
    fun lastRequestPath(): String = URLDecoder.decode(server.takeRequest().path.orEmpty(), "UTF-8")

    fun shutdown() = server.shutdown()
}
