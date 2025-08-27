package com.example.sampledpcapp.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.sampledpcapp.base.BaseViewModel
import com.example.sampledpcapp.models.AppInfo
import com.example.sampledpcapp.models.AppInstallStatus
import com.example.sampledpcapp.models.AppInstallTask
import com.example.sampledpcapp.models.InstallState
import com.example.sampledpcapp.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LauncherViewModel @Inject constructor(
    private val appRepository: AppRepository
) : BaseViewModel() {
    private val _userApps = MutableLiveData<List<AppInfo>>()
    val userApps: LiveData<List<AppInfo>> = _userApps

    fun loadUserApps() {
        viewModelScope.launch {
            appRepository.loadUserApps()
                .onStart { _isLoading.postValue(true) }
                .collect {
                    _userApps.postValue(it)
                    _isLoading.postValue(false)
                }
        }
    }

    fun refreshApps() {
        launch {
            appRepository.refreshApps()
        }
    }

    fun isDeviceOwner(): Boolean{
        return appRepository.isDeviceOwner()
    }

    private val _installationState = MutableStateFlow<Map<String, AppInstallStatus>>(emptyMap())
    val installationState: StateFlow<Map<String, AppInstallStatus>> = _installationState.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()
    private val jobs = mutableMapOf<String, Job>()

    fun installApp(packageName: String, apkUrl: String, dependencies: List<String> = emptyList()) {
        if (jobs.containsKey(packageName)) return

        val task = AppInstallTask(
            packageName = packageName,
            apkUrl = apkUrl,
            dependencies = dependencies
        )

        val job = viewModelScope.launch {
            _isProcessing.value = true
            appRepository.installApp(task).collect { status ->
                updateState(status)
            }
            _isProcessing.value = false
            jobs.remove(packageName)
        }

        jobs[packageName] = job
    }



    private fun updateState(status: AppInstallStatus) {
        val currentState = _installationState.value.toMutableMap()
        currentState[status.packageName] = status
        _installationState.value = currentState
    }

    override fun onCleared() {
        super.onCleared()
        jobs.values.forEach { it.cancel() }
    }

    // New uninstallation state
    private val _uninstallState = MutableStateFlow<Map<String, InstallState>>(emptyMap())
    val uninstallState: StateFlow<Map<String, InstallState>> = _uninstallState.asStateFlow()

    fun uninstallApp(packageName: String) {
        if (jobs.containsKey("uninstall_$packageName")) return

        val job = viewModelScope.launch {
            _isProcessing.value = true

            appRepository.unInstallApp(packageName).collect { state ->
                updateUninstallState(packageName, state)

                when (state) {
                    is InstallState.Success, is InstallState.Error -> {
                        _isProcessing.value = false
                        jobs.remove("uninstall_$packageName")
                    }
                    else -> {
                        // Still in progress
                    }
                }
            }
        }

        jobs["uninstall_$packageName"] = job
    }

    /**
     * Update uninstallation state
     */
    private fun updateUninstallState(packageName: String, state: InstallState) {
        val currentState = _uninstallState.value.toMutableMap()
        currentState[packageName] = state
        _uninstallState.value = currentState
    }


}