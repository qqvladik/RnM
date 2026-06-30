package pl.mankevich.dikotlininject.di

import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask
import pl.mankevich.databaseroom.room.RnmDatabase

@OptIn(ExperimentalForeignApi::class)
actual fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase> {
    val documents = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    val path = requireNotNull(documents?.path) + "/" + RnmDatabase.DATABASE_NAME
    return Room.databaseBuilder<RnmDatabase>(name = path)
}
