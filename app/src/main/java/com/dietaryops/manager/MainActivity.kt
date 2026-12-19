package com.dietaryops.manager

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.dietaryops.manager.data.SettingsManager
import androidx.activity.SystemBarStyle
import com.dietaryops.manager.ui.AdaptiveMainLayout
import com.dietaryops.manager.ui.screens.FacilitySetupScreen
import com.dietaryops.manager.ui.theme.DeliveryScannerTheme
import com.dietaryops.manager.util.RemoteConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

class MainActivity : ComponentActivity() {

    private lateinit var productManager: ProductManager
    private lateinit var printerManager: ZebraPrinterManager
    private lateinit var settingsManager: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            )
        )

        try {
            // Safely initialize Firebase Remote Config on startup
            RemoteConfigManager.initialize()
            RemoteConfigManager.fetchAndActivate()
        } catch (e: Exception) {
            Log.e("MainActivity", "RemoteConfig init skipped: ${e.message}")
        }

        try {
            productManager = ProductManager(this)
            printerManager = ZebraPrinterManager(this)
            settingsManager = SettingsManager(this)
        } catch (e: Exception) {
            Log.e("MainActivity", "Core managers init exception: ${e.message}")
            finish()
            return
        }

        setContent {
            DeliveryScannerTheme {
                Surface {
                    val context = LocalContext.current
                    // Universal phase 1 gate: a fresh install is unconfigured
                    // and must finish facility setup before the main app,
                    // catalog seeding, or any sync can run.
                    var facilityConfigured by remember {
                        mutableStateOf(settingsManager.isFacilityConfigured)
                    }
                    val permissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) { _ -> }

                    LaunchedEffect(facilityConfigured) {
                        val permsToRequest = mutableListOf(Manifest.permission.CAMERA)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.BLUETOOTH_CONNECT
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                            if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.BLUETOOTH_SCAN
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
                            }
                        }
                        if (permsToRequest.isNotEmpty()) {
                            permissionLauncher.launch(permsToRequest.toTypedArray())
                        }

                        if (facilityConfigured) {
                            // Seed default catalog & expiration rules
                            productManager.seedDefaultsIfEmpty()

                            // Sync dynamic remote config in background on launch
                            RemoteConfig.syncConfig(context, settingsManager.webAppUrl)

                            // Drain any unsynced scan records left from previous sessions
                            com.dietaryops.manager.work.SyncWorker.enqueue(context)
                        }
                    }

                    if (facilityConfigured) {
                        AdaptiveMainLayout(
                            productManager = productManager,
                            printerManager = printerManager,
                            settingsManager = settingsManager
                        )
                    } else {
                        FacilitySetupScreen(
                            settingsManager = settingsManager,
                            onConfigured = {
                                facilityConfigured = settingsManager.isFacilityConfigured
                            }
                        )
                    }
                }
            }
        }
    }
}
