package com.example.attendancecheckreminder

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class AppSettings(
    val targetPackage: String = "",
    val morningTime: LocalTime = LocalTime.of(9, 0),
    val eveningTime: LocalTime = LocalTime.of(21, 0),
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now().plusMonths(1),
    val enabledDays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val includeDates: Set<LocalDate> = emptySet(),
    val excludeDates: Set<LocalDate> = emptySet(),
    val savedAt: LocalDateTime? = null
)
