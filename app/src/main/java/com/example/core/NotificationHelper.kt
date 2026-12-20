package com.example.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.service.AlarmEventReceiver
import com.example.service.VibrationAlertActivity

object NotificationHelper {
    const val CHANNEL_TASKS = "tasks"
    const val CHANNEL_PRAYERS = "prayers"
    const val CHANNEL_PRAYERS_VIBRATE = "prayers_vibrate"
    const val CHANNEL_PRAYERS_SILENT = "prayers_silent"
    const val CHANNEL_FAJR = "fajr_alarm"
    const val CHANNEL_VIBRATION = "focus_vibration"
    const val CHANNEL_BLOCKER = "blocker_service"
    const val CHANNEL_REVIEWS = "reviews"

    const val NOTIF_ID_FGS = 1001
    const val NOTIF_ID_VIBRATION = 1002
    const val NOTIF_ID_FAJR = 1003
    const val NOTIF_ID_PERM_REVOKED = 1004
    const val NOTIF_ID_PRAYER = 1005
    const val NOTIF_ID_SELF_CONTROL = 1006
    const val NOTIF_ID_REVIEW = 1007
    const val NOTIF_ID_PROGRESS = 1008
    const val NOTIF_ID_TASK_BASE = 2000

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val tasksChannel = NotificationChannel(
            CHANNEL_TASKS,
            "কাজ ও রুটিন",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "দৈনিক কাজের শুরু, শেষ ও অগ্রগতির নোটিফিকেশন"
            enableVibration(true)
        }

        val prayersChannel = NotificationChannel(
            CHANNEL_PRAYERS,
            "নামাজের সময়",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "নামাজের সময় ও পূর্ব-সতর্কতা (শব্দ ও ভাইব্রেশন)"
            enableVibration(true)
        }

        val prayersVibrateChannel = NotificationChannel(
            CHANNEL_PRAYERS_VIBRATE,
            "নামাজের সময় (শুধু ভাইব্রেট)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "নামাজের সময় ও পূর্ব-সতর্কতা (শব্দ ছাড়া ভাইব্রেশন)"
            setSound(null, null)
            enableVibration(true)
        }

        val prayersSilentChannel = NotificationChannel(
            CHANNEL_PRAYERS_SILENT,
            "নামাজের সময় (সাইলেন্ট)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "নামাজের সময় ও পূর্ব-সতর্কতা (নীরব)"
            setSound(null, null)
            enableVibration(false)
        }

        val fajrChannel = NotificationChannel(
            CHANNEL_FAJR,
            "ফজরের জোরালো অ্যালার্ম",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "ফজরের জোরালো ফুল-স্ক্রিন অ্যালার্ম"
            enableVibration(true)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            setSound(
                alarmUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val vibChannel = NotificationChannel(
            CHANNEL_VIBRATION,
            "ফোকাস ভাইব্রেশন",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "কাজের শুরুতে ভাইব্রেশন ও ফুল-স্ক্রিন অ্যালার্ট"
            enableVibration(true)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val blockerChannel = NotificationChannel(
            CHANNEL_BLOCKER,
            "অ্যাপ লক ও ব্যাকগ্রাউন্ড সার্ভিস",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "সক্রিয় অ্যাপ লক এবং ভাইব্রেশন চলাকালীন স্থায়ী নোটিফিকেশন"
            setShowBadge(false)
        }

        val reviewsChannel = NotificationChannel(
            CHANNEL_REVIEWS,
            "সাপ্তাহিক রিভিউ ও আত্মসংযম",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "সাপ্তাহিক রিভিউ ও দৈনিক রিমাইন্ডার"
        }

        nm.createNotificationChannels(
            listOf(
                tasksChannel,
                prayersChannel,
                prayersVibrateChannel,
                prayersSilentChannel,
                fajrChannel,
                vibChannel,
                blockerChannel,
                reviewsChannel
            )
        )
    }

    fun prayerChannelForMode(soundMode: String): String = when (soundMode) {
        "vibrate" -> CHANNEL_PRAYERS_VIBRATE
        "silent" -> CHANNEL_PRAYERS_SILENT
        else -> CHANNEL_PRAYERS
    }

    fun buildForegroundServiceNotification(context: Context, title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_BLOCKER)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .build()
    }

    fun postTaskStartNotification(
        context: Context,
        taskId: Long,
        taskName: String,
        windowText: String,
        fullScreenVibration: Boolean
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val tickIntent = Intent(context, AlarmEventReceiver::class.java).apply {
            action = AlarmEventReceiver.ACTION_TICK_TASK
            putExtra(AlarmEventReceiver.EXTRA_TASK_ID, taskId)
        }
        val tickPending = PendingIntent.getBroadcast(
            context,
            (NOTIF_ID_TASK_BASE + taskId).toInt(),
            tickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppPending = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channel = if (fullScreenVibration) CHANNEL_VIBRATION else CHANNEL_TASKS
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("কাজের সময় শুরু হয়েছে")
            .setContentText("$taskName ($windowText)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppPending)
            .addAction(0, "টিক দিন", tickPending)

        if (fullScreenVibration) {
            val fullScreenIntent = Intent(context, VibrationAlertActivity::class.java).apply {
                putExtra(VibrationAlertActivity.EXTRA_MODE, VibrationAlertActivity.MODE_VIBRATION)
                putExtra(VibrationAlertActivity.EXTRA_TITLE, taskName)
                putExtra(VibrationAlertActivity.EXTRA_TASK_ID, taskId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val fullScreenPending = PendingIntent.getActivity(
                context,
                NOTIF_ID_VIBRATION,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(fullScreenPending, true)
        }

        nm.notify((NOTIF_ID_TASK_BASE + (taskId % 500)).toInt(), builder.build())
    }

    fun postFajrAlarmNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val fullScreenIntent = Intent(context, VibrationAlertActivity::class.java).apply {
            putExtra(VibrationAlertActivity.EXTRA_MODE, VibrationAlertActivity.MODE_FAJR)
            putExtra(VibrationAlertActivity.EXTRA_TITLE, "ফজরের নামাজের সময়")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            NOTIF_ID_FAJR,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_FAJR)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("ফজরের সময় হয়েছে")
            .setContentText("অ্যালার্ম বন্ধ করতে ১০ সেকেন্ড চেপে ধরে রাখুন")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreenPending, true)
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_ID_FAJR, notif)
    }

    fun cancelFajrNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_FAJR)
    }

    fun postSimpleNotification(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        body: String,
        silent: Boolean = false
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openPending = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setSilent(silent)
            .setContentIntent(openPending)
        nm.notify(id, builder.build())
    }

    fun postPermissionRevokedNotification(context: Context, missingNames: String) {
        postSimpleNotification(
            context = context,
            id = NOTIF_ID_PERM_REVOKED,
            channelId = CHANNEL_TASKS,
            title = "অনুমতি বন্ধ হয়ে গেছে",
            body = "অ্যাপ লক ও অ্যালার্ম সচল রাখতে পুনরায় অনুমতি দিন: $missingNames"
        )
    }
}
