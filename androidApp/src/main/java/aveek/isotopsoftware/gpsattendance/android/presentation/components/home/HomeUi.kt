package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import aveek.isotopsoftware.gpsattendance.android.presentation.components.compose.CustomTopAppBar
import aveek.isotopsoftware.gpsattendance.common.DimensionTokens

@Preview
@Composable
fun PreviewHomeScreen() {
    HomeScreen(contentPadding = PaddingValues(24.dp), userEmail = "employee@example.com")
}

/**
 * Landing screen after a successful sign-in. Placeholder for now: the Attend button and the
 * on-premises status are added with the attendance feature (Phases 5–6).
 */
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    userEmail: String?,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = {
            CustomTopAppBar(title = "GPS ATTENDANCE", centerAligned = true)
        }
    ) {
        Box(
            modifier = modifier
                .padding(contentPadding)
                .fillMaxSize(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(text = "Welcome", style = MaterialTheme.typography.displayMedium)
                if (userEmail != null) {
                    Spacer(modifier = Modifier.size(DimensionTokens.dimension8.dp))
                    Text(text = userEmail, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Text(
                text = "Powered by Isotop Software Inc.",
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
