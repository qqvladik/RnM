package pl.mankevich.remotektorfit.di

import io.ktor.client.HttpClient
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi
import pl.mankevich.remoteapi.di.NetworkProvider
import pl.mankevich.remotektorfit.api.CharacterApiImpl
import pl.mankevich.remotektorfit.api.EpisodeApiImpl
import pl.mankevich.remotektorfit.api.LocationApiImpl
import pl.mankevich.remotektorfit.remote.RnmApiImpl
import pl.mankevich.remotektorfit.remote.createHttpClient

// Plain NetworkProvider impl. DI-agnostic (no Dagger/kotlin-inject): the kotlin-inject graph in
// Plan 07 will provide these via @Provides instead of this hand-built factory.
class KtorNetworkProvider(
    private val characterApi: CharacterApi,
    private val episodeApi: EpisodeApi,
    private val locationApi: LocationApi,
) : NetworkProvider {

    override fun provideCharacterApi(): CharacterApi = characterApi

    override fun provideEpisodeApi(): EpisodeApi = episodeApi

    override fun provideLocationApi(): LocationApi = locationApi
}

fun createKtorNetworkProvider(httpClient: HttpClient = createHttpClient()): NetworkProvider {
    val rnmApi = RnmApiImpl(httpClient)
    return KtorNetworkProvider(
        characterApi = CharacterApiImpl(rnmApi),
        episodeApi = EpisodeApiImpl(rnmApi),
        locationApi = LocationApiImpl(rnmApi),
    )
}
