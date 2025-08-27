package com.example.sampledpcapp.utils

import android.annotation.TargetApi
import android.app.LauncherActivity
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.util.Log
import com.example.sampledpcapp.AdminReceiver
import com.example.sampledpcapp.models.AppInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceUtils @Inject constructor(
    private val context: Context,
    private val packageManager: PackageManager
) {

    fun isDeviceOwner(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return dpm.isDeviceOwnerApp(context.packageName)
    }

    fun isSystemApp(appInfo: ApplicationInfo): Boolean {
        return (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    fun getAllInstalledApps(): List<AppInfo> {

        val installedApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)

        return installedApps.mapNotNull { appInfo ->
            try {
                // Skip launcher to prevent recursion in kiosk mode
                if (appInfo.packageName == context.packageName) {
                    return@mapNotNull null
                }

                val packageInfo = packageManager.getPackageInfo(appInfo.packageName, 0)
                val launchIntent = packageManager.getLaunchIntentForPackage(appInfo.packageName)
                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    packageInfo.longVersionCode
                } else {
                    packageInfo.versionCode.toLong() // fallback for older devices
                }
                // Only include apps that can be launched
                if (launchIntent != null) {
                    AppInfo(
                        packageName = appInfo.packageName,
                        name = appInfo.loadLabel(packageManager).toString(),
                        icon = appInfo.loadIcon(packageManager),
                        isSystemApp = isSystemApp(appInfo),
                        versionName = packageInfo.versionName ?: "",
                        versionCode = versionCode
                    )
                } else null
            } catch (e: Exception) {
                null
            }
        }.sortedBy { it.name }
    }


    fun getInstalledAppsFlow(): Flow<List<AppInfo>> = callbackFlow {
        val packageManager = context.packageManager

        fun fetchApps(): List<AppInfo> {
            val installedApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            return installedApps.mapNotNull { appInfo ->
                try {
                    if (appInfo.packageName == context.packageName) return@mapNotNull null

                    val packageInfo = packageManager.getPackageInfo(appInfo.packageName, 0)
                    val launchIntent = packageManager.getLaunchIntentForPackage(appInfo.packageName)
                    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        packageInfo.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        packageInfo.versionCode.toLong()
                    }

                    if (launchIntent != null) {
                        AppInfo(
                            packageName = appInfo.packageName,
                            name = appInfo.loadLabel(packageManager).toString(),
                            icon = appInfo.loadIcon(packageManager),
                            isSystemApp = isSystemApp(appInfo),
                            versionName = packageInfo.versionName ?: "",
                            versionCode = versionCode
                        )
                    } else null
                } catch (e: Exception) {
                    null
                }
            }.sortedBy { it.name }
        }

        // Initial emit
        trySend(fetchApps())

        // Register BroadcastReceiver for package changes
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                Log.e("PackageReceiver", "onReceive: intent -> ${intent?.action}", )
                // whenever an app is added/removed/updated, refresh list
                trySend(fetchApps())
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }

        context.registerReceiver(receiver, filter)

        awaitClose {
            context.unregisterReceiver(receiver)
        }
    }
    fun getUserApps(): Flow<List<AppInfo>> {
        return getInstalledAppsFlow()
            .map { apps -> apps.filter { !it.isSystemApp } } // keep only user apps
    }

    fun getSystemApps(): List<AppInfo> {
        return getAllInstalledApps().filter { it.isSystemApp }
    }

    fun getDefaultLauncherInfo(): ActivityInfo? {
        val localPackageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val info = localPackageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return if (info?.activityInfo != null) info.activityInfo else null
    }

    fun getDefaultLauncher(): String? {
        val defaultLauncherInfo = getDefaultLauncherInfo()
        return defaultLauncherInfo?.packageName
    }

    fun lockSafeBoot(): Boolean {
        if (!isDeviceOwner() || Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return false
        }

        val devicePolicyManager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponentName = getAdminComponentName()

        return try {
            devicePolicyManager.addUserRestriction(adminComponentName, UserManager.DISALLOW_SAFE_BOOT)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun getAdminComponentName(): ComponentName{
     return ComponentName(context, AdminReceiver::class.java)
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    fun setDefaultLauncher() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return
        }

        val filter = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }

        val activity = ComponentName(context, com.example.sampledpcapp.ui.LauncherActivity::class.java)
        setPreferredActivity(context, filter, activity, "Set Headwind MDM as default launcher")
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    private fun setPreferredActivity(context: Context, filter: IntentFilter, activity: ComponentName?, logMessage: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return
        }

        // Set the activity as the preferred option for the device.
        val adminComponentName = getAdminComponentName()
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        try {
            if (activity != null) {
                dpm.addPersistentPreferredActivity(adminComponentName, filter, activity)
            } else {
                dpm.clearPackagePersistentPreferredActivities(adminComponentName, context.packageName)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }


    fun releaseUserRestrictions(context: Context, restrictions: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return

        val adminComponentName: ComponentName = getAdminComponentName()
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return

        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        val restrictionList = restrictions.split(",")
        for (restriction in restrictionList) {
            try {
                dpm.clearUserRestriction(adminComponentName, restriction.trim())
            } catch (_: Exception) {
                // Ignore if restriction is not set or invalid
            }
        }
    }

}