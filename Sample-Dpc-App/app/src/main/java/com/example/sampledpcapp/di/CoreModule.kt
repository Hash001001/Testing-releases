package com.example.sampledpcapp.di

import android.content.Context
import android.content.pm.PackageManager
import com.example.sampledpcapp.downloader.ApkDownloader
import com.example.sampledpcapp.utils.AppInstallUtils
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CoreModule {

    @Provides
    @Singleton
    fun provideContext(@ApplicationContext context: Context): Context = context


    @Provides
    @Singleton
    fun providePackageManager(@ApplicationContext context: Context): PackageManager {
        return context.packageManager
    }

    @Provides
    @Singleton
    fun provideApkDownloader(context: Context): ApkDownloader {
        return ApkDownloader(context)
    }

    @Provides
    @Singleton
    fun provideAppInstallUtils(context: Context, apkDownloader: ApkDownloader): AppInstallUtils {
        return AppInstallUtils(context, apkDownloader)
    }
}