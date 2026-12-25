package com.example.odumonitor.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

sealed interface InstallResult {
    data object Launched : InstallResult
    data class PermissionRequired(val settingsIntent: Intent) : InstallResult
    data class Failed(val reason: String) : InstallResult
}

object AppUpdateInstaller {

    fun install(context: Context, apkFilePath: String): InstallResult {
        val apkFile = File(apkFilePath)
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() == 0L) {
            return InstallResult.Failed("Update APK file not found.")
        }

        val archivePackage = readArchivePackageName(context, apkFile)
        if (archivePackage == null || archivePackage != context.packageName) {
            return InstallResult.Failed("Update APK package name does not match this app.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            return InstallResult.PermissionRequired(settingsIntent)
        }

        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallResult.Launched
        }.getOrElse { err ->
            InstallResult.Failed(err.message ?: "Could not launch the system installer.")
        }
    }

    private fun readArchivePackageName(context: Context, apkFile: File): String? {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
        return info?.packageName
    }
}
