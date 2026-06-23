package pl.mankevich.data.paging.location

import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.LocationFilter
import pl.mankevich.remoteapi.api.LocationApi

class LocationRemoteMediatorCreator(
    private val locationRemoteMediatorCreatorOnline: LocationRemoteMediatorCreatorOnline,
) {

    fun create(isOnline: Boolean, locationFilter: LocationFilter): LocationRemoteMediator? {
        return if (isOnline) {
            locationRemoteMediatorCreatorOnline.create(locationFilter)
        } else {
            null
        }
    }
}

class LocationRemoteMediatorCreatorOnline(
    private val transaction: Transaction,
    private val locationDao: LocationDao,
    private val relationsDao: RelationsDao,
    private val locationApi: LocationApi,
) {
    fun create(locationFilter: LocationFilter): LocationRemoteMediator =
        LocationRemoteMediator(transaction, locationDao, relationsDao, locationApi, locationFilter)
}
