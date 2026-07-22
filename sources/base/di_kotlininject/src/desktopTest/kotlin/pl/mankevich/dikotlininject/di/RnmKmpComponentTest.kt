package pl.mankevich.dikotlininject.di

import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.dikotlininject.viewmodel.KotlinInjectViewModelFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RnmKmpComponentTest {

    @Test
    fun graphBuildsAndExposesFeatureEntriesOnDesktop() {
        // The generated KClass<RnmKmpComponent>.create(...) extension lives in this package.
        val component = RnmKmpComponent::class.create(PlatformContext())

        val entries = component.featureEntries
        assertEquals(6, entries.size)                                  // all six features wired in Task 5
        assertTrue(CharactersListEntry::class in entries.keys)
        assertTrue(component.getViewModelFactory() is KotlinInjectViewModelFactory)
    }

    // Scoping ratchet (Plan 08 Task 6): both aggregates are @AppScope, so repeated reads from a
    // composable must not rebuild the entry map / assisted-factory map.
    @Test
    fun aggregateProvidersAreAppScopedSingletons() {
        val component = RnmKmpComponent::class.create(PlatformContext())

        assertSame(component.featureEntries, component.featureEntries)
        assertSame(component.getViewModelFactory(), component.getViewModelFactory())
    }
}
