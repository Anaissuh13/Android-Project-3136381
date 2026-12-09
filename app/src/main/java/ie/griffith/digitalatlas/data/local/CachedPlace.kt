package ie.griffith.digitalatlas.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ie.griffith.digitalatlas.data.model.Place
import ie.griffith.digitalatlas.data.model.WikiSummary

//one recently opened place with its wikipedia summary, the table added in database version 2.
//it lets the facts load straight away next time, even with no internet, and fills the
//"recently viewed" list in the search box. it's only a cache, clearing it never touches pins or additions
@Entity(
    tableName = "place_cache",
    //index because the recently viewed list is sorted by this
    indices = [Index(value = ["viewedAt"])]
)
data class CachedPlace(
    //the title the facts were loaded with, so the saved copy can be found before going online
    @PrimaryKey val articleTitle: String,
    val name: String,
    val subtitle: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val wikipediaTitle: String?,
    //the saved wikipedia summary, these are all null when the place has no article
    val summaryTitle: String?,
    val description: String?,
    val extract: String?,
    val thumbnailUrl: String?,
    val pageUrl: String?,
    //when it was last opened, used to sort the list and to throw away the oldest ones
    val viewedAt: Long = System.currentTimeMillis()
)

//turning a cached row back into a Place for the map card and the search box
fun CachedPlace.toPlace() = Place(
    name = name,
    subtitle = subtitle,
    country = country,
    latitude = latitude,
    longitude = longitude,
    population = null,
    wikipediaTitle = wikipediaTitle
)

//the saved summary, or null if this place didn't have a wikipedia article
fun CachedPlace.toSummary(): WikiSummary? {
    if (extract == null || pageUrl == null) return null
    return WikiSummary(
        title = summaryTitle ?: articleTitle,
        description = description,
        extract = extract,
        thumbnailUrl = thumbnailUrl,
        pageUrl = pageUrl
    )
}