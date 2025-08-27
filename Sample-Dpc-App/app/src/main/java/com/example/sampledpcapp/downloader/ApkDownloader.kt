package com.example.sampledpcapp.downloader

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class ApkDownloader @Inject constructor(
    private val context: Context
) {
    private val TAG = "ApkDownloader"
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun downloadApk(
        url: String,
        onProgress: ((Int) -> Unit)? = null
    ): File? {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext null
                    }

                    response.body?.let { body ->
                        val contentLength = body.contentLength()
                        val file = File(context.getExternalFilesDir(null), getFileName(url))

                        file.outputStream().use { output ->
                            val input = body.byteStream()
                            val buffer = ByteArray(8192)
                            var bytesRead: Int
                            var totalBytesRead = 0L

                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                totalBytesRead += bytesRead

                                // Calculate and report progress
                                if (contentLength > 0) {
                                    val progress = ((totalBytesRead * 100) / contentLength).toInt()
                                    onProgress?.invoke(progress)
                                }
                            }
                        }

                        return@withContext file
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "downloadApk: apk downlaod failed ->${e.message}", )
                null
            }
        }
    }

    private fun getFileName(strUrl: String): String {
        val slashIndex = strUrl.lastIndexOf("/")
        return if (slashIndex >= 0) strUrl.substring(slashIndex + 1) else strUrl
    }

    fun cleanupApkFile(url: String) {
        val file = File(context.getExternalFilesDir(null), getFileName(url))
        if (file.exists()) {
            file.delete()
        }
    }

}