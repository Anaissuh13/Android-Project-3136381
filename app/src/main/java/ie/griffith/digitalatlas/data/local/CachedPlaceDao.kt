package ie.griffith.digitalatlas.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

//database operations for the place cache (table added in version 2)
@Dao
interface CachedPlaceDao {

    //the saved copy of one place, null if it was never opened. suspend so it runs off the main thread
    @Query("SELECT * FROM place_cache WHERE articleTitle = :title LIMIT 1")
    suspend fun find(title: String): CachedPlace?

    //the most recently opened places first, a flow so the search box list updates by itself
    @Query("SELECT * FROM place_cache ORDER BY viewedAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<CachedPlace>>

    //how many places are saved, shown in settings
    @Query("SELECT COUNT(*) FROM place_cache")
    fun count(): Flow<Int>

    //upsert = insert, or replace the old copy if this place is already saved (same primary key)
    @Upsert
    suspend fun save(place: CachedPlace)

    //keeping only the newest ones so the cache can't keep growing and fill the phone's storage
    @Query(
        "DELETE FROM place_cache WHERE articleTitle NOT IN " +
                "(SELECT articleTitle FROM place_cache ORDER BY viewedAt DESC LIMIT :keep)"
    )
    suspend fun trim(keep: Int)

    //"clear cached places" in settings
    @Query("DELETE FROM place_cache")
    suspend fun clear()
}
