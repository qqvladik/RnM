package pl.mankevich.spike.network.model

// Ported subset of the real :model module (commonMain, pure Kotlin — already KMP-ready).
data class Character(
    val id: Int,
    val name: String,
    val status: String,
    val species: String,
    val type: String,
    val gender: String,
    val origin: LocationShort,
    val location: LocationShort,
    val image: String,
)

data class LocationShort(
    val id: Int?,
    val name: String,
)
