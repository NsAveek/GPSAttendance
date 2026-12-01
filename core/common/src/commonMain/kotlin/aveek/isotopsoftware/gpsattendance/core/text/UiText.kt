package aveek.isotopsoftware.gpsattendance.core.text

/**
 * Identifies one user-facing string. Each feature has an enum of its keys. [resourceKey] is the
 * name of the string in Android's strings.xml and in iOS's Localizable.strings.
 */
interface TextKey {
    val resourceKey: String
}

/** A value placed into a string. Times and dates are formatted by each platform for the device's locale. */
sealed interface TextArg {
    data class Plain(val value: String) : TextArg
    data class Number(val value: Int) : TextArg
    data class Time(val epochMillis: Long) : TextArg
    data class Date(val epochMillis: Long) : TextArg

    /** Another text placed inside this one, e.g. a duration "6h 40m" in "In office · 6h 40m". */
    data class Text(val value: UiText) : TextArg
}

/**
 * Text for the user, without the words themselves: shared code says *which* string and with
 * which values, and each platform reads it from its own string resources. This keeps every
 * user-facing string in strings.xml / Localizable.strings, ready for translation.
 */
data class UiText(val key: TextKey, val args: List<TextArg>) {
    constructor(key: TextKey, vararg args: TextArg) : this(key, args.toList())
}
