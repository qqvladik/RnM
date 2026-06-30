package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Provides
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

interface DomainKiModule {

    @Provides
    fun loadCharacterDetailUseCase(repo: CharacterRepository): LoadCharacterDetailUseCase =
        LoadCharacterDetailUseCaseImpl(repo)

    @Provides
    fun loadCharactersByEpisodeIdUseCase(repo: CharacterRepository): LoadCharactersByEpisodeIdUseCase =
        LoadCharactersByEpisodeIdUseCaseImpl(repo)

    @Provides
    fun loadCharactersByLocationIdUseCase(repo: CharacterRepository): LoadCharactersByLocationIdUseCase =
        LoadCharactersByLocationIdUseCaseImpl(repo)

    @Provides
    fun loadCharactersListUseCase(repo: CharacterRepository): LoadCharactersListUseCase =
        LoadCharactersListUseCaseImpl(repo)

    @Provides
    fun loadEpisodeDetailUseCase(repo: EpisodeRepository): LoadEpisodeDetailUseCase =
        LoadEpisodeDetailUseCaseImpl(repo)

    @Provides
    fun loadEpisodesByCharacterIdUseCase(repo: EpisodeRepository): LoadEpisodesByCharacterIdUseCase =
        LoadEpisodesByCharacterIdUseCaseImpl(repo)

    @Provides
    fun loadEpisodesListUseCase(repo: EpisodeRepository): LoadEpisodesListUseCase =
        LoadEpisodesListUseCaseImpl(repo)

    @Provides
    fun loadLocationDetailUseCase(repo: LocationRepository): LoadLocationDetailUseCase =
        LoadLocationDetailUseCaseImpl(repo)

    @Provides
    fun loadLocationsListUseCase(repo: LocationRepository): LoadLocationsListUseCase =
        LoadLocationsListUseCaseImpl(repo)
}
