package pl.mankevich.spike.network.remote

// "https://rickandmortyapi.com/api/location/20" -> 20  (mirrors IdFromUrlExt in remote_retrofit)
fun String.obtainId(): Int? = trimEnd('/').substringAfterLast('/').toIntOrNull()
