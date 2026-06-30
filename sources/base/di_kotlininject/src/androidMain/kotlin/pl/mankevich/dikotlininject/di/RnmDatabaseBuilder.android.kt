package pl.mankevich.dikotlininject.di

import androidx.room.Room
import androidx.room.RoomDatabase
import pl.mankevich.databaseroom.room.RnmDatabase

actual fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase> {
    val context = platformContext.context
    val dbFile = context.getDatabasePath(RnmDatabase.DATABASE_NAME)
    return Room.databaseBuilder<RnmDatabase>(context, dbFile.absolutePath)
}
