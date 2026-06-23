package pl.mankevich.core.util

actual object Logger {
    actual fun warn(tag: String, message: String) {
        println("W/$tag: $message")
    }
}
