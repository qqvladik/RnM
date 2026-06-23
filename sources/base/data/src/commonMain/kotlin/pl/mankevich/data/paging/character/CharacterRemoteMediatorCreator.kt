package pl.mankevich.data.paging.character

import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.CharacterFilter
import pl.mankevich.remoteapi.api.CharacterApi

class CharacterRemoteMediatorCreator(
    private val characterRemoteMediatorCreatorOnline: CharacterRemoteMediatorCreatorOnline,
) {

    fun create(isOnline: Boolean, characterFilter: CharacterFilter): CharacterRemoteMediator? {
        return if (isOnline) {
            characterRemoteMediatorCreatorOnline.create(characterFilter)
        } else {
            null
        }
    }
}

class CharacterRemoteMediatorCreatorOnline(
    private val transaction: Transaction,
    private val characterDao: CharacterDao,
    private val relationsDao: RelationsDao,
    private val characterApi: CharacterApi,
) {
    fun create(characterFilter: CharacterFilter): CharacterRemoteMediator =
        CharacterRemoteMediator(transaction, characterDao, relationsDao, characterApi, characterFilter)
}
