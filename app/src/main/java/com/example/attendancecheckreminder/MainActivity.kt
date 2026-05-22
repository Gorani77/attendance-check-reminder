package com.example.attendancecheckreminder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : Activity() {
    private lateinit var repository: SettingsRepository
    private lateinit var settings: AppSettings
    private lateinit var summaryText: TextView
    private lateinit var targetButton: Button
    private lateinit var morningButton: Button
    private lateinit var eveningButton: Button
    private lateinit var startDateButton: Button
    private lateinit var endDateButton: Button
    private lateinit var includeDatesText: TextView
    private lateinit var excludeDatesText: TextView
    private val dayChecks = linkedMapOf<DayOfWeek, CheckBox>()
    private var refreshing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = SettingsRepository(this)
        settings = repository.load()
        NotificationHelper(this).createChannel()
        buildUi()
        refreshUi()
        showStartupPermissionGuideIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        if (::summaryText.isInitialized) {
            refreshSummaryOnly()
        }
    }

    private fun buildUi() {
        val root = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 48)
        }
        root.addView(content)

        content.addTitle("출석체크 알리미")
        targetButton = content.addButton("감시할 앱 선택") {
            AppPicker.show(this, settings.targetPackage) {
                settings = settings.copy(targetPackage = it.packageName)
                refreshUi()
            }
        }
        morningButton = content.addButton("오전 알림 시간") {
            pickTime(settings.morningTime) { settings = settings.copy(morningTime = it); refreshUi() }
        }
        eveningButton = content.addButton("저녁 알림 시간") {
            pickTime(settings.eveningTime) {
                val eveningStart = LocalTime.of(17, 50)
                val picked = if (it.isBefore(eveningStart)) {
                    Toast.makeText(this, "저녁 알림 시간은 17:50 이후로 설정하세요.", Toast.LENGTH_SHORT).show()
                    eveningStart
                } else {
                    it
                }
                settings = settings.copy(eveningTime = picked)
                refreshUi()
            }
        }
        startDateButton = content.addButton("전체 실행 시작일") {
            pickDate(settings.startDate) { settings = settings.copy(startDate = it); refreshUi() }
        }
        endDateButton = content.addButton("전체 실행 종료일") {
            pickDate(settings.endDate) { settings = settings.copy(endDate = it); refreshUi() }
        }

        content.addSection("실행 요일")
        val daysRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        DayOfWeek.entries.forEach { day ->
            val checkBox = CheckBox(this).apply {
                text = day.koreanLabel()
                setOnCheckedChangeListener { _, _ ->
                    if (!refreshing) {
                        settings = settings.copy(enabledDays = selectedDays())
                        refreshSummaryOnly()
                    }
                }
            }
            dayChecks[day] = checkBox
            daysRow.addView(checkBox)
        }
        content.addView(daysRow)

        content.addSection("예외 실행일")
        includeDatesText = content.addBody("")
        content.addButton("예외 실행일 추가") {
            pickDate(LocalDate.now()) {
                settings = settings.copy(includeDates = settings.includeDates + it)
                refreshUi()
            }
        }
        content.addButton("예외 실행일 삭제") {
            pickDateFromSet("삭제할 예외 실행일", settings.includeDates) {
                settings = settings.copy(includeDates = settings.includeDates - it)
                refreshUi()
            }
        }

        content.addSection("예외 미실행일")
        excludeDatesText = content.addBody("")
        content.addButton("예외 미실행일 추가") {
            pickDate(LocalDate.now()) {
                settings = settings.copy(excludeDates = settings.excludeDates + it)
                refreshUi()
            }
        }
        content.addButton("예외 미실행일 삭제") {
            pickDateFromSet("삭제할 예외 미실행일", settings.excludeDates) {
                settings = settings.copy(excludeDates = settings.excludeDates - it)
                refreshUi()
            }
        }

        content.addSection("저장 및 알람")
        content.addButton("저장") {
            settings = settings.copy(savedAt = LocalDateTime.now())
            repository.save(settings)
            AlarmScheduler(this).rescheduleAll(settings)
            Toast.makeText(this, "설정을 저장하고 알람을 등록했습니다.", Toast.LENGTH_SHORT).show()
            refreshUi()
        }
        content.addButton("초기화") {
            confirmReset()
        }

        content.addSection("권한 안내")
        content.addBody("사용 기록 접근, 알림, 정확한 알람 권한이 필요합니다. 배터리 최적화 제외는 제조사 정책에 따라 알람 지연을 줄이는 데 도움이 됩니다.")
        content.addButton("사용 기록 접근 권한 설정") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        content.addButton("알림 권한 요청") {
            requestNotificationPermission()
        }
        content.addButton("정확한 알람 권한 설정") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                })
            } else {
                Toast.makeText(this, "이 Android 버전에서는 별도 설정이 필요 없습니다.", Toast.LENGTH_SHORT).show()
            }
        }
        content.addButton("배터리 최적화 제외 설정") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        content.addSection("현재 설정")
        summaryText = content.addBody("")
        setContentView(root)
    }

    private fun refreshUi() {
        refreshing = true
        targetButton.text = "감시할 앱: ${settings.targetPackage.ifBlank { "선택 안 됨" }}"
        morningButton.text = "오전 알림 시간: ${settings.morningTime.format(TIME_FORMAT)}"
        eveningButton.text = "저녁 알림 시간: ${settings.eveningTime.format(TIME_FORMAT)}"
        startDateButton.text = "전체 실행 시작일: ${settings.startDate}"
        endDateButton.text = "전체 실행 종료일: ${settings.endDate}"
        dayChecks.forEach { (day, checkBox) ->
            if (checkBox.isChecked != (day in settings.enabledDays)) {
                checkBox.isChecked = day in settings.enabledDays
            }
        }
        refreshing = false
        includeDatesText.text = settings.includeDates.formatDates()
        excludeDatesText.text = settings.excludeDates.formatDates()
        refreshSummaryOnly()
    }

    private fun refreshSummaryOnly() {
        val usageAccess = if (UsageStatsHelper(this).hasUsageAccess()) "허용됨" else "필요"
        val exactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) "허용됨" else "필요"
        } else {
            "불필요"
        }
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) "허용됨" else "필요"
        } else {
            "허용됨"
        }
        summaryText.text = """
            대상 앱: ${settings.targetPackage.ifBlank { "선택 안 됨" }}
            오전 체크: ${settings.morningTime.format(TIME_FORMAT)} / 기준 00:00부터 검사 시각까지
            저녁 체크: ${settings.eveningTime.format(TIME_FORMAT)} / 기준 17:50부터 검사 시각까지
            기간: ${settings.startDate} ~ ${settings.endDate}
            요일: ${settings.enabledDays.sortedBy { it.value }.joinToString(", ") { it.koreanLabel() }}
            예외 실행일: ${settings.includeDates.formatDates()}
            예외 미실행일: ${settings.excludeDates.formatDates()}
            사용 기록 접근 권한: $usageAccess
            알림 권한: $notification
            정확한 알람 권한: $exactAlarm
            설정 저장 시각: ${settings.savedAt?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) ?: "저장 안 됨"}
        """.trimIndent()
    }

    private fun selectedDays(): Set<DayOfWeek> =
        dayChecks.filterValues { it.isChecked }.keys.toSet()

    private fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(this, { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) }, initial.hour, initial.minute, true).show()
    }

    private fun pickDate(initial: LocalDate, onPicked: (LocalDate) -> Unit) {
        DatePickerDialog(
            this,
            { _, year, month, day -> onPicked(LocalDate.of(year, month + 1, day)) },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        ).show()
    }

    private fun pickDateFromSet(title: String, dates: Set<LocalDate>, onPicked: (LocalDate) -> Unit) {
        if (dates.isEmpty()) {
            Toast.makeText(this, "삭제할 날짜가 없습니다.", Toast.LENGTH_SHORT).show()
            return
        }
        val sortedDates = dates.sorted()
        android.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(sortedDates.map { it.toString() }.toTypedArray()) { _, which -> onPicked(sortedDates[which]) }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        } else {
            Toast.makeText(this, "이 Android 버전에서는 알림 권한이 자동 허용됩니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showStartupPermissionGuideIfNeeded() {
        val missingPermissions = buildList {
            if (!UsageStatsHelper(this@MainActivity).hasUsageAccess()) {
                add("사용 기록 접근 권한")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add("알림 권한")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            ) {
                add("정확한 알람 권한")
            }
        }
        if (missingPermissions.isEmpty()) return

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 12, 32, 0)
        }
        container.addView(TextView(this).apply {
            text = "앱이 정상적으로 검사하고 알림을 울리려면 아래 권한이 필요합니다.\n\n" +
                missingPermissions.joinToString("\n") { "- $it" }
            textSize = 15f
            setPadding(0, 0, 0, 16)
        })

        if (!UsageStatsHelper(this).hasUsageAccess()) {
            container.addButton("사용 기록 접근 권한 설정") {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            container.addButton("알림 권한 요청") {
                requestNotificationPermission()
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        ) {
            container.addButton("정확한 알람 권한 설정") {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                })
            }
        }

        AlertDialog.Builder(this)
            .setTitle("권한 설정 필요")
            .setView(container)
            .setNegativeButton("나중에", null)
            .show()
    }

    private fun confirmReset() {
        android.app.AlertDialog.Builder(this)
            .setTitle("설정 초기화")
            .setMessage("모든 설정을 기본값으로 되돌리고 등록된 알람을 취소할까요?")
            .setPositiveButton("초기화") { _, _ ->
                settings = AppSettings()
                repository.save(settings)
                AlarmScheduler(this).cancelAll()
                Toast.makeText(this, "설정을 초기화했습니다.", Toast.LENGTH_SHORT).show()
                refreshUi()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun LinearLayout.addTitle(textValue: String) {
        addView(TextView(context).apply {
            text = textValue
            textSize = 26f
            setPadding(0, 0, 0, 24)
        })
    }

    private fun LinearLayout.addSection(textValue: String) {
        addView(TextView(context).apply {
            text = textValue
            textSize = 20f
            setPadding(0, 32, 0, 8)
        })
    }

    private fun LinearLayout.addBody(textValue: String): TextView {
        val textView = TextView(context).apply {
            text = textValue
            textSize = 15f
            setPadding(0, 8, 0, 8)
        }
        addView(textView)
        return textView
    }

    private fun LinearLayout.addButton(textValue: String, onClick: (View) -> Unit): Button {
        val button = Button(context).apply {
            text = textValue
            isAllCaps = false
            setOnClickListener { view -> onClick(view) }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        }
        addView(button)
        return button
    }

    private fun Set<LocalDate>.formatDates(): String =
        if (isEmpty()) "없음" else sorted().joinToString(", ") { it.toString() }

    private fun DayOfWeek.koreanLabel(): String = when (this) {
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
        DayOfWeek.SUNDAY -> "일"
    }

    companion object {
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
    }
}
