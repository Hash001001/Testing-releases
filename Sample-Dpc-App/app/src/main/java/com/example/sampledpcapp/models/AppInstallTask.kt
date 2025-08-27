package com.example.sampledpcapp.models

import java.util.UUID

data class AppInstallTask(
    val id: String = UUID.randomUUID().toString(),
    val packageName: String,
    val apkUrl: String,
    val versionCode: Long = 0,
    val targetVersionCode: Long = 0,
    val targetVersionName: String = "",
    val isDowngrade: Boolean = false,
    val dependencies: List<String> = emptyList(),
    val priority: Int = 0,
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val createdAt: Long = System.currentTimeMillis()
){
    fun canRetry(): Boolean = retryCount < maxRetries
    fun incrementRetry(): AppInstallTask = copy(retryCount = retryCount + 1)
}
