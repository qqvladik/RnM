package pl.mankevich.characterslist.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterslist.CharactersListEntryImpl
import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry

@Module
object CharactersListEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(CharactersListEntry::class)
    fun provideCharactersListEntry(): FeatureEntry<*> = CharactersListEntryImpl()
}
