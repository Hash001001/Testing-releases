package com.example.sampledpcapp.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log

class AppInstallReceiver: BroadcastReceiver() {
    private val TAG = "AppInstallReceiver"
    override fun onReceive(p0: Context?, intent: Intent?) {
        val status = intent?.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val packageName = intent?.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)

        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                Log.e(TAG, "onReceive: Installation succeeded for $packageName")
            }
            else -> {
                val message = intent?.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.e(TAG, "onReceive: Installation failed for $packageName: $message")
            }
        }
    }
}