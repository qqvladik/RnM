package pl.mankevich.remotektorfit.remote

// Local copy of the base URL + relative paths. `core` (which holds API_URL/*_RELATIVE_PATH today)
// is not KMP until Plan 04; once it is, this file can delegate to it. The R&M base URL is public,
// not a secret, so no BuildKonfig is needed here.
internal const val API_URL = "https://rickandmortyapi.com/api"
internal const val CHARACTER_RELATIVE_PATH = "character"
internal const val EPISODE_RELATIVE_PATH = "episode"
internal const val LOCATION_RELATIVE_PATH = "location"
