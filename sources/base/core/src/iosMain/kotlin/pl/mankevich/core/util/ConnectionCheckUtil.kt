package pl.mankevich.core.util

import kotlinx.coroutines.CoroutineDispatcher

// Placeholder until the kmp app entry (Plan 08+). iOS connectivity (NWPathMonitor) is wired then;
// until then assume online so the offline-first flows attempt the network. Ktor surfaces its own
// connectivity exceptions, which isNoConnectionError() will need to recognise in a later plan.
actual suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean = true

actual fun isNoConnectionError(throwable: Throwable): Boolean = false
