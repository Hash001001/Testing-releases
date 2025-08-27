package com.example.sampledpcapp.utils

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.sampledpcapp.AdminReceiver
import com.example.sampledpcapp.downloader.ApkDownloader
import com.example.sampledpcapp.models.AppInstallTask
import com.example.sampledpcapp.models.InstallState
import com.example.sampledpcapp.receiver.AppInstallReceiver
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.getValue

class AppInstallUtils @Inject constructor(
    private val context: Context,
    private val apkDownloader: ApkDownloader
) {
    private val devicePolicyManager: DevicePolicyManager by lazy {
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    }

    private val deviceAdminComponent: ComponentName by lazy {
        ComponentName(context, AdminReceiver::class.java)
    }

    suspend fun installApp(
        task: AppInstallTask,
        onProgress: ((Int) -> Unit)? = null
    ): InstallState {
        // Check internet
        if (!NetworkUtils.isInternetAvailable(context)) {
            return InstallState.NoInternet
        }
        return try {
            // Download with progress
            val apkFile = apkDownloader.downloadApk(task.apkUrl) { progress ->
                onProgress?.invoke(progress)
            } ?: return InstallState.Error("Download failed")

            // Install silently
            val result = installWithPackageInstaller(apkFile, task.packageName)

            // Cleanup
            apkDownloader.cleanupApkFile(task.apkUrl)

            result
        } catch (e: Exception) {
            val retryable = e !is SecurityException && task.canRetry()
            InstallState.Error("Installation failed: ${e.message}", retryable)
        }
    }

    @RequiresApi(Build.VERSION_CODES.LOLLIPOP)
    private fun installWithPackageInstaller(apkFile: File, packageName: String): InstallState {
        return try {
            val packageInstaller = context.packageManager.packageInstaller
            val sessionParams = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            sessionParams.setAppPackageName(packageName)

            val sessionId = packageInstaller.createSession(sessionParams)
            val session = packageInstaller.openSession(sessionId)

            val inputStream = FileInputStream(apkFile)
            val outputStream = session.openWrite("${packageName}_install", 0, apkFile.length())

            inputStream.copyTo(outputStream)
            session.fsync(outputStream)
            outputStream.close()
            inputStream.close()

            // Create install intent
            val intent = Intent(context, AppInstallReceiver::class.java)
            intent.action = "APP_INSTALL_ACTION"
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            session.commit(pendingIntent.intentSender)
            session.close()
            InstallState.Success(packageName)
        } catch (e: Exception) {
            InstallState.Error("PackageInstaller failed: ${e.message}")
        }
    }



    suspend fun uninstallApp(packageName: String): InstallState {
            // First try silent uninstallation
            var result = uninstallWithPackageInstaller(packageName)

            if (result is InstallState.InProgress) {
                // Wait for uninstallation to complete
                result = waitForUninstallation(packageName)
            }
            return result
    }

    @RequiresApi(Build.VERSION_CODES.LOLLIPOP)
    private fun uninstallWithPackageInstaller(packageName: String): InstallState {
        return try {
            val packageInstaller = context.packageManager.packageInstaller

            // Create uninstall intent
            val intent = Intent(context, AppInstallReceiver::class.java)
            intent.action = "APP_UNINSTALL_ACTION"
            intent.putExtra("packageName", packageName)

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                packageName.hashCode(), // Use package name hash as request code
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Perform uninstallation
            packageInstaller.uninstall(packageName, pendingIntent.intentSender)

            InstallState.InProgress
        } catch (e: Exception) {
            InstallState.Error("PackageInstaller uninstall failed: ${e.message}")
        }
    }

    suspend fun waitForUninstallation(packageName: String, timeoutSeconds: Int = 30): InstallState {
        return withContext(Dispatchers.IO) {
            var attempts = 0
            val maxAttempts = timeoutSeconds

            while (attempts < maxAttempts) {
                if (!isPackageInstalled(packageName)) {
                    return@withContext InstallState.Success(packageName)
                }
                delay(1000) // Check every second
                attempts++
            }

            InstallState.Error("Uninstallation timeout - app not removed after $timeoutSeconds seconds")
        }
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        } catch (e: Exception) {
            false
        }
    }

}