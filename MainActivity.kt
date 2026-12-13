package com.example.campusradar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    // Compose watches this; when it changes the screen updates automatically
    private var hasPermission by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Whatever the user chose, re-check what we actually have now
        hasPermission = isLocationGranted(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        hasPermission = isLocationGranted(this)
        if (!hasPermission) requestPermissions()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (hasPermission) {
                        RadarContent()
                    } else {
                        PermissionDeniedScreen(
                            onGrant = { requestPermissions() },
                            onOpenSettings = { openAppSettings() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have changed the permission in Settings and come back
        hasPermission = isLocationGranted(this)
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        // Needed on Android 13+ so the "Hunting active" notification is visible
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
        )
    }
}

private fun isLocationGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

// ---------------- Screens ----------------

@Composable
fun PermissionDeniedScreen(onGrant: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Location needed", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            "The radar needs your precise location to find your prey. " +
                    "Please allow location access (choose \"Precise\" if asked).",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text("Grant permission") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenSettings) { Text("Open app settings") }
    }
}

@Composable
fun RadarContent() {
    val state by TrackingRepository.state.collectAsState()
    val context = LocalContext.current
    val zoneColor = state.zone.color()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Campus Radar", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        RadarView(
            distanceM = state.distanceM,
            bearingDeg = state.bearingDeg,
            headingDeg = state.headingDeg,
            hasFix = state.hasFix,
            preyColor = zoneColor,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))

        when {
            !state.tracking -> Text("Press Start to begin hunting")
            !state.hasFix -> Text("Waiting for GPS fix…")
            else -> {
                Text(
                    "${state.distanceM.roundToInt()} m",
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold
                )
                val direction = GeoUtils.compassDirection(state.bearingDeg)
                Text(
                    "Bearing: ${state.bearingDeg.roundToInt()}° ($direction)",
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    state.zone.label.uppercase(),
                    color = zoneColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("GPS accuracy: ±${state.accuracyM.roundToInt()} m", fontSize = 14.sp)
            }
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = {
                if (state.tracking) LocationTrackingService.stop(context)
                else LocationTrackingService.start(context)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state.tracking) "Stop hunting" else "Start hunting")
        }
    }
}
