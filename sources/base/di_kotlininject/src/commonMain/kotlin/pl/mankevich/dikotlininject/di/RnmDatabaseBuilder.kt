package pl.mankevich.dikotlininject.di

import androidx.room.RoomDatabase
import pl.mankevich.databaseroom.room.RnmDatabase

// Room's KMP builder is platform-shaped: android needs Context, desktop/iOS take a file path.
// Each actual returns a Builder; the common StorageKiModule finishes it with buildRnmDatabase(...).
expect fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase>
