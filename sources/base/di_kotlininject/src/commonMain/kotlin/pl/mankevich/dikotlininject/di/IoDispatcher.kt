package pl.mankevich.dikotlininject.di

import kotlinx.coroutines.CoroutineDispatcher

// commonMain must stay free of Dispatchers.IO (jvm+native only — see database_room's
// RnmDatabaseBuilder note), so the platform supplies it here, mirroring the rnmDatabaseBuilder seam.
// Used inline by StorageKiModule/DataKiModule where the plan wrote Dispatchers.IO directly.
expect val ioDispatcher: CoroutineDispatcher
