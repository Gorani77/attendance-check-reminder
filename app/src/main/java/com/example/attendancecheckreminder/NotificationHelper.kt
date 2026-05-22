package com.example.attendancecheckreminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class NotificationHelper(private val context: Context) {
    private val channelId = "app_usage_strong_alert"

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val channel = NotificationChannel(
            channelId,
            "앱 실행 확인 알림",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "대상 앱 실행 기록이 없을 때 울리는 강한 알림"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 700, 250, 700, 250, 1000)
            setSound(
                soundUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun showMissingUsageNotification(type: CheckType, targetPackage: String) {
        createChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val title = when (type) {
            CheckType.MORNING -> "오전 실행 기록이 없습니다"
            CheckType.EVENING -> "저녁 실행 기록이 없습니다"
        }
        val body = when (type) {
            CheckType.MORNING -> "오늘 00:00부터 오전 체크 시간까지 대상 앱을 실행하지 않았습니다."
            CheckType.EVENING -> "오늘 17:50부터 저녁 체크 시간까지 대상 앱을 실행하지 않았습니다."
        }

        val alertIntent = Intent(context, AlarmAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmAlertActivity.EXTRA_TITLE, title)
            putExtra(AlarmAlertActivity.EXTRA_BODY, "$body\n대상 앱: $targetPackage")
        }
        val alertPendingIntent = PendingIntent.getActivity(
            context,
            type.requestCode + 2000,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val confirmPendingIntent = PendingIntent.getActivity(
            context,
            type.requestCode + 3000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        val notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText("$body\n대상 앱: $targetPackage"))
            .setPriority(Notification.PRIORITY_MAX)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(confirmPendingIntent)
            .setFullScreenIntent(alertPendingIntent, true)
            .setDefaults(Notification.DEFAULT_ALL)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "확인", confirmPendingIntent)
            .build()

        context.getSystemService(NotificationManager::class.java).notify(type.requestCode, notification)
        vibrateStrongly()
    }

    private fun vibrateStrongly() {
        val pattern = longArrayOf(0, 700, 250, 700, 250, 1000)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }
}
