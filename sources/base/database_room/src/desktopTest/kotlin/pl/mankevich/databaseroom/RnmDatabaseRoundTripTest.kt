package pl.mankevich.databaseroom

import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import pl.mankevich.databaseapi.entity.CharacterEntity
import pl.mankevich.databaseapi.entity.CharacterFilterEntity
import pl.mankevich.databaseapi.entity.CharacterPageKeyEntity
import pl.mankevich.databaseapi.entity.LocationShortEntity
import pl.mankevich.databaseroom.dao.CharacterDaoImpl
import pl.mankevich.databaseroom.room.RnmDatabase
import pl.mankevich.databaseroom.room.buildRnmDatabase
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RnmDatabaseRoundTripTest {

    private lateinit var dbFile: File
    private lateinit var database: RnmDatabase
    private lateinit var characterDao: CharacterDaoImpl

    @BeforeTest
    fun setUp() {
        dbFile = File.createTempFile("rnm_test", ".db").also { it.delete() }
        database = Room.databaseBuilder<RnmDatabase>(name = dbFile.absolutePath).buildRnmDatabase(Dispatchers.IO)
        characterDao = CharacterDaoImpl(
            database.getCharacterDao(),
            database.getCharacterPageKeyDao()
        )
    }

    @AfterTest
    fun tearDown() {
        database.close()
        dbFile.delete()
        File("${dbFile.absolutePath}-wal").delete()
        File("${dbFile.absolutePath}-shm").delete()
    }

    private fun character(id: Int, name: String) = CharacterEntity(
        id = id,
        name = name,
        status = "Alive",
        species = "Human",
        type = "",
        gender = "Male",
        origin = LocationShortEntity(1, "Earth"),
        location = LocationShortEntity(20, "Earth"),
        image = "img$id",
    )

    @Test
    fun insertedCharactersAreReadBack() = runBlocking {
        characterDao.insertCharactersList(listOf(character(1, "Rick"), character(2, "Morty")))

        val byIds = characterDao.getCharactersByIds(listOf(1, 2))
        assertEquals(2, byIds.size)
        assertEquals("Rick", byIds.first { it.id == 1 }.name)

        assertEquals(2, characterDao.getCharactersCount(CharacterFilterEntity()))
        assertEquals(1, characterDao.getCharactersCount(CharacterFilterEntity(name = "Rick")))
    }

    @Test
    fun pageKeyRoundTripsThroughTypeConverter() = runBlocking {
        val filter = CharacterFilterEntity(status = "Alive", species = "Human")
        characterDao.insertCharactersList(listOf(character(1, "Rick")))
        characterDao.insertPageKeysList(
            listOf(
                CharacterPageKeyEntity(
                    characterId = 1,
                    filter = filter,
                    value = 1,
                    nextPageKey = 2,
                )
            )
        )

        val pageKey = characterDao.getPageKey(1, filter)
        assertEquals(2, pageKey?.nextPageKey)
        assertEquals(filter, pageKey?.filter)
        assertEquals(listOf(1), characterDao.getCharacterIds(filter, limit = 10, offset = 0))
    }
}
