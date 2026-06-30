package pl.mankevich.dikotlininject.di

import io.ktor.client.HttpClient
import me.tatarka.inject.annotations.Provides
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi
import pl.mankevich.remoteapi.di.NetworkProvider
import pl.mankevich.remotektorfit.di.createKtorNetworkProvider
import pl.mankevich.remotektorfit.remote.createHttpClient

interface NetworkKiModule {

    @Provides
    @AppScope
    fun httpClient(): HttpClient = createHttpClient()

    @Provides
    @AppScope
    fun networkProvider(httpClient: HttpClient): NetworkProvider =
        createKtorNetworkProvider(httpClient)

    @Provides
    fun characterApi(networkProvider: NetworkProvider): CharacterApi =
        networkProvider.provideCharacterApi()

    @Provides
    fun episodeApi(networkProvider: NetworkProvider): EpisodeApi =
        networkProvider.provideEpisodeApi()

    @Provides
    fun locationApi(networkProvider: NetworkProvider): LocationApi =
        networkProvider.provideLocationApi()
}
