package ie.griffith.digitalatlas.data

import android.content.Context
import ie.griffith.digitalatlas.data.local.AtlasDatabase
import ie.griffith.digitalatlas.data.local.CachedPlace
import ie.griffith.digitalatlas.data.local.toPlace
import ie.griffith.digitalatlas.data.model.Place
import ie.griffith.digitalatlas.data.model.WikiSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

//the screens use this instead of the cache dao directly, same idea as PinRepository
class CacheRepository(context: Context) {

    private val dao = AtlasDatabase.getInstance(context).cachedPlaceDao()

    //the last few places opened, for the search box
    val recentPlaces: Flow<List<Place>> = dao.recent(RECENT_LIMIT).map { rows -> rows.map { it.toPlace() } }

    //how many places are saved, for settings
    val cachedCount: Flow<Int> = dao.count()

    suspend fun find(title: String): CachedPlace? = dao.find(title)

    //saving a place after its details page loaded, summary is null when it has no wikipedia article.
    //then trimming so only the newest MAX_CACHED places are kept
    suspend fun save(title: String, place: Place, summary: WikiSummary?) {
        dao.save(
            CachedPlace(
                articleTitle = title,
                name = place.name,
                subtitle = place.subtitle,
                country = place.country,
                latitude = place.latitude,
                longitude = place.longitude,
                wikipediaTitle = place.wikipediaTitle,
                summaryTitle = summary?.title,
                description = summary?.description,
                extract = summary?.extract,
                thumbnailUrl = summary?.thumbnailUrl,
                pageUrl = summary?.pageUrl
            )
        )
        dao.trim(MAX_CACHED)
    }

    suspend fun clear() {
        dao.clear()
    }

    companion object {
        //how many show in the search box
        private const val RECENT_LIMIT = 5
        //plenty for going back to recent places, while staying only a few hundred kilobytes
        private const val MAX_CACHED = 50
    }
}