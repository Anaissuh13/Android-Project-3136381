package ie.griffith.digitalatlas.data.model

//a wikipedia article about somewhere close to the place being looked at, shown in the "to visit" tab
data class NearbyPlace(
    val title: String,
    //e.g. "Cathedral in Galway, Ireland", null when wikipedia doesn't have one
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    //straight-line distance from the place, worked out on the phone
    val distanceMetres: Float
)