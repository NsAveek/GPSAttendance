package aveek.isotopsoftware.gpsattendance.server.auth

import aveek.isotopsoftware.gpsattendance.core.api.ApiErrorCode

/** A request that can't succeed, with a message the app can show as it is. */
class AuthFailure(val code: ApiErrorCode, message: String) : Exception(message)
