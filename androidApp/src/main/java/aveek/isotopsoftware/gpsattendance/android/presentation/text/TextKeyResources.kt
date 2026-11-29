package aveek.isotopsoftware.gpsattendance.android.presentation.text

import androidx.annotation.StringRes
import aveek.isotopsoftware.gpsattendance.android.R
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.auth.presentation.AuthText
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileText
import aveek.isotopsoftware.gpsattendance.core.text.TextKey

// Generated from the shared text keys; every key must have a string in res/values/strings.xml.

/** The Android string resource for a shared text key. */
@StringRes
internal fun TextKey.stringRes(): Int = when (this) {
        is AuthText -> when (this) {
            AuthText.LOGIN_MISSING_CREDENTIALS -> R.string.auth_login_missing_credentials
            AuthText.LOGIN_REJECTED -> R.string.auth_login_rejected
            AuthText.LOGIN_FORGOT_PASSWORD_UNAVAILABLE -> R.string.auth_login_forgot_password_unavailable
        }
        is AttendanceText -> when (this) {
            AttendanceText.CHECKING_LOCATION -> R.string.attendance_checking_location
            AttendanceText.NO_OFFICE_CHOSEN -> R.string.attendance_no_office_chosen
            AttendanceText.TODAY_NOT_CHECKED_IN -> R.string.attendance_today_not_checked_in
            AttendanceText.TODAY_CHECKED_IN -> R.string.attendance_today_checked_in
            AttendanceText.TODAY_CHECKED_OUT -> R.string.attendance_today_checked_out
            AttendanceText.CHECK_IN_HINT -> R.string.attendance_check_in_hint
            AttendanceText.ACTION_ATTEND -> R.string.attendance_action_attend
            AttendanceText.ACTION_CHECK_OUT -> R.string.attendance_action_check_out
            AttendanceText.ACTION_VERIFY_IDENTITY -> R.string.attendance_action_verify_identity
            AttendanceText.ACTION_CHECK_AGAIN -> R.string.attendance_action_check_again
            AttendanceText.ACTION_ALLOW_LOCATION -> R.string.attendance_action_allow_location
            AttendanceText.ACTION_ALLOW_PRECISE_LOCATION -> R.string.attendance_action_allow_precise_location
            AttendanceText.ACTION_TURN_ON_LOCATION -> R.string.attendance_action_turn_on_location
            AttendanceText.ACTION_CHOOSE_OFFICE -> R.string.attendance_action_choose_office
            AttendanceText.ACTION_DONE_FOR_TODAY -> R.string.attendance_action_done_for_today
            AttendanceText.PRESENCE_AT_OFFICE -> R.string.attendance_presence_at_office
            AttendanceText.PRESENCE_AWAY -> R.string.attendance_presence_away
            AttendanceText.PRESENCE_PERMISSION -> R.string.attendance_presence_permission
            AttendanceText.PRESENCE_PRECISE_LOCATION -> R.string.attendance_presence_precise_location
            AttendanceText.PRESENCE_SERVICES_OFF -> R.string.attendance_presence_services_off
            AttendanceText.PRESENCE_TOO_IMPRECISE -> R.string.attendance_presence_too_imprecise
            AttendanceText.PRESENCE_UNAVAILABLE -> R.string.attendance_presence_unavailable
            AttendanceText.IDENTITY_UNAVAILABLE -> R.string.attendance_identity_unavailable
            AttendanceText.IDENTITY_FAILED -> R.string.attendance_identity_failed
            AttendanceText.CHECKED_IN_AT -> R.string.attendance_checked_in_at
            AttendanceText.CHECKED_OUT_AT -> R.string.attendance_checked_out_at
            AttendanceText.CHECKED_OUT -> R.string.attendance_checked_out
            AttendanceText.CHECK_IN_FAILED -> R.string.attendance_check_in_failed
            AttendanceText.CHECK_OUT_FAILED -> R.string.attendance_check_out_failed
            AttendanceText.ERROR_NOT_SIGNED_IN -> R.string.attendance_error_not_signed_in
            AttendanceText.ERROR_OFFICES_UNAVAILABLE -> R.string.attendance_error_offices_unavailable
            AttendanceText.ERROR_NO_OFFICE_CHECK_IN -> R.string.attendance_error_no_office_check_in
            AttendanceText.ERROR_NO_OFFICE_CHECK_OUT -> R.string.attendance_error_no_office_check_out
            AttendanceText.ERROR_IDENTITY_NOT_CONFIRMED -> R.string.attendance_error_identity_not_confirmed
            AttendanceText.ERROR_ALREADY_CHECKED_IN -> R.string.attendance_error_already_checked_in
            AttendanceText.ERROR_NOT_CHECKED_IN -> R.string.attendance_error_not_checked_in
            AttendanceText.ERROR_ALREADY_CHECKED_OUT -> R.string.attendance_error_already_checked_out
            AttendanceText.ERROR_PERMISSION_CHECK_IN -> R.string.attendance_error_permission_check_in
            AttendanceText.ERROR_PERMISSION_CHECK_OUT -> R.string.attendance_error_permission_check_out
            AttendanceText.ERROR_LOCATION_UNAVAILABLE -> R.string.attendance_error_location_unavailable
            AttendanceText.ERROR_PRECISE_CHECK_IN -> R.string.attendance_error_precise_check_in
            AttendanceText.ERROR_PRECISE_CHECK_OUT -> R.string.attendance_error_precise_check_out
            AttendanceText.ERROR_SERVICES_OFF_CHECK_IN -> R.string.attendance_error_services_off_check_in
            AttendanceText.ERROR_SERVICES_OFF_CHECK_OUT -> R.string.attendance_error_services_off_check_out
            AttendanceText.ERROR_MOCK_LOCATION_CHECK_IN -> R.string.attendance_error_mock_location_check_in
            AttendanceText.ERROR_MOCK_LOCATION_CHECK_OUT -> R.string.attendance_error_mock_location_check_out
            AttendanceText.ERROR_TOO_IMPRECISE -> R.string.attendance_error_too_imprecise
            AttendanceText.ERROR_OUTSIDE_OFFICE -> R.string.attendance_error_outside_office
            AttendanceText.RECORD_DATE -> R.string.attendance_record_date
            AttendanceText.RECORD_TIME_IN -> R.string.attendance_record_time_in
            AttendanceText.RECORD_TIME_IN_OUT -> R.string.attendance_record_time_in_out
            AttendanceText.RECORD_DISTANCE -> R.string.attendance_record_distance
            AttendanceText.OFFICE_DETAIL -> R.string.attendance_office_detail
            AttendanceText.OFFICE_SAVE_SIGN_IN -> R.string.attendance_office_save_sign_in
            AttendanceText.OFFICE_SAVE_FAILED -> R.string.attendance_office_save_failed
        }
        is ProfileText -> when (this) {
            ProfileText.THEME_SYSTEM -> R.string.profile_theme_system
            ProfileText.THEME_LIGHT -> R.string.profile_theme_light
            ProfileText.THEME_DARK -> R.string.profile_theme_dark
            ProfileText.CLOCK_DIGITAL -> R.string.profile_clock_digital
            ProfileText.CLOCK_ANALOG -> R.string.profile_clock_analog
        }
    else -> error("No string resource for $resourceKey")
}
