package com.example.sampledpcapp.models

data class AppInstallStatus(
    val packageName: String,
    val state: InstallState,
    val progress: Int = 0,
    val errorMessage: String? = null
)

sealed class InstallState {
    data object Idle : InstallState()
    data object Loading : InstallState()
    data class Success(val packageName: String) : InstallState()
    data class Error(val message: String, val retryable: Boolean = true) : InstallState()
    data class Progress(val packageName: String, val progress: Int) : InstallState()
    data object NoInternet : InstallState()

    data object InProgress : InstallState()
}
