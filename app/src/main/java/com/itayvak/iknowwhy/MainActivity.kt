package com.itayvak.iknowwhy

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itayvak.iknowwhy.service.AppGateService
import com.itayvak.iknowwhy.ui.AppDetailScreen
import com.itayvak.iknowwhy.ui.AppListScreen
import com.itayvak.iknowwhy.ui.AppListViewModel
import com.itayvak.iknowwhy.ui.SettingsScreen
import com.itayvak.iknowwhy.ui.theme.IKnowWhyTheme

class MainActivity : ComponentActivity() {

    private var accessibilityEnabled by mutableStateOf(false)
    private var notificationsEnabled by mutableStateOf(true)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationsEnabled = areNotificationsEnabled()
            // Android stops showing the prompt after repeated denials; fall back to the settings page.
            if (!granted && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                openNotificationSettings()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IKnowWhyTheme {
                AppNavigation()
            }
        }
    }

    /**
     * Three screens, so plain state is enough: [LIST], [SETTINGS], or [APP_PREFIX] + package name
     * for a tracked app's page. Both sub-pages go back to the list.
     */
    @Composable
    private fun AppNavigation() {
        val viewModel: AppListViewModel = viewModel()
        val apps by viewModel.apps.collectAsState()
        var screen by rememberSaveable { mutableStateOf(LIST) }
        // Keeps the list's search text and scroll position while another page is open.
        val stateHolder = rememberSaveableStateHolder()
        val goBack = { screen = LIST }

        BackHandler(enabled = screen != LIST, onBack = goBack)

        // Opaque, theme-colored backdrop so the cross-fade never reveals the window behind it.
        AnimatedContent(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            targetState = screen,
            transitionSpec = {
                val forward = targetState != LIST
                (slideInHorizontally { if (forward) it / 4 else -it / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 4 else it / 4 } + fadeOut())
            },
            label = "screen"
        ) { current ->
            val app = current.removePrefix(APP_PREFIX)
                .takeIf { current.startsWith(APP_PREFIX) }
                ?.let { pkg -> apps?.find { it.packageName == pkg } }
            when {
                current == SETTINGS -> SettingsScreen(
                    gateTitle = viewModel.gateTitle,
                    onGateTitleChange = viewModel::setGateTitle,
                    resumeWindowMinutes = viewModel.resumeWindowMinutes,
                    onResumeWindowMinutesChange = viewModel::setResumeWindowMinutes,
                    overPlanAlert = viewModel.overPlanAlert,
                    onOverPlanAlertChange = viewModel::setOverPlanAlert,
                    onClearAllData = viewModel::clearAllData,
                    onBack = goBack
                )

                app != null -> {
                    val history = remember(app.packageName) { viewModel.history(app.packageName) }
                    AppDetailScreen(
                        app = app,
                        icons = viewModel.icons,
                        history = history,
                        onEditTime = viewModel::editSessionTime,
                        onDeleteOpen = viewModel::deleteOpen,
                        onBack = goBack
                    )
                }

                else -> stateHolder.SaveableStateProvider(LIST) {
                    AppListScreen(
                        accessibilityEnabled = accessibilityEnabled,
                        notificationsEnabled = notificationsEnabled,
                        onAllowNotifications = ::requestNotifications,
                        onOpenAccessibilitySettings = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        onTrackedAppClick = { screen = APP_PREFIX + it.packageName },
                        onOpenSettings = { screen = SETTINGS },
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accessibilityEnabled = isGateServiceEnabled()
        notificationsEnabled = areNotificationsEnabled()
    }

    private fun areNotificationsEnabled() =
        getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Permission granted (or not needed) but notifications are switched off in settings.
            openNotificationSettings()
        }
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    private fun isGateServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val self = ComponentName(this, AppGateService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
    }

    private companion object {
        const val LIST = "list"
        const val SETTINGS = "settings"
        const val APP_PREFIX = "app:"
    }
}
