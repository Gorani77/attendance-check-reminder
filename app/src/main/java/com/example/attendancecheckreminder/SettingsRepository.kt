package com.example.attendancecheckreminder

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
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
            excludeDates = prefs.getStringSet(KEY_EXCLUDE_DATES, emptySet()).orEmpty().toLocalDateSet(),
            savedAt = prefs.getString(KEY_SAVED_AT, null)?.let {
                runCatching { LocalDateTime.parse(it) }.getOrNull()
            }
        )
    }

    fun save(settings: AppSettings, updateSavedAt: Boolean = false) {
        val settingsToSave = if (updateSavedAt) {
            settings.copy(savedAt = LocalDateTime.now())
        } else {
            settings
        }
        prefs.edit()
            .putString(KEY_TARGET_PACKAGE, settingsToSave.targetPackage)
            .putString(KEY_MORNING_TIME, settingsToSave.morningTime.toString())
            .putString(KEY_EVENING_TIME, settingsToSave.eveningTime.toString())
            .putString(KEY_START_DATE, settingsToSave.startDate.toString())
            .putString(KEY_END_DATE, settingsToSave.endDate.toString())
            .putStringSet(KEY_ENABLED_DAYS, settingsToSave.enabledDays.map { it.name }.toSet())
            .putStringSet(KEY_INCLUDE_DATES, settingsToSave.includeDates.map { it.toString() }.toSet())
            .putStringSet(KEY_EXCLUDE_DATES, settingsToSave.excludeDates.map { it.toString() }.toSet())
            .putString(KEY_SAVED_AT, settingsToSave.savedAt?.toString())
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
        const val KEY_SAVED_AT = "savedAt"
    }
}
