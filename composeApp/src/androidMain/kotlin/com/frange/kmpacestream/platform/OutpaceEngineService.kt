package com.frange.kmpacestream.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import java.io.File

/**
 * Foreground service that runs the bundled Outpace engine (`liboutpace.so`, a PIE executable
 * shipped in jniLibs) as a child process serving the Ace-compatible HTTP API on 127.0.0.1:6878.
 */
class OutpaceEngineService : Service() {

    private var process: Process? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        startEngine()
        return START_NOT_STICKY
    }

    private fun startEngine() {
        if (process?.isAlive == true) return
        val exe = File(applicationInfo.nativeLibraryDir, "liboutpace.so")
        if (!exe.exists()) {
            Log.e(TAG, "Engine binary not found: ${exe.absolutePath}")
            return
        }
        try {
            val dataDir = File(filesDir, "outpace").apply { mkdirs() }
            val pb = ProcessBuilder(exe.absolutePath, "serve")
                .directory(dataDir)
                .redirectErrorStream(true)
            pb.environment().apply {
                put("HOME", dataDir.absolutePath)
                put("XDG_DATA_HOME", dataDir.absolutePath)
                put("XDG_CONFIG_HOME", dataDir.absolutePath)
                put("TMPDIR", cacheDir.absolutePath)
                // In-memory rewind history for the seek bar (~10 min or 128 MiB per stream)
                put("OUTPACE_HISTORY_SECONDS", "600")
                put("OUTPACE_HISTORY_BYTES", "134217728")
                put("OUTPACE_HISTORY_TOTAL_BYTES", "134217728")
                // Casting to a TV: the engine must accept connections from the home network
                if (com.frange.kmpacestream.presentation.main.StreamFavoritesManager.loadUi().castEnabled) {
                    put("OUTPACE_ENABLE_CAST", "1")
                    put("OUTPACE_BIND", "0.0.0.0:6878")
                }
            }
            process = pb.start().also { p ->
                Thread({
                    p.inputStream.bufferedReader().forEachLine { Log.d(TAG, it) }
                    Log.w(TAG, "Engine exited")
                }, "outpace-log").apply { isDaemon = true }.start()
            }
            Log.i(TAG, "Outpace started")
        } catch (e: Exception) {
            Log.e(TAG, "Could not start engine", e)
        }
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Streaming engine", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("Zigurat Player")
            .setContentText("Streaming engine running")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    /** The user swiped the app away: stop the engine so it does not keep downloading in the background. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        process?.destroy()
        process = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "OutpaceEngine"
        private const val CHANNEL = "engine"
        private const val NOTIF_ID = 6878

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OutpaceEngineService::class.java))
        }
    }
}
