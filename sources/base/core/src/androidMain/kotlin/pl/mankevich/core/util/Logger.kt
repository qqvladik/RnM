package pl.mankevich.core.util

import android.util.Log

actual object Logger {
    actual fun warn(tag: String, message: String) {
        Log.w(tag, message)
    }
}
