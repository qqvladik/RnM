package pl.mankevich.core.util

/** Minimal multiplatform logging seam. Android → Logcat; desktop/iOS → stdout. */
expect object Logger {
    fun warn(tag: String, message: String)
}
