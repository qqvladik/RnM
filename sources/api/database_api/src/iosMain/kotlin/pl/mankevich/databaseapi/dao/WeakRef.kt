@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class)

package pl.mankevich.databaseapi.dao

import kotlin.native.ref.WeakReference

actual class WeakRef<T : Any> actual constructor(referred: T) {
    private val ref = WeakReference(referred)
    actual fun get(): T? = ref.value
}
