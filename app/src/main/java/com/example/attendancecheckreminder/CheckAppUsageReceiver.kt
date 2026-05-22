package com.example.attendancecheckreminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class CheckAppUsageReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_CHECK) return

        val type = runCatching {
            CheckType.valueOf(intent.getStringExtra(AlarmScheduler.EXTRA_CHECK_TYPE) ?: "")
        }.getOrElse { return }

        val repository = SettingsRepository(context)
        val settings = repository.load()
        val today = LocalDate.now()

        if (DateRuleChecker.shouldRun(today, settings) && settings.targetPackage.isNotBlank()) {
            val ruleStart = when (type) {
                CheckType.MORNING -> today.atStartOfDay()
                CheckType.EVENING -> LocalDateTime.of(today, LocalTime.of(17, 50))
            }
            val rangeStart = listOfNotNull(ruleStart, settings.savedAt).maxOrNull() ?: ruleStart
            val now = LocalDateTime.now()
            val zone = ZoneId.systemDefault()
            val opened = UsageStatsHelper(context).wasAppOpened(
                settings.targetPackage,
                rangeStart.atZone(zone).toInstant().toEpochMilli(),
                now.atZone(zone).toInstant().toEpochMilli()
            )
            if (!opened) {
                NotificationHelper(context).showMissingUsageNotification(type, settings.targetPackage)
            }
        }

        AlarmScheduler(context).scheduleNext(type, settings)
    }
}
