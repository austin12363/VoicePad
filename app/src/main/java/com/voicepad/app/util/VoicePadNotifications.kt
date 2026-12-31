package com.voicepad.app.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.voicepad.app.MainActivity
import com.voicepad.app.R

object VoicePadNotifications {

    const val API_LIVE_UPDATES = 36

    const val CHANNEL_RECORDING_LIVE = "voicepad_recording_live"
    const val CHANNEL_TRANSCRIPTION_LIVE = "voicepad_transcription_live"
    const val CHANNEL_DOWNLOADS_LIVE = "voicepad_downloads_live"
    const val CHANNEL_TRANSCRIPTION_DONE = "voicepad_transcription_done"

    private val LEGACY_CHANNEL_IDS = listOf(
        "voicepad_recording",
        "voicepad_transcription",
        "voicepad_downloads",
    )

    const val VOICEPAD_NOTIFICATION_COLOR: Int = 0xFFB84327.toInt()

    const val EXTRA_OPEN_DESTINATION = "com.voicepad.app.extra.OPEN_DESTINATION"
    const val EXTRA_RECORDING_ID = "com.voicepad.app.extra.RECORDING_ID"

    private const val DEST_RECORDER = "recorder"
    private const val DEST_DETAIL = "detail"
    private const val DEST_SETTINGS_SPEECH = "settings_speech"

    sealed interface NotificationDestination {
        data object Recorder : NotificationDestination
        data class Detail(val recordingId: String) : NotificationDestination
        data object SettingsSpeech : NotificationDestination
    }

    fun ensureLiveChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        LEGACY_CHANNEL_IDS.forEach { legacyId ->
            runCatching { manager.deleteNotificationChannel(legacyId) }
        }

        val recordingChannel = NotificationChannel(
            CHANNEL_RECORDING_LIVE,
            context.getString(R.string.channel_recording_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_recording_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val transcriptionChannel = NotificationChannel(
            CHANNEL_TRANSCRIPTION_LIVE,
            context.getString(R.string.channel_transcription_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_transcription_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val downloadsChannel = NotificationChannel(
            CHANNEL_DOWNLOADS_LIVE,
            context.getString(R.string.channel_downloads_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_downloads_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val transcriptionDoneChannel = NotificationChannel(
            CHANNEL_TRANSCRIPTION_DONE,
            context.getString(R.string.channel_transcription_done_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_transcription_done_description)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannels(
            listOf(
                recordingChannel,
                transcriptionChannel,
                downloadsChannel,
                transcriptionDoneChannel,
            ),
        )
    }

    fun applyLiveProgress(
        builder: NotificationCompat.Builder,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
        shortCriticalText: String?,
    ): NotificationCompat.Builder {
        builder
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setRequestPromotedOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(VOICEPAD_NOTIFICATION_COLOR)

        if (!shortCriticalText.isNullOrBlank()) {
            builder.setShortCriticalText(shortCriticalText.take(7))
        }

        if (Build.VERSION.SDK_INT >= API_LIVE_UPDATES) {
            val style = NotificationCompat.ProgressStyle()
            if (indeterminate || max <= 0) {
                style.setProgressIndeterminate(true)
            } else {
                val safeProgress = progress.coerceIn(0, max)
                style
                    .addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(max)
                            .setColor(VOICEPAD_NOTIFICATION_COLOR),
                    )
                    .setProgress(safeProgress)
                    .setStyledByProgress(true)
            }
            builder.setStyle(style)
        } else {
            if (indeterminate || max <= 0) {
                builder.setProgress(0, 0, true)
            } else {
                builder.setProgress(max, progress.coerceIn(0, max), false)
            }
        }
        return builder
    }

    fun formatCriticalPercent(
        progress: Int,
        max: Int,
        indeterminate: Boolean,
        fallbackLabel: String,
    ): String {
        if (indeterminate || max <= 0) {
            return fallbackLabel.take(7)
        }
        val pct = ((progress.toLong().coerceIn(0L, max.toLong()) * 100L) / max.toLong()).toInt()
        return "${pct}%"
    }

    fun completionNotificationId(recordingId: String): Int =
        2100 + (recordingId.hashCode() and 0x7FFF)

    fun createOpenIntent(
        context: Context,
        destination: NotificationDestination,
    ): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        when (destination) {
            NotificationDestination.Recorder -> {
                putExtra(EXTRA_OPEN_DESTINATION, DEST_RECORDER)
            }
            is NotificationDestination.Detail -> {
                putExtra(EXTRA_OPEN_DESTINATION, DEST_DETAIL)
                putExtra(EXTRA_RECORDING_ID, destination.recordingId)
            }
            NotificationDestination.SettingsSpeech -> {
                putExtra(EXTRA_OPEN_DESTINATION, DEST_SETTINGS_SPEECH)
            }
        }
    }

    fun createOpenPendingIntent(
        context: Context,
        destination: NotificationDestination,
        requestCode: Int,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        createOpenIntent(context, destination),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun parseDestination(intent: Intent?): NotificationDestination? {
        intent ?: return null
        return when (intent.getStringExtra(EXTRA_OPEN_DESTINATION)) {
            DEST_RECORDER -> NotificationDestination.Recorder
            DEST_DETAIL -> {
                val recordingId = intent.getStringExtra(EXTRA_RECORDING_ID)
                if (recordingId.isNullOrBlank()) null else NotificationDestination.Detail(recordingId)
            }
            DEST_SETTINGS_SPEECH -> NotificationDestination.SettingsSpeech
            else -> null
        }
    }

    fun canPostLiveUpdates(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= API_LIVE_UPDATES) {
            NotificationManagerCompat.from(context).canPostPromotedNotifications()
        } else {
            false
        }

    fun createLiveUpdateSettingsIntent(context: Context): Intent {
        val action = if (Build.VERSION.SDK_INT >= API_LIVE_UPDATES) {
            Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS
        } else {
            Settings.ACTION_APP_NOTIFICATION_SETTINGS
        }
        return Intent(action).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }
}
