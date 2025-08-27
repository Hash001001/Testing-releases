package com.example.sampledpcapp.models

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val name: String,
    val icon: Drawable?,
    val isSystemApp: Boolean = false,
    val versionName: String = "",
    val versionCode: Long = 0L
)