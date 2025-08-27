package com.example.sampledpcapp.ui

import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.Window
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.sampledpcapp.adapters.AppListAdapter
import com.example.sampledpcapp.utils.DeviceUtils
import com.example.sampledpcapp.utils.KioskUtils
import com.example.sampledpcapp.AdminReceiver
import com.example.sampledpcapp.R
import com.example.sampledpcapp.constants.AppLiteral
import com.example.sampledpcapp.databinding.ActivityLauncherBinding
import com.example.sampledpcapp.databinding.DialogEnterPasswordBinding
import com.example.sampledpcapp.models.AppInstallStatus
import com.example.sampledpcapp.models.InstallState
import com.example.sampledpcapp.viewmodels.LauncherViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LauncherActivity : AppCompatActivity() {

    private val TAG = "LauncherActivity"
    val binding: ActivityLauncherBinding by lazy {
        ActivityLauncherBinding.inflate(layoutInflater)
    }
    val launcherViewModel: LauncherViewModel by viewModels()
    private lateinit var appAdapter: AppListAdapter
    private var enterPasswordDialog: Dialog? = null
    private lateinit var adminComponent: ComponentName

    @Inject
    lateinit var deviseUtils: DeviceUtils

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_PACKAGE_ADDED -> {
                    val packageName = intent.data?.schemeSpecificPart
                    packageName?.let {
                        Log.e(TAG, "onReceive: installed Package Name -> ${it}")
                        launcherViewModel._isLoading.postValue(false)
                    }
                }

                Intent.ACTION_PACKAGE_REMOVED -> {
                    val packageName = intent.data?.schemeSpecificPart
                    packageName?.let {
                        Log.e(TAG, "onReceive: Package removed Name -> ${it}")
                        launcherViewModel._isLoading.postValue(false)
                    }
                }

                AppLiteral.ACTION_EXIT -> {
                    finishAffinity()
                }

            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        deviseUtils.lockSafeBoot()
        deviseUtils.setDefaultLauncher()
        initializeComponents()
        setupRecyclerView()
        setupKioskMode()
        observeData()

        // Handle back button in kiosk mode
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Block back button in kiosk mode
                /*if (!KioskUtils.isKioskModeActive(this@LauncherActivity)) {
                    finish()
                }*/
            }
        })

        launcherViewModel.loadUserApps()
        clickListener()
    }

    private fun initializeComponents() {
        adminComponent = ComponentName(this, AdminReceiver::class.java)
    }

    private fun setupKioskMode() {
        // Enable kiosk mode if device owner
        if (launcherViewModel.isDeviceOwner()) {
            Log.e(TAG, "setupKioskMode: Device owner")
            enableKioskMode()
        } else {
            Log.e(TAG, "setupKioskMode: Not device owner app")
        }
    }

    private fun enableKioskMode() {
        KioskUtils.enableKioskMode(this, adminComponent)
        // Update status
    }

    private fun setupRecyclerView() {
        val display = getWindowManager().getDefaultDisplay()
        val size = Point()
        display.getSize(size)

        val width = size.x
        val itemWidth = getResources().getDimensionPixelSize(R.dimen.app_list_item_size)

        val spanCount = (width * 1.0f / itemWidth).toInt()
        appAdapter = AppListAdapter(this)
        binding.recyclerView.apply {
            layoutManager = GridLayoutManager(this@LauncherActivity, spanCount)
            adapter = appAdapter
        }
    }

    private fun observeData() {

        lifecycleScope.launchWhenStarted {
            launcherViewModel.uninstallState.collect { states ->
                updateUninstallUI(states)
            }
        }

        lifecycleScope.launchWhenStarted {
            launcherViewModel.installationState.collect { states ->
                updateUI(states)
            }
        }

        lifecycleScope.launchWhenStarted {
            launcherViewModel.isProcessing.collect { isProcessing ->
                if (isProcessing) {
                    //binding.progressBar.visibility = View.VISIBLE
                } else {
                    //binding.progressBar.visibility= View.GONE
                }
            }
        }

        launcherViewModel.userApps.observe(this) { apps ->
            appAdapter.submitList(apps)
            binding.emptyView.visibility = if (apps.isEmpty())
                View.VISIBLE else View.GONE
        }

        launcherViewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading)
                View.VISIBLE else View.GONE
        }

        launcherViewModel.error.observe(this) { error ->
            if (error.isNotEmpty()) {
                // Handle error - show toast, snackbar, etc.
            }
        }
    }

    private fun openAdminScreen() {
        try {
            val intent = Intent(this, AdminActivity::class.java)
            startActivity(intent)
            finish()
        } catch (e: ClassNotFoundException) {
            e.printStackTrace()
        }
    }

    private fun updateUninstallUI(states: Map<String, InstallState>) {
        // Update the progress text
        // Update the progress text
        val latestStatus = states.values.lastOrNull()
        latestStatus?.let { status ->
            binding.tvProgrss.text = when (status) {
                is InstallState.Success -> "UnInstalled successfully"
                is InstallState.NoInternet -> "No internet connection"
                is InstallState.InProgress -> "Uninstallation InProgress"
                else -> "Ready to install"
            }
        }
        // Update RecyclerView when app is successfully installed
        if (latestStatus is InstallState.Success) {
            //Here After downloading the apk we are waiting for apk installation
            //showing progressBar and remove the textView of downloading progress
            launcherViewModel._isLoading.postValue(true)
            binding.tvProgrss.visibility = View.GONE
        }
    }

    private fun updateUI(states: Map<String, AppInstallStatus>) {
        Log.e(TAG, "updateUI: states value -> ${states.values}")

        // Update the progress text
        val latestStatus = states.values.lastOrNull()
        latestStatus?.let { status ->
            binding.tvProgrss.text = when (status.state) {
                is InstallState.Loading -> "Downloading..."
                is InstallState.Progress -> "Downloading: ${latestStatus.packageName} ${status.progress}%"
                is InstallState.Success -> "Download successfully"
                is InstallState.Error -> "Error: ${status.errorMessage}"
                is InstallState.NoInternet -> "No internet connection"
                else -> "Ready to install"
            }
            // Update RecyclerView when app is successfully installed
            if (status.state is InstallState.Success) {
                //Here After downloading the apk we are waiting for apk installation
                //showing progressBar and remove the textView of downloading progress
                launcherViewModel._isLoading.postValue(true)
                binding.tvProgrss.visibility = View.GONE
            }
        }
    }

    private fun clickListener() {

        binding.uninstallApk.setOnClickListener {
            val packageName = "com.whatsapp"
            launcherViewModel.uninstallApp(packageName)
        }

        binding.downloadApk.setOnClickListener {
            val whatsAppurl =
                "https://mdm.securetech-consultancy.com/files/whatsapp-messenger-2-25-22-78.apk"
            launcherViewModel.installApp(
                packageName = "com.whatsapp",
                apkUrl = whatsAppurl
            )
        }

        binding.btnAdmin.setOnLongClickListener {
            createAndShowEnterPasswordDialog()
            return@setOnLongClickListener false
        }

        binding.settingButton.setOnClickListener {
            //openAdminScreen()
            createAndShowEnterPasswordDialog()
        }

        binding.exitKioskMode.setOnClickListener {
            KioskUtils.disableKioskMode(this, adminComponent)

            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }

            val chooser = Intent.createChooser(
                intent,
                getString(R.string.select_system_launcher, getString(R.string.white_app_name))
            )
            startActivity(chooser)
        }

    }

    private fun registerReceiver() {
        //register the receiver to listen the package installed, remove, replaced
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(AppLiteral.ACTION_EXIT)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(packageChangeReceiver, filter)
        }
    }

    private fun unRegisterReceiver() {
        unregisterReceiver(packageChangeReceiver)
    }

    override fun onResume() {
        super.onResume()
        deviseUtils.setDefaultLauncher()
        registerReceiver()
    }

    override fun onDestroy() {
        super.onDestroy()
        unRegisterReceiver()
    }

    private fun createAndShowEnterPasswordDialog() {
        // Safely dismiss previous dialog if showing
        enterPasswordDialog?.dismiss()

        // Inflate a fresh binding each time
        val binding = DialogEnterPasswordBinding.inflate(layoutInflater)
        enterPasswordDialog = Dialog(this)

        enterPasswordDialog?.apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCancelable(false)
            setContentView(binding.root)
        }
        binding.btnContinue.setOnClickListener {
            checkAdministratorPassword(binding)
        }
        try {
            enterPasswordDialog?.show()
        } catch (e: Exception) {
            // WindowManager$BadTokenException safeguard
            binding.tvErrorPassword.visibility = View.VISIBLE
            binding.tvEnterAdminPassword.visibility = View.GONE
        }
    }

    fun checkAdministratorPassword(dialogBinding: DialogEnterPasswordBinding) {
        val enteredPassword = dialogBinding.password.text.toString()
        if (enteredPassword == "123456") {
            // ✅ Password correct
            enterPasswordDialog?.dismiss()
            openAdminScreen()
        } else {
            // Wrong password
            dialogBinding.tvErrorPassword.visibility = View.VISIBLE
            dialogBinding.tvEnterAdminPassword.visibility = View.GONE
        }
    }

    fun closeEnterPasswordDialog(view: View?) {
        enterPasswordDialog?.dismiss()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && KioskUtils.isKioskModeActive(this)) {
            // Re-hide system UI
            KioskUtils.enableKioskMode(this, adminComponent)
        }
    }

    // Prevent user from pulling down notification panel
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (KioskUtils.isKioskModeActive(this)) {
            // Block swipe down gestures at the top of screen
            ev?.let { event ->
                if (event.action == MotionEvent.ACTION_DOWN && event.y < 100) {
                    return true // Consume the event
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}