package com.example.attendancecheckreminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun rescheduleAll(settings: AppSettings = SettingsRepository(context).load()) {
        cancelAll()
        scheduleNext(CheckType.MORNING, settings)
        scheduleNext(CheckType.EVENING, settings)
    }

    fun scheduleNext(type: CheckType, settings: AppSettings = SettingsRepository(context).load()) {
        if (settings.targetPackage.isBlank()) return
        val next = findNextDateTime(type, settings) ?: return
        val intent = Intent(context, CheckAppUsageReceiver::class.java).apply {
            action = ACTION_CHECK
            putExtra(EXTRA_CHECK_TYPE, type.name)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            type.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAtMillis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(triggerAtMillis, pendingIntent)
    }

    fun cancelAll() {
        CheckType.entries.forEach { type ->
            val intent = Intent(context, CheckAppUsageReceiver::class.java).apply {
                action = ACTION_CHECK
                putExtra(EXTRA_CHECK_TYPE, type.name)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                type.requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
    }

    private fun setAlarm(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            return
        }

        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun findNextDateTime(type: CheckType, settings: AppSettings): LocalDateTime? {
        val now = LocalDateTime.now()
        val targetTime = when (type) {
            CheckType.MORNING -> settings.morningTime
            CheckType.EVENING -> settings.eveningTime
        }
        var date = LocalDate.now()
        repeat(370) {
            val candidate = LocalDateTime.of(date, targetTime)
            if (candidate.isAfter(now) && DateRuleChecker.shouldRun(date, settings)) return candidate
            date = date.plusDays(1)
        }
        return null
    }

    companion object {
        const val ACTION_CHECK = "com.example.attendancecheckreminder.ACTION_CHECK"
        const val EXTRA_CHECK_TYPE = "checkType"
    }
}

enum class CheckType(val requestCode: Int, val labelKo: String) {
    MORNING(1001, "오전 체크"),
    EVENING(1002, "저녁 체크")
}
