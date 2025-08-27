package com.example.sampledpcapp.utils

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.sampledpcapp.models.VersionInfo

object VersionUtils {

    /**
     * Compare two versions to see if an update is needed
     * Returns:
     * - Positive number if availableVersion > currentVersion (update needed)
     * - Zero if versions are equal (no update needed)
     * - Negative number if availableVersion < currentVersion (downgrade)
     */
    fun compareVersions(current: VersionInfo?, available: VersionInfo): Int {
        // If app not installed, we need to install it (treat as update)
        if (current == null) return 1

        // First compare by version code (most reliable)
        return when {
            available.versionCode > current.versionCode -> 1  // Update available
            available.versionCode < current.versionCode -> -1 // Downgrade available
            else -> 0  // Versions are equal
        }
    }

    /**
     * Simple check: is update available?
     */
    fun isUpdateAvailable(current: VersionInfo?, available: VersionInfo): Boolean {
        return compareVersions(current, available) > 0
    }

    /**
     * Simple check: is downgrade requested?
     */
    fun isDowngradeRequested(current: VersionInfo?, available: VersionInfo): Boolean {
        return compareVersions(current, available) < 0
    }

    /**
     * Get installed app version info
     */
    fun getInstalledVersion(context: Context, packageName: String): VersionInfo? {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(packageName, 0)
            VersionInfo(
                versionName = packageInfo.versionName ?: "",
                versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    packageInfo.longVersionCode
                } else {
                    packageInfo.versionCode.toLong()
                }
            )
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

}