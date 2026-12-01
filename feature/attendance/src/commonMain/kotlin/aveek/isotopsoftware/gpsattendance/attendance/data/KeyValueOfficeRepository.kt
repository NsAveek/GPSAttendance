package aveek.isotopsoftware.gpsattendance.attendance.data

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val SELECTED_OFFICE_KEY_PREFIX = "selected_office."

/**
 * Offices come from the (fake) backend; the employee's choice is saved on the device together
 * with the office's location, so it survives restarts and is what check-in sends.
 */
class KeyValueOfficeRepository(
    private val store: KeyValueStore,
    private val directory: List<Office> = OfficeConfig.offices,
) : OfficeRepository {

    private val json = Json { ignoreUnknownKeys = true }

    // Bumped on every save so observers re-read the store
    private val changes = MutableStateFlow(0)

    override suspend fun offices(): List<Office> = directory

    override fun selectedOffice(userId: String): Flow<Office?> =
        changes.map { read(userId) }.distinctUntilChanged()

    override suspend fun selectOffice(userId: String, office: Office) {
        store.putString(key(userId), json.encodeToString(SavedOffice.serializer(), SavedOffice.from(office)))
        changes.update { it + 1 }
    }

    private fun read(userId: String): Office? {
        val saved = store.getString(key(userId)) ?: return null
        return try {
            val office = json.decodeFromString(SavedOffice.serializer(), saved).toOffice()
            // The company's current record wins (an office may move); the saved copy is the fallback
            directory.firstOrNull { it.id == office.id } ?: office
        } catch (e: SerializationException) {
            null // Unreadable (for example from an older version): ask the employee to choose again
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun key(userId: String) = SELECTED_OFFICE_KEY_PREFIX + userId
}

@Serializable
private data class SavedOffice(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    // Missing in choices saved by earlier versions; the defaults are the usual 9:00–18:00
    val opensAtMinute: Int = 9 * 60,
    val closesAtMinute: Int = 18 * 60,
) {
    fun toOffice() = Office(id, name, GeoPoint(latitude, longitude), radiusMeters, opensAtMinute, closesAtMinute)

    companion object {
        fun from(office: Office) = SavedOffice(
            id = office.id,
            name = office.name,
            latitude = office.location.latitude,
            longitude = office.location.longitude,
            radiusMeters = office.radiusMeters,
            opensAtMinute = office.opensAtMinute,
            closesAtMinute = office.closesAtMinute,
        )
    }
}
