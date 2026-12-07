package com.swadesh.trainer.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Результат скачивания APK. */
sealed class DownloadResult {
    data class Success(val file: File) : DownloadResult()
    data class Failure(val message: String) : DownloadResult()
}

/** Скачивает APK-файл по URL в внешний кэш приложения. */
class ApkDownloader(private val context: Context) {

    private val downloadDir: File by lazy {
        val d = context.getExternalCacheDir()?.let { File(it, "apk") }
            ?: File(context.cacheDir, "apk")
        d.mkdirs()
        d
    }

    /**
     * Скачивает APK по [url] и возвращает File с результатом.
     * Выполнять в фоновом потоке (сеть + диск).
     */
    fun download(url: String): DownloadResult {
        downloadDir.mkdirs()
        val apkFile = File(downloadDir, "SwadeshTrainer-update.apk")
        // Удаляем старый файл, если есть
        apkFile.delete()

        var connection: HttpURLConnection? = null
        var input: InputStream? = null
        var output: java.io.FileOutputStream? = null

        return try {
            val urlObj = URL(url)
            connection = urlObj.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 30000

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                DownloadResult.Failure("Ошибка сервера: ${connection.responseCode}")
            } else {
                input = connection.inputStream
                output = java.io.FileOutputStream(apkFile)
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
                output.flush()
                DownloadResult.Success(apkFile)
            }
        } catch (e: Exception) {
            DownloadResult.Failure(e.message ?: "Неизвестная ошибка загрузки")
        } finally {
            output?.close()
            input?.close()
            connection?.disconnect()
        }
    }

    /** Возвращает content:// URI для APK через FileProvider (для установки). */
    fun getInstallUri(file: File): android.net.Uri {
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "com.swadesh.trainer.fileprovider",
            file
        )
    }
}
