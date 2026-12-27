package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.example.engine.AlertNotifier
import com.example.ui.SentinelShell
import com.example.ui.SentinelViewModel
import com.example.ui.theme.SentinelWatchTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SentinelViewModel by viewModels {
        SentinelViewModel.Factory((application as SentinelApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        setContent {
            SentinelWatchTheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshNotificationPermission()
                }

                // Request runtime POST_NOTIFICATIONS politely on first entry on Android 13+
                LaunchedEffect(Unit) {
                    viewModel.refreshNotificationPermission()
                }

                SentinelShell(
                    viewModel = viewModel,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.refreshNotificationPermission()
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNotificationPermission()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val alertId = intent?.getLongExtra(AlertNotifier.EXTRA_ALERT_ID, -1L) ?: -1L
        if (alertId > 0L) {
            viewModel.openAlertById(alertId)
        }
    }
}
