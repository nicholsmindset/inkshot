package com.deenhustle.app.health

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.deenhustle.app.alarms.AlarmChannels
import com.deenhustle.app.alarms.AdhanSounds
import com.deenhustle.app.alarms.HealthDetail
import com.deenhustle.app.alarms.HealthItem
import com.deenhustle.app.alarms.HealthRow
import com.deenhustle.app.core.device.SettingsTarget

/** What a red row's "Fix" button does. */
sealed interface Fix {
    /** Runtime permission dialog (POST_NOTIFICATIONS on 13+). */
    data class RequestPermission(val permission: String) : Fix
    data class OpenSettings(val intent: Intent) : Fix
    /** In-app destination (the OEM wizard). */
    data object OemGuide : Fix
}

object HealthFixes {

    fun fixFor(context: Context, row: HealthRow, notificationPermissionAsked: Boolean): Fix? = when (row.item) {
        HealthItem.NOTIFICATIONS -> when {
            row.detail == HealthDetail.CHANNEL_BLOCKED -> Fix.OpenSettings(
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, AlarmChannels.adhanChannelId(AdhanSounds.ALL.first().id)),
            )
            // After one denial Android stops showing the dialog, so go to Settings instead.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermissionAsked ->
                Fix.RequestPermission(Manifest.permission.POST_NOTIFICATIONS)
            else -> Fix.OpenSettings(appNotificationSettings(context))
        }
        HealthItem.EXACT_ALARMS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Fix.OpenSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context)))
        } else {
            null
        }
        HealthItem.FULL_SCREEN -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Fix.OpenSettings(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri(context)))
        } else {
            null
        }
        // The list screen needs no special permission (Play restricts REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        // maker-specific steps are in the OEM wizard.
        HealthItem.BATTERY_OPTIMIZATION -> Fix.OpenSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        HealthItem.DND_ACCESS -> Fix.OpenSettings(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        HealthItem.SCHEDULE -> when (row.detail) {
            HealthDetail.INEXACT -> fixFor(context, HealthRow(HealthItem.EXACT_ALARMS, row.status), notificationPermissionAsked)
            else -> Fix.OemGuide // alarms were dropped: the phone's battery manager is the usual cause
        }
        HealthItem.LAST_ADHAN -> null
    }

    fun forGuideTarget(context: Context, target: SettingsTarget, component: String?): Intent? = when (target) {
        SettingsTarget.APP_DETAILS -> appDetails(context)
        SettingsTarget.BATTERY_OPTIMIZATION_LIST -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        SettingsTarget.APP_NOTIFICATIONS -> appNotificationSettings(context)
        SettingsTarget.COMPONENT -> component?.split('/', limit = 2)?.takeIf { it.size == 2 }?.let { (pkg, cls) ->
            Intent().setComponent(ComponentName(pkg, cls))
        }
        SettingsTarget.NONE -> null
    }

    /** Opens [intent]; maker screens move between versions, so fall back to app info. */
    fun launch(context: Context, intent: Intent) {
        val flagged = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(flagged)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: SecurityException) {
            context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun appDetails(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))

    private fun appNotificationSettings(context: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    private fun packageUri(context: Context) = "package:${context.packageName}".toUri()
}
