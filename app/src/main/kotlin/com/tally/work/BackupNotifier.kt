package com.tally.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tally.MainActivity
import com.tally.R

/** Says that the automatic backup stopped working, because nobody looks for a backup until it is needed. */
object BackupNotifier {
    private const val CHANNEL_ID = "spendwise-backup"
    private const val NOTIFICATION_ID = 2300

    /** Idempotently creates the notification channel. Safe to call on every launch. */
    fun ensureChannel(context: Context) {
        val channel =
            NotificationChannel(CHANNEL_ID, "Backup problems", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when the automatic backup has not worked for some days."
            }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Posts the warning, unless POST_NOTIFICATIONS is not granted (then no-op). */
    fun showLate(context: Context) {
        if (!hasPermission(context)) return
        val openApp =
            PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_tally)
                .setContentTitle("Your backup is not working")
                .setContentText("Open Settings, then Automatic backup.")
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}
