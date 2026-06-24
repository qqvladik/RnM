package pl.mankevich.databaseroom.room

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.coroutines.CoroutineContext

// Shared construction config for every platform (Plan 05): bundled SQLite driver + caller-supplied
// query coroutine context + destructive-fallback migration. commonMain must stay free of
// Dispatchers.IO (jvm+native only), so the platform passes it in (android: from the androidMain
// shim; tests: directly). Runtime construction wiring lands in di_* (Plan 07).
fun RoomDatabase.Builder<RnmDatabase>.buildRnmDatabase(
    queryCoroutineContext: CoroutineContext,
): RnmDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(queryCoroutineContext)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
