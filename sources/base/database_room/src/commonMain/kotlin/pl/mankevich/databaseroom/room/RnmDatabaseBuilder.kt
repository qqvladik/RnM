package pl.mankevich.databaseroom.room

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

// Shared construction config for every platform (Plan 05): bundled SQLite driver + IO query
// dispatcher + destructive-fallback migration (matching the legacy RoomModule). Platforms supply
// only the RoomDatabase.Builder (android: from a Context; desktop/iOS: from an absolute file path).
// Runtime construction wiring (Context on Android, dbFilePath() on iOS/Desktop) lands in di_* (Plan 07).
fun RoomDatabase.Builder<RnmDatabase>.buildRnmDatabase(): RnmDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
