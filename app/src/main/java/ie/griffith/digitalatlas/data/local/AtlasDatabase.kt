package ie.griffith.digitalatlas.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

//the app's sqlite database, room creates the tables from the entity classes.
//version goes up whenever a table changes, so existing users' data can be migrated.
//version 1 (milestone 2): pinned_places and user_additions. version 2 (milestone 3): adds place_cache
@Database(
    entities = [PinnedPlace::class, UserAddition::class, CachedPlace::class],
    version = 2,
    exportSchema = false
)
abstract class AtlasDatabase : RoomDatabase() {

    abstract fun pinnedPlaceDao(): PinnedPlaceDao
    abstract fun userAdditionDao(): UserAdditionDao
    abstract fun cachedPlaceDao(): CachedPlaceDao

    companion object {
        //volatile so every thread sees the instance as soon as it's created
        @Volatile
        private var instance: AtlasDatabase? = null

        //upgrading a version 1 database to version 2: only creates the new cache table, the pins and
        //additions tables aren't touched, so nobody loses their data when the app updates.
        //the sql has to match the CachedPlace class exactly, room checks it after migrating
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `place_cache` (" +
                            "`articleTitle` TEXT NOT NULL, `name` TEXT NOT NULL, `subtitle` TEXT NOT NULL, " +
                            "`country` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, " +
                            "`wikipediaTitle` TEXT, `summaryTitle` TEXT, `description` TEXT, `extract` TEXT, " +
                            "`thumbnailUrl` TEXT, `pageUrl` TEXT, `viewedAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`articleTitle`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_place_cache_viewedAt` ON `place_cache` (`viewedAt`)")
            }
        }

        //one database for the whole app, opening several copies wastes memory and can clash.
        //synchronized stops two threads creating it at the same time
        fun getInstance(context: Context): AtlasDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AtlasDatabase::class.java,
                    "digital_atlas.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}