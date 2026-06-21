package pl.mankevich.databaseapi.dao

class WeakNotifier { //TODO think about moving to core or util module

    private val listeners = mutableListOf<WeakRef<() -> Unit>>()

    fun addListener(listener: () -> Unit) {
        listeners.add(WeakRef(listener))
    }

    fun notifyListeners() {
        val iterator = listeners.iterator()
        while (iterator.hasNext()) {
            val listener = iterator.next().get()
            if (listener == null) {
                iterator.remove()
            } else {
                listener.invoke()
            }
        }
    }
}
