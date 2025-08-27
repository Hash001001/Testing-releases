package com.example.sampledpcapp.ui

import android.content.ComponentName
import android.content.Intent
import android.graphics.Point
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.recyclerview.widget.GridLayoutManager
import com.example.sampledpcapp.R
import com.example.sampledpcapp.adapters.AppListAdapter
import com.example.sampledpcapp.constants.AppLiteral
import com.example.sampledpcapp.databinding.ActivityAdminBinding
import com.example.sampledpcapp.utils.DeviceUtils
import com.example.sampledpcapp.utils.KioskUtils
import com.example.sampledpcapp.viewmodels.AdminViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AdminActivity: AppCompatActivity() {

    @Inject
    lateinit var deviceUtils: DeviceUtils

    val binding: ActivityAdminBinding by lazy {
        ActivityAdminBinding.inflate(layoutInflater)
    }

    private val viewModel: AdminViewModel by viewModels()
    private lateinit var appAdapter: AppListAdapter
    private lateinit var adminComponent: ComponentName

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        initializeComponents()
        setupRecyclerView()
        setupLogoutButton()
        observeData()
        viewModel.loadAllApps()
    }

    private fun setupRecyclerView() {
        appAdapter = AppListAdapter(this)

        val display = getWindowManager().getDefaultDisplay()
        val size = Point()
        display.getSize(size)

        val width = size.x
        val itemWidth = getResources().getDimensionPixelSize(R.dimen.app_list_item_size)

        val spanCount = (width * 1.0f / itemWidth).toInt()
        binding.recyclerView.apply {
            layoutManager = GridLayoutManager(this@AdminActivity, spanCount)
            adapter = appAdapter
        }
    }

    private fun setupLogoutButton() {
        binding.logoutButton.setOnClickListener {
            logout()
        }

        binding.exitButton.setOnClickListener {

            KioskUtils.disableKioskMode(this, deviceUtils.getAdminComponentName())

            val intentMessage = Intent()
            intentMessage.action = AppLiteral.ACTION_EXIT
            sendBroadcast(intentMessage.apply {
                setPackage(packageName)
            })

            deviceUtils.releaseUserRestrictions(this, UserManager.DISALLOW_SAFE_BOOT)

            //Adding one second delay to avoid race condition
            Handler(Looper.getMainLooper()).postDelayed({
                //openLauncherChoiceDialog()
                openLauncherChoiceDialogForExit()
            }, 1000)
        }

    }

    private fun observeData() {
        viewModel.allApps.observe(this) { apps ->
            appAdapter.submitList(apps)
            binding.emptyView.visibility = if (apps.isEmpty())
                View.VISIBLE else View.GONE

            // Update counters
            val systemApps = apps.filter { it.isSystemApp }
            val userApps = apps.filter { !it.isSystemApp }

            binding.systemAppsCount.text = "System Apps: ${systemApps.size}"
            binding.userAppsCount.text = "User Apps: ${userApps.size}"
            binding.totalAppsCount.text = "Total Apps: ${apps.size}"
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading)
                View.VISIBLE else View.GONE
        }

        viewModel.error.observe(this) { error ->
            if (error.isNotEmpty()) {
                // Handle error - show toast, snackbar, etc.
            }
        }

    }

    private fun initializeComponents() {
        adminComponent = ComponentName(this, getAdminReceiverClass())
    }

    private fun getAdminReceiverClass(): Class<*> {
        return try {
            Class.forName("com.example.sampledpcapp.AdminReceiver")
        } catch (e: ClassNotFoundException) {
            throw IllegalStateException("AdminReceiver class not found", e)
        }
    }

    private fun logout()
    {
        try {
            val intent = Intent(this, LauncherActivity::class.java)
            startActivity(intent)
            finish()
        } catch (e: ClassNotFoundException) {
            e.printStackTrace()
        }
    }

     private fun openLauncherChoiceDialog() {
         KioskUtils.disableKioskMode(this, adminComponent)
         finish()
    }

    fun openLauncherChoiceDialogForExit() {
        val intent = Intent(Intent.ACTION_MAIN)
        intent.addCategory(Intent.CATEGORY_HOME)
        intent.addCategory(Intent.CATEGORY_DEFAULT)
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        startActivity(
            Intent.createChooser(
                intent,
                getString(R.string.select_system_launcher, getString(R.string.white_app_name))
            )
        )
    }

}