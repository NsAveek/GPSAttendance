package aveek.isotopsoftware.gpsattendance.core.storage

/**
 * Small persistent key-value storage for settings such as the theme.
 * SharedPreferences on Android, NSUserDefaults on iOS.
 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

/** Non-persistent store for tests and previews. */
class InMemoryKeyValueStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()
    override fun getString(key: String): String? = values[key]
    override fun putString(key: String, value: String) {
        values[key] = value
    }
}
