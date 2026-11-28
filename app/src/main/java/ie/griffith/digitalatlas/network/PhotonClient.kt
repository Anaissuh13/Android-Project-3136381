package ie.griffith.digitalatlas.network

import ie.griffith.digitalatlas.data.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

//searches for places by name with photon, a free search engine built on openstreetmap data.
//the opposite of NominatimClient: name -> coordinates instead of coordinates -> name (forward geocoding)
object PhotonClient {

    private const val BASE_URL = "https://photon.komoot.io/api/"
    //enough to find the right one without a long list to scroll through
    private const val MAX_RESULTS = 8

    //throws if the request fails, so the search bar can show a connection error
    suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        //encoding the query so spaces and accents (e.g. "Saint-Étienne") are safe in the link
        val url = "$BASE_URL?q=${URLEncoder.encode(query, "UTF-8")}&limit=$MAX_RESULTS&lang=en"
        val features = JSONObject(HttpHelper.get(url)).optJSONArray("features")
            ?: return@withContext emptyList()

        (0 until features.length())
            .mapNotNull { i -> parsePlace(features.getJSONObject(i)) }
            //photon sometimes returns the same place twice (e.g. the city and its boundary)
            .distinctBy { it.name to it.subtitle }
    }

    //photon sends geojson: the details are in "properties" and the point is in "geometry"
    private fun parsePlace(feature: JSONObject): Place? {
        val properties = feature.optJSONObject("properties") ?: return null
        //geojson puts longitude first, the opposite way round to everything else
        val coordinates = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return null
        val name = properties.optString("name").ifBlank { return null }
        val country = properties.optString("country")

        //"County Galway, Ireland" or "Paris, Île-de-France, France", skipping anything that repeats the name
        val subtitle = listOf("city", "county", "state")
            .map { properties.optString(it) }
            .plus(country)
            .filter { it.isNotBlank() && it != name }
            .distinct()
            .joinToString(", ")

        return Place(
            name = name,
            subtitle = subtitle,
            country = country,
            latitude = coordinates.optDouble(1),
            longitude = coordinates.optDouble(0),
            //photon doesn't give these, the facts tab falls back to searching wikipedia by the name
            population = null,
            wikipediaTitle = null
        )
    }
}