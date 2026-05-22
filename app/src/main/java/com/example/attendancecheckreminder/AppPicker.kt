package com.example.attendancecheckreminder

import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Toast

object AppPicker {
    data class PickableApp(val label: String, val packageName: String)

    fun show(context: Context, selectedPackage: String, onSelected: (PickableApp) -> Unit) {
        val apps = loadInstalledLaunchableApps(context.packageManager)
        if (apps.isEmpty()) {
            Toast.makeText(context, "선택할 수 있는 설치 앱을 찾지 못했습니다.", Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 12, 32, 0)
        }
        val searchInput = EditText(context).apply {
            hint = "앱 이름 또는 패키지명 검색"
            setSingleLine(true)
        }
        val listView = ListView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                context.dp(420)
            )
        }
        container.addView(searchInput)
        container.addView(listView)

        var filteredApps = apps
        val adapter = ArrayAdapter(
            context,
            android.R.layout.simple_list_item_1,
            filteredApps.toDisplayLabels(selectedPackage)
        )
        listView.adapter = adapter

        val dialog = AlertDialog.Builder(context)
            .setTitle("감시할 앱 선택")
            .setView(container)
            .setNegativeButton("취소", null)
            .create()

        fun updateList(query: String) {
            filteredApps = apps.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
            adapter.clear()
            adapter.addAll(filteredApps.toDisplayLabels(selectedPackage))
            adapter.notifyDataSetChanged()
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateList(s?.toString().orEmpty().trim())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        listView.setOnItemClickListener { _, _, position, _ ->
            filteredApps.getOrNull(position)?.let {
                onSelected(it)
                dialog.dismiss()
            }
        }

        dialog.setOnShowListener {
            searchInput.requestFocus()
            context.getSystemService(InputMethodManager::class.java)
                .showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
        }
        dialog.show()
    }

    private fun loadInstalledLaunchableApps(packageManager: PackageManager): List<PickableApp> {
        val installedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(0)
        }
        return installedApps
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .map {
                PickableApp(
                    label = it.loadLabel(packageManager).toString(),
                    packageName = it.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun List<PickableApp>.toDisplayLabels(selectedPackage: String): List<String> =
        map {
            val selectedMark = if (it.packageName == selectedPackage) "  *" else ""
            "${it.label} (${it.packageName})$selectedMark"
        }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
