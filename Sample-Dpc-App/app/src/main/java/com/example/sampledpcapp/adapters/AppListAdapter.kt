package com.example.sampledpcapp.adapters

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.sampledpcapp.databinding.ItemAppBinding
import com.example.sampledpcapp.models.AppInfo

class AppListAdapter(
    private val context: Context,
    private val onAppClick: ((AppInfo) -> Unit)? = null
) : ListAdapter<AppInfo, AppListAdapter.AppViewHolder>(AppDiffCallback()) {
    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): AppViewHolder {
        return AppViewHolder(
            ItemAppBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
        )
    }

    override fun onBindViewHolder(
        holder: AppViewHolder,
        position: Int
    ) {
        holder.bind(getItem(position))
    }

    inner class AppViewHolder(val binding: ItemAppBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(appInfo: AppInfo) {
            binding.apply {
                appIcon.setImageDrawable(appInfo.icon)
                appName.text = appInfo.name
                appPackage.text = appInfo.packageName

                root.setOnClickListener {
                    if (onAppClick != null) {
                        onAppClick.invoke(appInfo)
                    } else {
                        launchApp(appInfo)
                    }
                }
            }
        }

        private fun launchApp(appInfo: AppInfo) {
            /*try {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(appInfo.packageName)
                launchIntent?.let {
                    context.startActivity(it)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }*/


            val launchIntent: Intent? =
                context.packageManager.getLaunchIntentForPackage(
                    appInfo.packageName
                )
            if (launchIntent != null) {
                // These magic flags are found in the source code of the default Android launcher
                // These flags preserve the app activity stack (otherwise a launch activity appears at the top which is not correct)
                launchIntent.setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                )
                context.startActivity(launchIntent)
            }
        }
    }

    private class AppDiffCallback : DiffUtil.ItemCallback<AppInfo>() {
        override fun areItemsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem.packageName == newItem.packageName
        }

        override fun areContentsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem == newItem
        }
    }

}