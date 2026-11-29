package aveek.isotopsoftware.gpsattendance.text

import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.auth.presentation.AuthText
import aveek.isotopsoftware.gpsattendance.core.text.TextKey
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileText
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every shared text key must have the same string, with the same placeholders, in Android's
 * strings.xml and iOS's Localizable.strings. Runs on the JVM, from the :shared module folder.
 */
class StringResourcesTest {

    private val keys: List<TextKey> = AuthText.entries + AttendanceText.entries + ProfileText.entries

    private val android: Map<String, String> = Regex("""<string name="([a-z0-9_]+)">(.*?)</string>""")
        .findAll(File("../androidApp/src/main/res/values/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    private val ios: Map<String, String> = Regex(""""([a-z0-9_]+)" = "(.*)";""")
        .findAll(File("../iosApp/iosApp/en.lproj/Localizable.strings").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun keysAreUnique() {
        assertEquals(keys.size, keys.map { it.resourceKey }.toSet().size)
    }

    @Test
    fun everyKeyHasAnAndroidAndAnIosString() {
        val missingAndroid = keys.map { it.resourceKey }.filter { it !in android }
        val missingIos = keys.map { it.resourceKey }.filter { it !in ios }
        assertTrue(missingAndroid.isEmpty(), "Missing in strings.xml: $missingAndroid")
        assertTrue(missingIos.isEmpty(), "Missing in Localizable.strings: $missingIos")
    }

    @Test
    fun placeholdersMatchOnBothPlatforms() {
        for (key in keys.map { it.resourceKey }) {
            val androidSlots = Regex("""%(\d)\$s""").findAll(android.getValue(key)).map { it.groupValues[1] }.toSet()
            val iosSlots = Regex("""%(\d)\$@""").findAll(ios.getValue(key)).map { it.groupValues[1] }.toSet()
            assertEquals(androidSlots, iosSlots, "Placeholders differ for $key")
        }
    }
}
