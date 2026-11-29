package aveek.isotopsoftware.gpsattendance.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import aveek.isotopsoftware.gpsattendance.android.navigation.GpsAttendanceApp

// FragmentActivity (a ComponentActivity) is required to show BiometricPrompt
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the system bars; each screen's Scaffold handles the insets
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            GpsAttendanceApp()
        }
    }
}
