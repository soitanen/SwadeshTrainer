package com.swadesh.trainer.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Информация о релизе на GitHub. */
data class GitHubRelease(
    val tagName: String,
    val downloadUrl: String?,
    val body: String?
)

/** Проверяет наличие новой версии на GitHub Releases. */
class UpdateChecker(private val context: Context) {

    private val repoOwner = "soitanen"
    private val repoName = "SwadeshTrainer"

    /** Текущая версия приложения (versionName). */
    fun currentVersionName(): String {
        return try {
            val pi: PackageInfo = context.packageManager.getPackageInfo(
                context.packageName, 0
            )
            pi.versionName ?: "0.0"
        } catch (e: PackageManager.NameNotFoundException) {
            "0.0"
        }
    }

    /** Текущий versionCode. */
    fun currentVersionCode(): Int {
        return try {
            val pi: PackageInfo = context.packageManager.getPackageInfo(
                context.packageName, 0
            )
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                pi.longVersionCode.toInt()
            } else {
                pi.versionCode
            }
        } catch (e: PackageManager.NameNotFoundException) {
            0
        }
    }

    /**
     * Проверяет GitHub API на наличие более новой версии.
     * Возвращает информацию о релизе, если версия новее текущей, иначе null.
     * Выполнять в фоновом потоке (сеть).
     */
    fun checkForUpdate(): GitHubRelease? {
        val apiUrl = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
        val url = URL(apiUrl)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "SwadeshTrainer")
        connection.connectTimeout = 10000
        connection.readTimeout = 10000

        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                val reader = BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                val response = reader.readText()
                reader.close()
                parseRelease(response)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseRelease(json: String): GitHubRelease? {
        // Простой парсинг без kotlinx-serialization для минимальной зависимости
        val tagName = extractJsonField(json, "tag_name") ?: return null
        val body = extractJsonField(json, "body")

        // Извлекаем URL первого ассета (APK)
        val downloadUrl = extractAssetDownloadUrl(json)

        // Сравниваем версии
        val current = currentVersionName()
        val remote = tagName.removePrefix("v")
        if (!isNewer(remote, current)) {
            return null
        }

        return GitHubRelease(tagName = tagName, downloadUrl = downloadUrl, body = body)
    }

    /** Извлекает значение строкового поля из JSON (простой поиск). */
    private fun extractJsonField(json: String, field: String): String? {
        val pattern = "\"$field\"\\s*:\\s*\"([^\"]*)\""
        val regex = java.util.regex.Pattern.compile(pattern)
        val matcher = regex.matcher(json)
        return if (matcher.find()) matcher.group(1) else null
    }

    /** Извлекает browser_download_url первого ассета из JSON релиза. */
    private fun extractAssetDownloadUrl(json: String): String? {
        // Ищем первый "browser_download_url" после массива assets
        val assetsIdx = json.indexOf("\"assets\"")
        if (assetsIdx < 0) return null
        val assetsSection = json.substring(assetsIdx)
        val pattern = "\"browser_download_url\"\\s*:\\s*\"([^\"]+)\""
        val regex = java.util.regex.Pattern.compile(pattern)
        val matcher = regex.matcher(assetsSection)
        return if (matcher.find()) matcher.group(1) else null
    }

    /**
     * Сравнивает две версии формата X.Y.Z.
     * Возвращает true, если remote новее current.
     */
    private fun isNewer(remote: String, current: String): Boolean {
        val remoteParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val currentParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = if (i < remoteParts.size) remoteParts[i] else 0
            val c = if (i < currentParts.size) currentParts[i] else 0
            if (r != c) return r > c
        }
        return false
    }
}
