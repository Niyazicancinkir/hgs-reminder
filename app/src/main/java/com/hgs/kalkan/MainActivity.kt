package com.hgs.kalkan

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.hgs.kalkan.ui.MainScreen
import com.hgs.kalkan.ui.MainViewModel
import com.hgs.kalkan.ui.PermissionActions
import com.hgs.kalkan.ui.theme.HGSKalkanTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val actions = PermissionActions(
            requestLocation = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            requestBackgroundLocation = {
                // Arka plan konum izni ince konumdan sonra ayrı istenmelidir (API 30+).
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                )
            },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= 33) {
                    permissionLauncher.launch(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS)
                    )
                }
            },
            openNotificationListenerSettings = {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            requestSms = {
                permissionLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS))
            },
            requestCalendar = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_CALENDAR,
                        Manifest.permission.WRITE_CALENDAR
                    )
                )
            }
        )

        setContent {
            HGSKalkanTheme {
                MainScreen(viewModel = viewModel, actions = actions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Ayarlardan dönüldüğünde (örn. Bildirim Erişimi) durumları tazele.
        viewModel.refreshPermissions()
    }
}
