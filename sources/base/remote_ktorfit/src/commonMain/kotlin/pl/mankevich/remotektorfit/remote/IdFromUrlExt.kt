package pl.mankevich.remotektorfit.remote

// "https://rickandmortyapi.com/api/location/20" -> 20
fun String?.obtainId(): Int? {
    if (this.isNullOrBlank()) return null
    return this.substringAfterLast('/').toInt()
}

// "https://rickandmortyapi.com/api/character?page=2" -> 2
fun String?.obtainPage(): Int? {
    if (this.isNullOrBlank()) return null
    return this
        .substringAfterLast("page=")
        .substringBefore("&")
        .toInt()
}
