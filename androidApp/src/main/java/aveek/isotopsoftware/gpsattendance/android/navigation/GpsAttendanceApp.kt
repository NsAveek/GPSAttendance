package aveek.isotopsoftware.gpsattendance.android.navigation

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import aveek.isotopsoftware.gpsattendance.android.presentation.components.history.AttendanceHistoryRoute
import aveek.isotopsoftware.gpsattendance.android.presentation.components.home.HomeRoute
import aveek.isotopsoftware.gpsattendance.android.presentation.components.login.LoginRoute
import aveek.isotopsoftware.gpsattendance.android.presentation.components.login.RegistrationScreen
import aveek.isotopsoftware.gpsattendance.android.presentation.components.office.OfficePickerRoute
import aveek.isotopsoftware.gpsattendance.android.presentation.components.profile.ProfileRoute
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyle
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import aveek.isotopsoftware.gpsattendance.profile.presentation.AppViewModel
import org.koin.androidx.compose.koinViewModel
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.DayTimelineRoute

/**
 * App root: applies the chosen theme and shows the signed-out or the signed-in graph,
 * decided by the session. Signing in or out swaps the whole graph, so Back can never return
 * to the login form after sign-in, or to a signed-in screen after sign-out.
 */
@Composable
fun GpsAttendanceApp(appViewModel: AppViewModel = koinViewModel()) {
    val appState by appViewModel.state.collectAsStateWithLifecycle()
    val darkTheme = when (appState.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    GPSAttendanceTheme(darkTheme = darkTheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (appState.isSignedIn) SignedInNavHost(appState.clockStyle) else SignedOutNavHost()
        }
    }
}

@Composable
private fun SignedOutNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AppDestination.Login) {
        composable<AppDestination.Login> {
            LoginRoute(
                onRegisterClick = dropUnlessResumed { navController.navigate(AppDestination.Registration) },
            )
        }
        composable<AppDestination.Registration> {
            RegistrationScreen(
                modifier = Modifier,
                onRegistrationTabClick = {},
                onLoginClick = dropUnlessResumed { navController.navigateUp() },
            )
        }
    }
}

/** Screens get plain callbacks, never the NavController; dropUnlessResumed ignores double taps. */
@Composable
private fun SignedInNavHost(clockStyle: ClockStyle) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AppDestination.Home) {
        composable<AppDestination.Home> {
            HomeRoute(
                clockStyle = clockStyle,
                onOpenProfile = dropUnlessResumed { navController.navigate(AppDestination.Profile) },
                onOpenHistory = dropUnlessResumed { navController.navigate(AppDestination.History) },
                onChooseOffice = dropUnlessResumed { navController.navigate(AppDestination.OfficePicker) },
                onOpenTimeline = dropUnlessResumed { navController.navigate(AppDestination.DayTimeline) },
            )
        }
        composable<AppDestination.DayTimeline> {
            DayTimelineRoute(onBack = dropUnlessResumed { navController.navigateUp() })
        }
        composable<AppDestination.Profile> {
            ProfileRoute(
                onBack = dropUnlessResumed { navController.navigateUp() },
                onOpenOfficePicker = dropUnlessResumed { navController.navigate(AppDestination.OfficePicker) },
            )
        }
        composable<AppDestination.OfficePicker> {
            // Saving goes straight back: to Home or to Profile, wherever it was opened from
            OfficePickerRoute(
                onBack = dropUnlessResumed { navController.navigateUp() },
                onSaved = { navController.navigateUp() },
            )
        }
        composable<AppDestination.History> {
            AttendanceHistoryRoute(onBack = dropUnlessResumed { navController.navigateUp() })
        }
    }
}
