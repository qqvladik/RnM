package pl.mankevich.domain.di

import dagger.Module
import dagger.Provides
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.domain.usecase.LoadCharacterDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersByEpisodeIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersByLocationIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersListUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodeDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodesByCharacterIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodesListUseCaseImpl
import pl.mankevich.domain.usecase.LoadLocationDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadLocationsListUseCaseImpl
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase

// TEMPORARY (Plan 04 → Plan 07 moves this into di_dagger). Each use case takes exactly one repository.
@Module
object DomainModule {

    @Provides
    @FeatureScope
    fun provideLoadCharacterDetailUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharacterDetailUseCase = LoadCharacterDetailUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadCharactersByEpisodeIdUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharactersByEpisodeIdUseCase = LoadCharactersByEpisodeIdUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadCharactersByLocationIdUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharactersByLocationIdUseCase = LoadCharactersByLocationIdUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadCharactersListUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharactersListUseCase = LoadCharactersListUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadEpisodeDetailUseCase(
        episodeRepository: EpisodeRepository,
    ): LoadEpisodeDetailUseCase = LoadEpisodeDetailUseCaseImpl(episodeRepository)

    @Provides
    @FeatureScope
    fun provideLoadEpisodesByCharacterIdUseCase(
        episodeRepository: EpisodeRepository,
    ): LoadEpisodesByCharacterIdUseCase = LoadEpisodesByCharacterIdUseCaseImpl(episodeRepository)

    @Provides
    @FeatureScope
    fun provideLoadEpisodesListUseCase(
        episodeRepository: EpisodeRepository,
    ): LoadEpisodesListUseCase = LoadEpisodesListUseCaseImpl(episodeRepository)

    @Provides
    @FeatureScope
    fun provideLoadLocationDetailUseCase(
        locationRepository: LocationRepository,
    ): LoadLocationDetailUseCase = LoadLocationDetailUseCaseImpl(locationRepository)

    @Provides
    @FeatureScope
    fun provideLoadLocationsListUseCase(
        locationRepository: LocationRepository,
    ): LoadLocationsListUseCase = LoadLocationsListUseCaseImpl(locationRepository)
}
