package pl.mankevich.remotektorfit.api

import pl.mankevich.remoteapi.api.LocationApi
import pl.mankevich.remoteapi.query.LocationFilterQuery
import pl.mankevich.remoteapi.response.LocationResponse
import pl.mankevich.remoteapi.response.LocationsListResponse
import pl.mankevich.remotektorfit.remote.RnmApi
import pl.mankevich.remotektorfit.remote.dto.LocationKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationsListKtorResponse
import pl.mankevich.remotektorfit.remote.obtainId

class LocationApiImpl(
    private val rnmApi: RnmApi,
) : LocationApi {

    override suspend fun fetchLocationById(id: Int): LocationResponse =
        rnmApi.fetchSingleLocation(id).mapToResponse()

    override suspend fun fetchLocationsList(
        page: Int,
        filter: LocationFilterQuery,
    ): LocationsListResponse = rnmApi.fetchAllLocations(
        page = page,
        name = filter.name,
        type = filter.type,
        dimension = filter.dimension,
    ).mapToResponse()
}

private fun LocationsListKtorResponse.mapToResponse() = LocationsListResponse(
    info = info.mapToResponse(),
    locationsResponse = results.map { it.mapToResponse() },
)

private fun LocationKtorResponse.mapToResponse() = LocationResponse(
    id = id,
    name = name,
    type = type,
    dimension = dimension,
    residentIds = residents.map { it.obtainId()!! },
)
