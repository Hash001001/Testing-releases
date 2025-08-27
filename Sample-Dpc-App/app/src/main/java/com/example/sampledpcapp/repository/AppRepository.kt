package com.example.sampledpcapp.repository

import com.example.sampledpcapp.models.AppInfo
import com.example.sampledpcapp.models.AppInstallStatus
import com.example.sampledpcapp.models.AppInstallTask
import com.example.sampledpcapp.models.InstallState
import kotlinx.coroutines.flow.Flow

interface AppRepository {
    //val userApps: LiveData<List<AppInfo>>
    //val allApps: LiveData<List<AppInfo>>

    suspend fun loadUserApps(): Flow<List<AppInfo>>
    suspend fun loadAllApps(): Flow<List<AppInfo>>
    suspend fun refreshApps()

    fun isDeviceOwner(): Boolean

    suspend fun installApp(task: AppInstallTask): Flow<AppInstallStatus>

    suspend fun unInstallApp(packageName: String): Flow<InstallState>

}