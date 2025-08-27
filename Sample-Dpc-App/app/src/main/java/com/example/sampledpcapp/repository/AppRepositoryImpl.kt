package com.example.sampledpcapp.repository

import com.example.sampledpcapp.downloader.ApkDownloader
import com.example.sampledpcapp.models.AppInfo
import com.example.sampledpcapp.models.AppInstallStatus
import com.example.sampledpcapp.models.AppInstallTask
import com.example.sampledpcapp.models.InstallState
import com.example.sampledpcapp.utils.AppInstallUtils
import com.example.sampledpcapp.utils.DeviceUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class AppRepositoryImpl @Inject constructor(
    private val deviceUtils: DeviceUtils,
    private val downloader: ApkDownloader,
    private val appInstallUtils: AppInstallUtils,
) : AppRepository {
    override suspend fun loadUserApps(): Flow<List<AppInfo>> {
        return deviceUtils.getUserApps()
    }


    override suspend fun loadAllApps(): Flow<List<AppInfo>> {
        return deviceUtils.getInstalledAppsFlow()
    }

    override suspend fun refreshApps() {
        loadUserApps()
        loadAllApps()
    }

    override fun isDeviceOwner()= deviceUtils.isDeviceOwner()

    private val activeTasks = mutableMapOf<String, AppInstallTask>()
    private val taskStatus = mutableMapOf<String, AppInstallStatus>()

    private val uninstallStatus = mutableMapOf<String, InstallState>()

    override suspend fun installApp(task: AppInstallTask): Flow<AppInstallStatus> = channelFlow {
        activeTasks[task.packageName] = task
        updateStatus(task.packageName, InstallState.Loading, 0)

        trySend(getStatus(task.packageName))

        appInstallUtils.installApp(task) { progress ->
            updateStatus(task.packageName, InstallState.Progress(task.packageName, progress), progress)

            trySend(getStatus(task.packageName))

        }.also { result ->
            updateStatus(task.packageName, result, if (result is InstallState.Success) 100 else 0)
            trySend(getStatus(task.packageName))
        }

        activeTasks.remove(task.packageName)
    }

    override suspend fun unInstallApp(packageName: String): Flow<InstallState> = flow {
        uninstallStatus[packageName] = InstallState.InProgress
        emit(InstallState.InProgress)
        try {
            // Call the uninstall method from AppInstallUtils
            val result = appInstallUtils.uninstallApp(packageName)

            // Update status and emit result
            uninstallStatus[packageName] = result
            emit(result)

        } catch (e: Exception) {
            val errorState = InstallState.Error("Uninstallation failed: ${e.message}")
            uninstallStatus[packageName] = errorState
            emit(errorState)
        }
    }

    fun getAppStatus(packageName: String): AppInstallStatus {
        return taskStatus[packageName] ?: AppInstallStatus(
            packageName = packageName,
            state = InstallState.Idle
        )
    }

    fun getAllStatus(): List<AppInstallStatus> {
        return taskStatus.values.toList()
    }

    fun clearStatus(packageName: String) {
        taskStatus.remove(packageName)
    }

    private fun updateStatus(packageName: String, state: InstallState, progress: Int) {
        val errorMessage = if (state is InstallState.Error) state.message else null
        taskStatus[packageName] = AppInstallStatus(
            packageName = packageName,
            state = state,
            progress = progress,
            errorMessage = errorMessage
        )
    }

    private fun getStatus(packageName: String): AppInstallStatus {
        return taskStatus[packageName] ?: AppInstallStatus(
            packageName = packageName,
            state = InstallState.Idle
        )
    }

}