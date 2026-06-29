package pl.mankevich.characterdetail.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterdetail.CharacterDetailEntryImpl
import pl.mankevich.characterdetailapi.CharacterDetailEntry
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry

@Module
object CharacterDetailEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(CharacterDetailEntry::class)
    fun provideCharacterDetailEntry(): FeatureEntry<*> = CharacterDetailEntryImpl()
}
