package pl.mankevich.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import pl.mankevich.core.util.checkConnection

class NetworkManager(
    private val dispatcher: CoroutineDispatcher,
) {

    suspend fun isOnline(): Boolean =
        checkConnection(dispatcher)
}
