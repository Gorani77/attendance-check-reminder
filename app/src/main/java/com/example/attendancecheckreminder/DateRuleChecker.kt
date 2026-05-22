package com.example.attendancecheckreminder

import java.time.LocalDate

object DateRuleChecker {
    fun shouldRun(date: LocalDate, settings: AppSettings): Boolean {
        if (date in settings.excludeDates) return false
        if (date in settings.includeDates) return true
        return !date.isBefore(settings.startDate) &&
            !date.isAfter(settings.endDate) &&
            date.dayOfWeek in settings.enabledDays
    }
}
