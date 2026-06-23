package pl.mankevich.data.paging.character

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter

class CharacterPagingSourceCreator(
    private val characterPagingSourceCreatorOnline: CharacterPagingSourceCreatorOnline,
    private val characterPagingSourceCreatorOffline: CharacterPagingSourceCreatorOffline,
) {

    fun create(isOnline: Boolean, characterFilter: CharacterFilter): PagingSource<Character> {
        return if (isOnline) {
            characterPagingSourceCreatorOnline.create(characterFilter)
        } else {
            characterPagingSourceCreatorOffline.create(characterFilter)
        }
    }
}

class CharacterPagingSourceCreatorOnline(
    private val characterDao: CharacterDao,
    private val transaction: Transaction,
) {
    fun create(characterFilter: CharacterFilter): CharacterPagingSourceOnline =
        CharacterPagingSourceOnline(characterDao, transaction, characterFilter)
}

class CharacterPagingSourceCreatorOffline(
    private val characterDao: CharacterDao,
    private val transaction: Transaction,
) {
    fun create(characterFilter: CharacterFilter): CharacterPagingSourceOffline =
        CharacterPagingSourceOffline(characterDao, transaction, characterFilter)
}
