package pl.mankevich.dikotlininject.di

import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.databaseapi.entity.CharacterEntity
import pl.mankevich.databaseapi.entity.CharacterFilterEntity
import pl.mankevich.databaseapi.entity.CharacterPageKeyEntity
import pl.mankevich.databaseapi.entity.LocationShortEntity
import pl.mankevich.databaseroom.room.RnmDatabase
import pl.mankevich.databaseroom.room.buildRnmDatabase
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

/**
 * Runtime coverage for the Storage half of the kmp graph on desktop (Plan 08 Task 6).
 *
 * [RnmKmpComponentTest] only builds the graph and reads `featureEntries`; the DAO and
 * `transaction {}` wiring in [StorageKiModule] was compile-validated but never executed. This test
 * runs the real production provider bodies (`characterDao`, `relationsDao`, `transaction`) against
 * a real [RnmDatabase] — in particular the driver-based `useWriterConnection`/`immediateTransaction`
 * implementation, whose legacy twin once crashed at runtime while compiling cleanly.
 *
 * Hermetic by construction:
 *  - the module is instantiated as a plain `object : StorageKiModule {}`, so no DI graph and no
 *    network client are built;
 *  - `StorageKiModule.database()` is the ONE provider deliberately not exercised, because its
 *    desktop actual (`rnmDatabaseBuilder`) resolves to `java.io.tmpdir/rnm_database` — the live
 *    desktop app's database. The database here is built with the same shared [buildRnmDatabase]
 *    helper but against a per-run temp file that is deleted in tearDown (with its -wal/-shm
 *    sidecars), so runs are repeatable and never touch the real DB.
 */
class StorageKiModuleRuntimeTest {

    // The real production module — default interface method bodies, no overrides.
    private val storage = object : StorageKiModule {}

    private lateinit var dbFile: File
    private lateinit var database: RnmDatabase
    private lateinit var characterDao: CharacterDao
    private lateinit var relationsDao: RelationsDao
    private lateinit var transaction: Transaction

    @BeforeTest
    fun setUp() {
        dbFile = File.createTempFile("rnm_ki_storage", ".db").also { it.delete() }
        database = Room.databaseBuilder<RnmDatabase>(name = dbFile.absolutePath)
            .buildRnmDatabase(Dispatchers.IO)

        characterDao = storage.characterDao(database)
        relationsDao = storage.relationsDao(database)
        transaction = storage.transaction(database)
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
    fun daoFromTheModuleWritesAndReadsBack() = runBlocking {
        characterDao.insertCharactersList(listOf(character(1, "Rick"), character(2, "Morty")))

        val characters = characterDao.getCharactersByIds(listOf(1, 2))
        assertEquals(2, characters.size)
        assertEquals("Rick", characters.first { it.id == 1 }.name)
        assertEquals(2, characterDao.getCharactersCount(CharacterFilterEntity()))
    }

    @Test
    fun transactionCommitsAndReturnsTheBlockValue() = runBlocking {
        val filter = CharacterFilterEntity(status = "Alive")

        // Exactly the shape the repositories use: DAO calls nested inside the writer transaction.
        val written = transaction {
            characterDao.insertCharactersList(listOf(character(1, "Rick")))
            characterDao.insertPageKeysList(
                listOf(CharacterPageKeyEntity(characterId = 1, filter = filter, value = 1, nextPageKey = 2))
            )
            relationsDao.insertCharacterEpisodes(characterId = 1, episodeIds = listOf(1, 2))
            "done"
        }

        assertEquals("done", written)
        assertEquals(1, characterDao.getCharactersCount(CharacterFilterEntity()))
        assertNotNull(characterDao.getPageKey(1, filter))
        assertEquals(2, characterDao.getPageKey(1, filter)?.nextPageKey)
        assertEquals(listOf(1, 2), relationsDao.getEpisodeIdsByCharacterId(1).first())
    }

    @Test
    fun transactionRollsBackWhenTheBlockThrows() = runBlocking {
        characterDao.insertCharactersList(listOf(character(1, "Rick")))

        assertFailsWith<IllegalStateException> {
            transaction {
                characterDao.insertCharactersList(listOf(character(2, "Morty")))
                error("boom")
            }
        }

        // Only the pre-transaction row survives — proving immediateTransaction really wraps the block.
        assertEquals(1, characterDao.getCharactersCount(CharacterFilterEntity()))
        assertEquals(emptyList(), characterDao.getCharactersByIds(listOf(2)))
    }
}
