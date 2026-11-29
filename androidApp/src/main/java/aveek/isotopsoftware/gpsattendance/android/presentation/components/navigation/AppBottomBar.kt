package aveek.isotopsoftware.gpsattendance.android.presentation.components.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import aveek.isotopsoftware.gpsattendance.android.presentation.util.Screens

/** A destination shown in the bottom bar. */
data class BottomBarTab(val screen: Screens, val label: String, val icon: ImageVector)

/** Tabs in display order, left to right. Settings stays on the far right. */
val bottomBarTabs = listOf(
    BottomBarTab(Screens.HomeScreen, "Home", Icons.Filled.Home),
    BottomBarTab(Screens.ProfileScreen, "Profile", Icons.Filled.Person),
    BottomBarTab(Screens.SettingsScreen, "Settings", Icons.Filled.Settings),
)

@Preview
@Composable
fun PreviewAppBottomBar() {
    AppBottomBar(currentRoute = Screens.HomeScreen.route, onTabSelected = {})
}

/** Stateless bottom bar: highlights [currentRoute] and reports taps through [onTabSelected]. */
@Composable
fun AppBottomBar(
    currentRoute: String?,
    onTabSelected: (Screens) -> Unit,
) {
    NavigationBar {
        bottomBarTabs.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.screen.route,
                onClick = { onTabSelected(tab.screen) },
                // The label already names the tab, so the icon needs no separate description
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label) },
            )
        }
    }
}
