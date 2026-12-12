package com.deshboard.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/**
 * Keeps the process in the foreground while a model loads / replies or a file is copied, so Android neither kills it
 * nor moves it to the slow (background) cores when the user switches apps or the screen turns off.
 * [begin] and [end] are counted and are called from the main thread.
 */
class AiService : Service() {
    private var lastStartId = 0
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "AI kaam", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE
            )
            val note = Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("Deshboard AI kaam kar raha hai")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(1, note)
            running = this
            if (wake == null) {
                wake = getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "deshboard:ai")
                    .apply { setReferenceCounted(false); acquire(15 * 60_000L) }
            }
            // The work may already be over (very quick reply): stop only after startForeground, or Android crashes the app.
            if (count == 0) finish()
        } catch (_: Throwable) {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun finish() {
        running = null
        release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(lastStartId)
    }

    private fun release() {
        try {
            wake?.takeIf { it.isHeld }?.release()
        } catch (_: Throwable) {
        }
        wake = null
    }

    override fun onDestroy() {
        release()
        if (running === this) running = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "ai_work"
        private var count = 0
        private var running: AiService? = null

        fun begin(ctx: Context) {
            count++
            try {
                ctx.startForegroundService(Intent(ctx, AiService::class.java))
            } catch (_: Throwable) {
                // Not allowed from the background: the work still runs, only without the protection.
            }
        }

        fun end() {
            if (count > 0) count--
            if (count == 0) running?.finish()
        }
    }
}
