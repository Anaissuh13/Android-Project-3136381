package ie.griffith.digitalatlas.network

import ie.griffith.digitalatlas.data.model.NearbyPlace
import ie.griffith.digitalatlas.data.model.WikiSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import android.location.Location

//gets the short summary of a wikipedia article using wikipedia's free REST api
//Also helps separate "no article" (normal) from "no internet" (an error)
object WikipediaClient {

    private const val SUMMARY_URL = "https://en.wikipedia.org/api/rest_v1/page/summary/"
    private const val API_URL = "https://en.wikipedia.org/w/api.php"
    //10 km is the furthest wikipedia's geosearch allows
    private const val NEARBY_RADIUS_M = 10_000
    private const val NEARBY_LIMIT = 30
    //returns null when there's no usable article, throws when the request itself fails
    suspend fun getSummary(title: String): WikiSummary? = withContext(Dispatchers.IO) {
        //wikipedia titles use underscores instead of spaces, then encoding anything else like accents
        val encodedTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")

        val body = try {
            HttpHelper.get(SUMMARY_URL + encodedTitle)
        } catch (e: HttpStatusException) {
            //404 just means there's no article with that name, which is normal for small places
            if (e.code == 404) return@withContext null else throw e
        }

        val json = JSONObject(body)
        //disambiguation pages are only lists of other articles (e.g. "Springfield"), not useful as facts
        if (json.optString("type") == "disambiguation") return@withContext null
        val extract = json.optString("extract")
        if (extract.isBlank()) return@withContext null

        WikiSummary(
            title = json.optString("title", title),
            description = json.optString("description").ifBlank { null },
            extract = extract,
            thumbnailUrl = json.optJSONObject("thumbnail")?.optString("source")?.ifBlank { null },
            //mobile link since this is a phone app, building one ourselves if it's missing
            pageUrl = json.optJSONObject("content_urls")
                ?.optJSONObject("mobile")
                ?.optString("page")
                ?.ifBlank { null }
                ?: "https://en.m.wikipedia.org/wiki/$encodedTitle"
        )
    }

    //notable spots within 10 km that have an article, using wikipedia's geosearch.
    //prop=coordinates|description adds each article's location and a short "what is it" line
    suspend fun nearby(lat: Double, lon: Double): List<NearbyPlace> = withContext(Dispatchers.IO) {
        //%7C is the | character, wikipedia uses it to separate two values in one parameter
        val url = "$API_URL?action=query&generator=geosearch&ggscoord=$lat%7C$lon" +
                "&ggsradius=$NEARBY_RADIUS_M&ggslimit=$NEARBY_LIMIT&prop=coordinates%7Cdescription" +
                "&format=json&formatversion=2"
        //no "query" in the answer means wikipedia found nothing nearby, which isn't an error
        val pages = JSONObject(HttpHelper.get(url)).optJSONObject("query")?.optJSONArray("pages")
            ?: return@withContext emptyList()

        val distance = FloatArray(1)
        (0 until pages.length())
            .mapNotNull { i ->
                val page = pages.getJSONObject(i)
                val point = page.optJSONArray("coordinates")?.optJSONObject(0) ?: return@mapNotNull null
                val placeLat = point.optDouble("lat")
                val placeLon = point.optDouble("lon")
                //android works out the distance along the curve of the earth, not a flat straight line
                Location.distanceBetween(lat, lon, placeLat, placeLon, distance)
                NearbyPlace(
                    title = page.optString("title"),
                    description = page.optString("description").ifBlank { null },
                    latitude = placeLat,
                    longitude = placeLon,
                    distanceMetres = distance[0]
                )
            }
            //wikipedia doesn't sort them, so putting the closest first
            .sortedBy { it.distanceMetres }
    }
}