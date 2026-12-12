package com.routeweather.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.routeweather.app.i18n.Lang
import com.routeweather.app.i18n.S

/** Notifications for the live trip: one ongoing status line and one-off hazard alerts. */
object Notifier {
    private const val CH_LIVE = "live"
    private const val CH_ALERT = "alerts"
    const val ID_LIVE = 1
    private var nextAlertId = 100

    fun channels(ctx: Context, s: S) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_LIVE, s.notifLiveChannel, NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_ALERT, s.notifAlertChannel, NotificationManager.IMPORTANCE_HIGH))
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun ongoing(ctx: Context, s: S, text: String): Notification =
        NotificationCompat.Builder(ctx, CH_LIVE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(s.notifLiveTitle)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(ctx))
            .build()

    private fun allowed(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun updateLive(ctx: Context, s: S, text: String) {
        if (!allowed(ctx)) return
        try { NotificationManagerCompat.from(ctx).notify(ID_LIVE, ongoing(ctx, s, text)) } catch (e: SecurityException) { }
    }

    fun alert(ctx: Context, s: S, text: String) {
        if (!allowed(ctx)) return
        channels(ctx, s)
        val n = NotificationCompat.Builder(ctx, CH_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("⚠️ " + s.notifAlertChannel)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        try { NotificationManagerCompat.from(ctx).notify(nextAlertId++, n) } catch (e: SecurityException) { }
    }
}

/**
 * Foreground service of type "location": keeps GPS updates coming while the phone is locked or
 * another app (e.g. navigation) is in front. The tracking itself stays in [MainViewModel].
 */
class LiveTripService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val lang = Lang.entries.firstOrNull { it.name == intent?.getStringExtra(EXTRA_LANG) } ?: Lang.EN
        val s = S.of(lang)
        Notifier.channels(this, s)
        val n = Notifier.ongoing(this, s, intent?.getStringExtra(EXTRA_TEXT) ?: s.liveWaiting)
        try {
            ServiceCompat.startForeground(
                this, Notifier.ID_LIVE, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: Exception) {
            stopSelf() // not allowed right now; tracking still works while the app is open
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val EXTRA_LANG = "lang"
        private const val EXTRA_TEXT = "text"

        fun start(ctx: Context, lang: Lang, text: String) {
            try {
                ContextCompat.startForegroundService(
                    ctx, Intent(ctx, LiveTripService::class.java).putExtra(EXTRA_LANG, lang.name).putExtra(EXTRA_TEXT, text),
                )
            } catch (e: Exception) { }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, LiveTripService::class.java))
        }
    }
}
