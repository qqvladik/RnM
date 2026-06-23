package pl.mankevich.data.paging.location

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Location
import pl.mankevich.model.LocationFilter

class LocationPagingSourceCreator(
    private val locationPagingSourceCreatorOnline: LocationPagingSourceCreatorOnline,
    private val locationPagingSourceCreatorOffline: LocationPagingSourceCreatorOffline,
) {

    fun create(isOnline: Boolean, locationFilter: LocationFilter): PagingSource<Location> {
        return if (isOnline) {
            locationPagingSourceCreatorOnline.create(locationFilter)
        } else {
            locationPagingSourceCreatorOffline.create(locationFilter)
        }
    }
}

class LocationPagingSourceCreatorOnline(
    private val locationDao: LocationDao,
    private val transaction: Transaction,
) {
    fun create(locationFilter: LocationFilter): LocationPagingSourceOnline =
        LocationPagingSourceOnline(locationDao, transaction, locationFilter)
}

class LocationPagingSourceCreatorOffline(
    private val locationDao: LocationDao,
    private val transaction: Transaction,
) {
    fun create(locationFilter: LocationFilter): LocationPagingSourceOffline =
        LocationPagingSourceOffline(locationDao, transaction, locationFilter)
}
