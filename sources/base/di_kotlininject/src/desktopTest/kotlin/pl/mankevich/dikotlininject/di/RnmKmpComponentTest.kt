package pl.mankevich.dikotlininject.di

import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.dikotlininject.viewmodel.KotlinInjectViewModelFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RnmKmpComponentTest {

    @Test
    fun graphBuildsAndExposesFeatureEntriesOnDesktop() {
        // The generated KClass<RnmKmpComponent>.create(...) extension lives in this package.
        val component = RnmKmpComponent::class.create(PlatformContext())

        val entries = component.featureEntries
        assertEquals(1, entries.size)                                  // only characters_list wired in Task 3
        assertTrue(CharactersListEntry::class in entries.keys)
        assertTrue(component.getViewModelFactory() is KotlinInjectViewModelFactory)
    }
}
