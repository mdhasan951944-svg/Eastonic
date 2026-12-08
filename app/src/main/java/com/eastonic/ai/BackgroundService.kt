package com.eastonic.ai
import android.app.*
import android.content.Context
import android.content.Intent
import android.os.IBinder

/** Foreground service with a persistent notification. It does NOT listen to the microphone in the background. */
class BackgroundService : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (i?.action == "STOP") { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("eastonic", "Eastonic AI", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, BackgroundService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "eastonic").setContentTitle("Eastonic AI is active")
            .setContentText("Tap to open").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(open).addAction(Notification.Action.Builder(null, "Stop", stop).build()).setOngoing(true).build()
        startForeground(1, n)
        return START_STICKY
    }
    companion object {
        fun start(c: Context) = c.startForegroundService(Intent(c, BackgroundService::class.java))
        fun stop(c: Context) = c.startService(Intent(c, BackgroundService::class.java).setAction("STOP"))
    }
}
