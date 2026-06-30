package pl.mankevich.dikotlininject.di

import androidx.room.Room
import androidx.room.RoomDatabase
import pl.mankevich.databaseroom.room.RnmDatabase
import java.io.File

actual fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase> {
    val dbFile = File(System.getProperty("java.io.tmpdir"), RnmDatabase.DATABASE_NAME)
    return Room.databaseBuilder<RnmDatabase>(name = dbFile.absolutePath)
}
