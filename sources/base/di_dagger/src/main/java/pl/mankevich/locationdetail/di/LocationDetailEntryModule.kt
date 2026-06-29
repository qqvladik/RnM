package pl.mankevich.locationdetail.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.locationdetail.LocationDetailEntryImpl
import pl.mankevich.locationdetailapi.LocationDetailEntry

@Module
object LocationDetailEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(LocationDetailEntry::class)
    fun provideLocationDetailEntry(): FeatureEntry<*> = LocationDetailEntryImpl()
}
