package com.tally.ui.screens.settings

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tally.data.notify.TallyNotificationListenerService

/**
 * Whether the app holds the system "Notification access" grant. It is not a
 * runtime permission and can be revoked outside the app, so it is checked again
 * each time the screen resumes.
 */
@Composable
fun rememberNotificationAccess(): Boolean {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(isNotificationAccessGranted(context)) }
    LifecycleResumeEffect(context) {
        granted = isNotificationAccessGranted(context)
        onPauseOrDispose {}
    }
    return granted
}

private fun isNotificationAccessGranted(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

/**
 * Opens the system "Notification access" screen. On API 30+ deep-links straight
 * to the app's own switch; below that (and on any failure) falls back to the full
 * listener list.
 */
fun openNotificationAccessSettings(context: Context) {
    val fallback = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val component = ComponentName(context, TallyNotificationListenerService::class.java)
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        } else {
            fallback
        }
    runCatching { context.startActivity(intent) }
        .onFailure { runCatching { context.startActivity(fallback) } }
}

/**
 * Turns the recording of Google Pay payments on or off. On asks for what is still
 * missing: first the permission to post the confirmation, then the essential
 * "Notification access", which only the phone's own settings screen can grant.
 */
@Composable
fun rememberRecordingSwitch(
    accessGranted: Boolean,
    onChange: (Boolean) -> Unit,
): (Boolean) -> Unit {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (!accessGranted) openNotificationAccessSettings(context)
        }
    return { enabled ->
        onChange(enabled)
        when {
            !enabled -> Unit
            needsPostPermission(context) -> launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            !accessGranted -> openNotificationAccessSettings(context)
        }
    }
}

/** True on Android 13 and later while the user has not allowed the app to post notifications. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun needsPostPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
