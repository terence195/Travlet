package com.terence.travlet.notify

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
import com.terence.travlet.MainActivity
import com.terence.travlet.data.Trip
import com.terence.travlet.data.formatMoney

/** Sends the "80% of your budget used" and "over budget" notifications. */
object BudgetNotifier {

    private const val CHANNEL_ID = "budget_alerts"

    /** Android 8+ needs a channel before notifications can be shown. Safe to call often. */
    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, "Budget alerts", NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Tells you when a trip uses 80% and 100% of its budget" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** [percent] is 80 or 100. */
    fun warn(context: Context, trip: Trip, percent: Int, spent: Double) {
        if (!canNotify(context)) return
        createChannel(context)

        val title = if (percent >= 100) "${trip.name}: over budget" else "${trip.name}: $percent% of budget used"
        val text = "You've spent ${formatMoney(spent, trip.homeCurrency)} of ${formatMoney(trip.budget, trip.homeCurrency)}."

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify((trip.id * 1000 + percent).toInt(), notification)
        } catch (e: SecurityException) {
            // Permission was turned off in Settings: skip quietly.
        }
    }
}
