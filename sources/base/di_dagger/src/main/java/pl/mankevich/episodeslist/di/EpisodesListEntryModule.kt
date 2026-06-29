package pl.mankevich.episodeslist.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.episodeslist.EpisodesListEntryImpl
import pl.mankevich.episodeslistapi.EpisodesListEntry

@Module
object EpisodesListEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(EpisodesListEntry::class)
    fun provideEpisodesListEntry(): FeatureEntry<*> = EpisodesListEntryImpl()
}
