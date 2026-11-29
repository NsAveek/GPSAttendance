package aveek.isotopsoftware.gpsattendance.android

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import aveek.isotopsoftware.gpsattendance.android.presentation.components.compose.CustomTopAppBar
import aveek.isotopsoftware.gpsattendance.android.presentation.components.home.HomeScreen
import aveek.isotopsoftware.gpsattendance.android.presentation.components.login.LoginScreen
import aveek.isotopsoftware.gpsattendance.android.presentation.components.login.RegistrationScreen
import aveek.isotopsoftware.gpsattendance.android.presentation.components.navigation.AppBottomBar
import aveek.isotopsoftware.gpsattendance.android.presentation.components.navigation.bottomBarTabs
import aveek.isotopsoftware.gpsattendance.android.presentation.components.profile.ProfileScreen
import aveek.isotopsoftware.gpsattendance.android.presentation.components.settings.SettingsUi
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.android.presentation.util.Screens
import aveek.isotopsoftware.gpsattendance.common.DimensionTokens
import aveek.isotopsoftware.gpsattendance.data.model.AuthCredentials
import aveek.isotopsoftware.gpsattendance.domain.actions.AuthEvents
import aveek.isotopsoftware.gpsattendance.domain.states.AuthenticationState
import aveek.isotopsoftware.gpsattendance.viewmodel.AuthenticationViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

@ExperimentalFoundationApi
@ExperimentalAnimationApi
class MainActivity : ComponentActivity() {
    private val viewModel: AuthenticationViewModel by viewModel()
    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GPSAttendanceTheme {
                MainContent()
            }
        }
    }

    @Composable
    private fun MainContent() {
        val topBarState = rememberSaveable { (mutableStateOf(true)) }
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        when (currentRoute) {
            Screens.ProfileScreen.route -> {
                topBarState.value = false
            }
        }
        // The bottom bar belongs to the signed-in screens only, never Login or Registration
        val showBottomBar = bottomBarTabs.any { it.screen.route == currentRoute }

        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    AppBottomBar(
                        currentRoute = currentRoute,
                        onTabSelected = { screen ->
                            navController.navigate(screen.route) {
                                // Keep a single copy of each tab and remember its state when switching
                                popUpTo(Screens.HomeScreen.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            },
            content = { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Screens.LoginScreen.route,
                    // Only reserve space for the bottom bar; each screen handles its own top bar
                    modifier = Modifier.padding(
                        bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp
                    )
                ) {
                    composable(Screens.LoginScreen.route) {
                        val authState by viewModel.authenticationState.collectAsStateWithLifecycle()
                        // On a successful sign-in, go to Home and drop Login from the back stack,
                        // so Back from Home leaves the app instead of returning to the login form
                        LaunchedEffect(authState) {
                            if (authState is AuthenticationState.Success<*>) {
                                navController.navigate(Screens.HomeScreen.route) {
                                    popUpTo(Screens.LoginScreen.route) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                        LoginScreen(
                            contentPadding = PaddingValues(DimensionTokens.dimension40.dp),
                            viewModel = viewModel,
                            onRegistrationTabClick = {
                                navController.navigate(Screens.RegistrationScreen.route) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(Screens.RegistrationScreen.route) {
                        RegistrationScreen(
                            modifier = Modifier,
                            onRegistrationTabClick = { },
                            onLoginClick = {
                                navController.navigate(Screens.LoginScreen.route) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(Screens.HomeScreen.route) {
                        val authState by viewModel.authenticationState.collectAsStateWithLifecycle()
                        HomeScreen(
                            contentPadding = PaddingValues(DimensionTokens.dimension40.dp),
                            userEmail = (authState as? AuthenticationState.Success<*>)?.account?.toString()
                        )
                    }
                    composable(Screens.SettingsScreen.route) {
                        SettingsUi(paddingValues = PaddingValues(0.dp))
                    }
                    composable(Screens.ProfileScreen.route) {
                        ProfileScreen(
                            onBackButtonClick = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun TopAppBar(modifier: Modifier) {
        CustomTopAppBar(title =  "GPS Attendance", centerAligned = true)
    }

    @Composable
    fun CoreScreen(insets: PaddingValues, theme: Boolean, modifier: Modifier) {
        Column(
            modifier = Modifier
                .padding(insets)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val interactionSource = remember { MutableInteractionSource() }
            val isRegistrationPressed by interactionSource.collectIsPressedAsState()

            LoginScreen(insets,modifier, viewModel, onRegistrationTabClick = {})
        }

    }


    @Preview
    @Composable
    fun DefaultPreview() {
        GPSAttendanceTheme(darkTheme = true) {
            MainContent()
//            CoreScreen(PaddingValues(DimensionTokens.dimension4.dp), false, modifier = Modifier)
        }
    }
}
