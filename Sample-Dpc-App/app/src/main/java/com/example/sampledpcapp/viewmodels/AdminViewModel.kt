package com.example.sampledpcapp.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.sampledpcapp.base.BaseViewModel
import com.example.sampledpcapp.models.AppInfo
import com.example.sampledpcapp.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val appRepository: AppRepository
): BaseViewModel() {

    private val _allApps = MutableLiveData<List<AppInfo>>()
    val allApps: LiveData<List<AppInfo>> = _allApps
    fun loadAllApps() {
        launchWithLoading {
            appRepository.loadAllApps()
                .onStart {
                    _isLoading.postValue(true)
                }
                .collect {
                    _allApps.postValue(it)
                    _isLoading.postValue(false)
                }
        }
    }

    fun refreshApps() {
        launch {
            appRepository.refreshApps()
        }
    }

}