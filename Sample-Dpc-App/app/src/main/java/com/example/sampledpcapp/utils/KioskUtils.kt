package com.example.sampledpcapp.utils

import android.app.Activity
import android.app.LauncherActivity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Toast

object KioskUtils {
    private const val TAG = "KioskUtils"
    fun enableKioskMode(activity: Activity, adminComponent: ComponentName) {
        val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager


        if (dpm.isDeviceOwnerApp(activity.packageName)) {
            try {
                // Set lock task packages
                val packages = arrayOf(activity.packageName, "com.twitter.android.lite", "com.android.settings")
                dpm.setLockTaskPackages(adminComponent, packages)

                // Start lock task mode
                if (dpm.isLockTaskPermitted(activity.packageName)) {
                    activity.startLockTask()
                    Log.d(TAG, "Kiosk mode enabled successfully")
                }
                // Hide system UI
                //hideSystemUI(activity)

            } catch (e: Exception) {
                Log.e(TAG, "Failed to enable kiosk mode", e)
            }
        } else {
            Log.w(TAG, "App is not device owner, cannot enable kiosk mode")
        }
    }

    fun disableKioskMode(activity: Activity, adminComponent: ComponentName) {
        val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        if (dpm.isDeviceOwnerApp(activity.packageName)) {
            try {
                // Stop lock task mode
                activity.stopLockTask()

                // Clear lock task packages
                dpm.setLockTaskPackages(adminComponent, arrayOf())

                // Show system UI
                showSystemUI(activity)

                Log.d(TAG, "Kiosk mode disabled successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to disable kiosk mode", e)
            }
        }else{
            Toast.makeText(activity, "Not a device owner", Toast.LENGTH_SHORT).show()
        }
    }

    fun isKioskModeActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return dpm.isDeviceOwnerApp(context.packageName) &&
                dpm.isLockTaskPermitted(context.packageName)
    }

    private fun hideSystemUI(activity: Activity) {
        val window = activity.window
        //window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // For Android 11 (API level 30) and above
            val controller = window.insetsController
            /*controller?.let {
                it.hide(*//*WindowInsets.Type.statusBars() or*//* WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }*/
        } else {
            // For Android 10 and below
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    )
        }
    }

    private fun showSystemUI(activity: Activity) {
        val window = activity.window
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = window.insetsController
            controller?.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

}