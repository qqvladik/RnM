package pl.mankevich.databaseapi.dao

/**
 * Minimal multiplatform weak reference. Lets [WeakNotifier] hold listeners without preventing their
 * garbage collection. JVM (android + desktop) delegate to java.lang.ref.WeakReference; iOS uses
 * kotlin.native.ref.WeakReference.
 */
expect class WeakRef<T : Any>(referred: T) {
    fun get(): T?
}
