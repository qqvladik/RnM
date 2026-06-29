package pl.mankevich.locationslist.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.locationslist.LocationsListEntryImpl
import pl.mankevich.locationslistapi.LocationsListEntry

@Module
object LocationsListEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(LocationsListEntry::class)
    fun provideLocationsListEntry(): FeatureEntry<*> = LocationsListEntryImpl()
}
