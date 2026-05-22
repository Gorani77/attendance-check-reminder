package com.example.attendancecheckreminder

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

object AppPicker {
    data class PickableApp(val label: String, val packageName: String)

    fun show(context: Context, selectedPackage: String, onSelected: (PickableApp) -> Unit) {
        val apps = loadLaunchableApps(context.packageManager)
        val labels = apps.map {
            if (it.packageName == selectedPackage) "${it.label} (${it.packageName})  *" else "${it.label} (${it.packageName})"
        }.toTypedArray()

        AlertDialog.Builder(context)
            .setTitle("감시할 앱 선택")
            .setItems(labels) { _, which -> onSelected(apps[which]) }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun loadLaunchableApps(packageManager: PackageManager): List<PickableApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map {
                PickableApp(
                    label = it.loadLabel(packageManager).toString(),
                    packageName = it.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}
