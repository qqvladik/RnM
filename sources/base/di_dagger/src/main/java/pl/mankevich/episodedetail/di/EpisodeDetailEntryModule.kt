package pl.mankevich.episodedetail.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.episodedetail.EpisodeDetailEntryImpl
import pl.mankevich.episodedetailapi.EpisodeDetailEntry

@Module
object EpisodeDetailEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(EpisodeDetailEntry::class)
    fun provideEpisodeDetailEntry(): FeatureEntry<*> = EpisodeDetailEntryImpl()
}
