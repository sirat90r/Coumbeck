package com.example.service

import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.view.KeyEvent
import com.example.ComebackApp
import com.example.core.PermissionManager
import com.example.data.db.EventMetricType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object MediaPauseHelper {

    fun pauseMediaForLockedPackage(context: Context, lockedPackage: String) {
        val app = context.applicationContext as? ComebackApp
        var pausedTargeted = false

        try {
            if (PermissionManager.isNotificationListenerEnabled(context)) {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val comp = ComponentName(context, ComebackNotificationListenerService::class.java)
                val controllers = msm.getActiveSessions(comp)
                for (controller in controllers) {
                    if (controller.packageName == lockedPackage) {
                        val state = controller.playbackState?.state
                        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                            controller.transportControls.pause()
                            pausedTargeted = true
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Fallback below
        }

        if (!pausedTargeted) {
            try {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                if (audioManager.isMusicActive) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                            .build()
                        audioManager.requestAudioFocus(req)
                        audioManager.abandonAudioFocusRequest(req)
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.requestAudioFocus(
                            null,
                            AudioManager.STREAM_MUSIC,
                            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                        )
                    }
                    audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
                    audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
                    pausedTargeted = true
                }
            } catch (_: Throwable) {
            }
        }

        if (pausedTargeted && app != null) {
            app.logger.log("MediaPause", "Paused media for locked package: $lockedPackage")
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app.repo.recordMetric(EventMetricType.MEDIA_PAUSE, lockedPackage, 1L)
                } catch (_: Throwable) {
                }
            }
        }
    }
}
