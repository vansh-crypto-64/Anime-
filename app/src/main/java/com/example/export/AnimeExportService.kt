package com.example.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import com.example.MainActivity
import com.example.R
import com.example.model.AnimeFilterConfig
import com.example.model.AnimeStylePreset
import com.example.model.ExportResolution
import com.example.model.SelectedVideoInfo

@UnstableApi
class AnimeExportService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                AnimeExportCoordinator.cancelExport()
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val uriString = intent.getStringExtra(EXTRA_URI)
                if (uriString.isNullOrBlank()) {
                    stopSelfCleanly()
                    return START_NOT_STICKY
                }
                val videoInfo = SelectedVideoInfo(
                    uri = Uri.parse(uriString),
                    displayName = intent.getStringExtra(EXTRA_NAME) ?: "video.mp4",
                    durationMs = intent.getLongExtra(EXTRA_DURATION_MS, 0L),
                    width = intent.getIntExtra(EXTRA_WIDTH, 0),
                    height = intent.getIntExtra(EXTRA_HEIGHT, 0),
                    fileSizeBytes = intent.getLongExtra(EXTRA_SIZE_BYTES, 0L),
                    mimeType = intent.getStringExtra(EXTRA_MIME_TYPE) ?: "video/mp4",
                )
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
                val preset = AnimeStylePreset.entries.firstOrNull { it.id == presetId }
                    ?: AnimeStylePreset.SHONEN_CEL
                val resId = intent.getStringExtra(EXTRA_RES_ID)
                val resolution = ExportResolution.entries.firstOrNull { it.id == resId }
                    ?: ExportResolution.HD_720

                val config = AnimeFilterConfig(
                    preset = preset,
                    inkStrength = intent.getFloatExtra(EXTRA_INK, preset.defaultInk),
                    celSmoothness = intent.getFloatExtra(EXTRA_SMOOTH, preset.defaultSmoothness),
                    colorVibrance = intent.getFloatExtra(EXTRA_VIBRANCE, preset.defaultVibrance),
                    animeIntensity = intent.getFloatExtra(EXTRA_INTENSITY, preset.defaultIntensity),
                    resolution = resolution,
                    keepAudio = intent.getBooleanExtra(EXTRA_KEEP_AUDIO, true),
                    previewAnimeEnabled = true,
                )

                ensureNotificationChannel()
                acquireWakeLock()

                val initialNotification = buildNotification(0, "Preparing ${videoInfo.displayName}...")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, initialNotification)
                }

                AnimeExportCoordinator.startExport(
                    context = applicationContext,
                    videoInfo = videoInfo,
                    config = config,
                    onProgressNotification = { pct, statusText ->
                        val manager = getSystemService(NotificationManager::class.java)
                        manager.notify(NOTIFICATION_ID, buildNotification(pct, statusText))
                    },
                    onServiceFinished = {
                        stopSelfCleanly()
                    },
                )
            }
        }
        return START_NOT_STICKY
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AniMorph::ExportWakeLock")
                    .apply { acquire(2 * 60 * 60 * 1000L) }
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun stopSelfCleanly() {
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.export_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.export_notification_channel_desc)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(progress: Int, statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val cancelIntent = Intent(this, AnimeExportService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPending = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.cancel_conversion), cancelPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "animorph_export_channel"
        private const val NOTIFICATION_ID = 4041

        const val ACTION_START = "com.example.export.ACTION_START"
        const val ACTION_CANCEL = "com.example.export.ACTION_CANCEL"

        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_NAME = "extra_name"
        private const val EXTRA_DURATION_MS = "extra_duration_ms"
        private const val EXTRA_WIDTH = "extra_width"
        private const val EXTRA_HEIGHT = "extra_height"
        private const val EXTRA_SIZE_BYTES = "extra_size_bytes"
        private const val EXTRA_MIME_TYPE = "extra_mime_type"
        private const val EXTRA_PRESET_ID = "extra_preset_id"
        private const val EXTRA_INK = "extra_ink"
        private const val EXTRA_SMOOTH = "extra_smooth"
        private const val EXTRA_VIBRANCE = "extra_vibrance"
        private const val EXTRA_INTENSITY = "extra_intensity"
        private const val EXTRA_RES_ID = "extra_res_id"
        private const val EXTRA_KEEP_AUDIO = "extra_keep_audio"

        fun start(context: Context, videoInfo: SelectedVideoInfo, config: AnimeFilterConfig) {
            val intent = Intent(context, AnimeExportService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URI, videoInfo.uri.toString())
                putExtra(EXTRA_NAME, videoInfo.displayName)
                putExtra(EXTRA_DURATION_MS, videoInfo.durationMs)
                putExtra(EXTRA_WIDTH, videoInfo.width)
                putExtra(EXTRA_HEIGHT, videoInfo.height)
                putExtra(EXTRA_SIZE_BYTES, videoInfo.fileSizeBytes)
                putExtra(EXTRA_MIME_TYPE, videoInfo.mimeType)
                putExtra(EXTRA_PRESET_ID, config.preset.id)
                putExtra(EXTRA_INK, config.inkStrength)
                putExtra(EXTRA_SMOOTH, config.celSmoothness)
                putExtra(EXTRA_VIBRANCE, config.colorVibrance)
                putExtra(EXTRA_INTENSITY, config.animeIntensity)
                putExtra(EXTRA_RES_ID, config.resolution.id)
                putExtra(EXTRA_KEEP_AUDIO, config.keepAudio)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancel(context: Context) {
            val intent = Intent(context, AnimeExportService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
