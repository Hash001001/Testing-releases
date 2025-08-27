package com.example.sampledpcapp.models

data class VersionInfo(
    val versionName: String,
    val versionCode: Long
)
data class AppUpdateCheck(
    val packageName: String,
    val currentVersion: VersionInfo?,
    val availableVersion: VersionInfo,
    val apkUrl: String,
    val isUpdateAvailable: Boolean,
    val isDowngrade: Boolean
)