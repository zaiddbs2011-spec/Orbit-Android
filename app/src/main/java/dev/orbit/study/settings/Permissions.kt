package dev.orbit.study.settings

import android.Manifest
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.orbit.study.timer.*
import dev.orbit.study.ui.*

@Composable
fun Permissions(always: Boolean = false) {
    val context = LocalContext.current
    var notificationsOn by remember { mutableStateOf(context.notifications.areNotificationsEnabled()) }
    var exact by remember { mutableStateOf(context.precise()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notificationsOn = it }
    LifecycleResumeEffect(Unit) {
        notificationsOn = context.notifications.areNotificationsEnabled()
        exact = context.precise()
        onPauseOrDispose { }
    }
    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
    }
    if(always || !notificationsOn || !exact) Tile {
        Eyebrow("Alerts & timing",tint)
        if(!notificationsOn) {
            Text("Allow notifications for lock-screen controls, completion alerts and revision reminders.",color=Soft)
            if(Build.VERSION.SDK_INT>=33) TextButton({ request.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications") }
        }
        if(always || !notificationsOn) TextButton({
            open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))
        }) { Text("Notification settings  ·  "+if(notificationsOn) "On" else "Off") }
        if(!exact) {
            Text("Android may delay alerts while asleep. Allow exact alarms for more precise timing.",color=Soft)
            if(Build.VERSION.SDK_INT>=31) TextButton({
                open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,"package:${context.packageName}".toUri()))
            }) { Text("Alarms & reminders") }
        } else if(always) Text("Exact alarms available",color=Soft)
    }
}
