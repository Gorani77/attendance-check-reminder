package com.example.attendancecheckreminder

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("attendance_check_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val now = LocalDate.now()
        return AppSettings(
            targetPackage = prefs.getString(KEY_TARGET_PACKAGE, "") ?: "",
            morningTime = LocalTime.parse(prefs.getString(KEY_MORNING_TIME, "09:00")),
            eveningTime = LocalTime.parse(prefs.getString(KEY_EVENING_TIME, "21:00")),
            startDate = LocalDate.parse(prefs.getString(KEY_START_DATE, now.toString())),
            endDate = LocalDate.parse(prefs.getString(KEY_END_DATE, now.plusMonths(1).toString())),
            enabledDays = prefs.getStringSet(KEY_ENABLED_DAYS, DayOfWeek.entries.map { it.name }.toSet())
                .orEmpty()
                .mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
                .toSet(),
            includeDates = prefs.getStringSet(KEY_INCLUDE_DATES, emptySet()).orEmpty().toLocalDateSet(),
            excludeDates = prefs.getStringSet(KEY_EXCLUDE_DATES, emptySet()).orEmpty().toLocalDateSet()
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_TARGET_PACKAGE, settings.targetPackage)
            .putString(KEY_MORNING_TIME, settings.morningTime.toString())
            .putString(KEY_EVENING_TIME, settings.eveningTime.toString())
            .putString(KEY_START_DATE, settings.startDate.toString())
            .putString(KEY_END_DATE, settings.endDate.toString())
            .putStringSet(KEY_ENABLED_DAYS, settings.enabledDays.map { it.name }.toSet())
            .putStringSet(KEY_INCLUDE_DATES, settings.includeDates.map { it.toString() }.toSet())
            .putStringSet(KEY_EXCLUDE_DATES, settings.excludeDates.map { it.toString() }.toSet())
            .apply()
    }

    private fun Set<String>.toLocalDateSet(): Set<LocalDate> =
        mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    private companion object {
        const val KEY_TARGET_PACKAGE = "targetPackage"
        const val KEY_MORNING_TIME = "morningTime"
        const val KEY_EVENING_TIME = "eveningTime"
        const val KEY_START_DATE = "startDate"
        const val KEY_END_DATE = "endDate"
        const val KEY_ENABLED_DAYS = "enabledDays"
        const val KEY_INCLUDE_DATES = "includeDates"
        const val KEY_EXCLUDE_DATES = "excludeDates"
    }
}
