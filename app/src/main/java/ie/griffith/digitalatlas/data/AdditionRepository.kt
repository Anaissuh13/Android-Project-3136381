package ie.griffith.digitalatlas.data

import android.content.Context
import ie.griffith.digitalatlas.data.local.AdditionType
import ie.griffith.digitalatlas.data.local.AtlasDatabase
import ie.griffith.digitalatlas.data.local.UserAddition
import kotlinx.coroutines.flow.Flow
import java.util.Locale

//the create, read, update and delete for the user's own facts and tips, same idea as PinRepository
class AdditionRepository(context: Context) {

    private val dao = AtlasDatabase.getInstance(context).userAdditionDao()

    //every addition for one place, newest first. a flow so the list updates by itself after any change
    fun additionsFor(latitude: Double, longitude: Double): Flow<List<UserAddition>> =
        dao.getForPlace(placeKey(latitude, longitude))

    suspend fun add(latitude: Double, longitude: Double, type: AdditionType, title: String, text: String) {
        dao.insert(
            UserAddition(
                placeKey = placeKey(latitude, longitude),
                type = type,
                //trimming so stray spaces from the keyboard aren't saved
                title = title.trim(),
                text = text.trim()
            )
        )
    }

    suspend fun update(addition: UserAddition, type: AdditionType, title: String, text: String) {
        //copy() keeps the id, place and created date, and editedAt records when it was changed
        dao.update(
            addition.copy(
                type = type,
                title = title.trim(),
                text = text.trim(),
                editedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun delete(addition: UserAddition) {
        dao.delete(addition)
    }

    //the coordinates rounded to 5 decimal places (about 1 metre) as text, e.g. "53.27070,-9.05680".
    //Locale.ROOT so it always uses a dot, a phone set to german would write 53,27070 and break the key
    private fun placeKey(latitude: Double, longitude: Double): String =
        String.format(Locale.ROOT, "%.5f,%.5f", latitude, longitude)
}