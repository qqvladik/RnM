package pl.mankevich.databaseapi.dao

import kotlin.test.Test
import kotlin.test.assertEquals

class WeakNotifierTest {

    @Test
    fun notifyListeners_invokes_a_strongly_held_listener_each_time() {
        val notifier = WeakNotifier()
        var invocations = 0
        // Bind the listener to a local val so a strong reference keeps it alive across notify().
        val listener: () -> Unit = { invocations++ }
        notifier.addListener(listener)

        notifier.notifyListeners()
        notifier.notifyListeners()

        assertEquals(2, invocations)
    }
}
