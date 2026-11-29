package aveek.isotopsoftware.gpsattendance.core.storage

import android.content.Context

class SharedPreferencesKeyValueStore(context: Context) : KeyValueStore {
    private val preferences =
        context.applicationContext.getSharedPreferences("gps_attendance_settings", Context.MODE_PRIVATE)

    override fun getString(key: String): String? = preferences.getString(key, null)

    override fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }
}
