package aveek.isotopsoftware.gpsattendance.android.presentation.text

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import java.text.NumberFormat
import java.util.Date

/** The words for shared text, from res/values/strings.xml, in the device's language. */
fun Context.resolve(text: UiText): String {
    val args = text.args.map { formatArg(it) }.toTypedArray<Any>()
    return getString(text.key.stringRes(), *args)
}

/** Composable version of [resolve]; re-reads when the language or locale changes. */
@Composable
fun UiText.asString(): String {
    LocalConfiguration.current
    return LocalContext.current.resolve(this)
}

private fun Context.formatArg(arg: TextArg): String = when (arg) {
    is TextArg.Plain -> arg.value
    is TextArg.Number -> NumberFormat.getIntegerInstance().format(arg.value)
    // Follows the device's 12/24-hour setting
    is TextArg.Time -> DateFormat.getTimeFormat(this).format(Date(arg.epochMillis))
    is TextArg.Text -> resolve(arg.value)
    is TextArg.Date -> DateUtils.formatDateTime(
        this,
        arg.epochMillis,
        DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or
            DateUtils.FORMAT_ABBREV_ALL,
    )
}
