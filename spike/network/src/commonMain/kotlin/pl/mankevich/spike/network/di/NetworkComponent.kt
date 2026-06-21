package pl.mankevich.spike.network.di

import io.ktor.client.HttpClient
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides
import pl.mankevich.spike.network.data.CharactersRepository
import pl.mankevich.spike.network.data.CharactersRepositoryImpl
import pl.mankevich.spike.network.remote.RnmApi
import pl.mankevich.spike.network.remote.RnmApiImpl
import pl.mankevich.spike.network.remote.createHttpClient

/**
 * kotlin-inject wiring module for the network layer. This is the "wiring" half of 007 §3 — it
 * knows about Ktorfit + the DI-agnostic [CharactersRepositoryImpl] and exposes only the interface.
 * The legacy stack has an equivalent Dagger @Module instead. KSP generates `NetworkComponent.create()`.
 */
@Component
@AppScope
abstract class NetworkComponent {

    abstract val charactersRepository: CharactersRepository

    @Provides
    @AppScope
    fun provideHttpClient(): HttpClient = createHttpClient()

    @Provides
    @AppScope
    fun provideRnmApi(httpClient: HttpClient): RnmApi = RnmApiImpl(httpClient)

    @Provides
    fun provideCharactersRepository(api: RnmApi): CharactersRepository =
        CharactersRepositoryImpl(api)

    companion object
}
