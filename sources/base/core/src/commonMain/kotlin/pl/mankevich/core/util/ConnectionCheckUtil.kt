package pl.mankevich.core.util

import kotlinx.coroutines.CoroutineDispatcher

/** True when the device currently has network connectivity. */
expect suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean

/**
 * True when [throwable] indicates the device has no network connectivity, so a caller may safely
 * swallow it (offline-first). Replaces the legacy `catch (UnknownHostException)` in the repositories.
 */
expect fun isNoConnectionError(throwable: Throwable): Boolean
