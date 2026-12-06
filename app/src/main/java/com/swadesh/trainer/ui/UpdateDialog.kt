package com.swadesh.trainer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.swadesh.trainer.data.GitHubRelease

/**
 * Диалог предложения обновления.
 * [onInstall] — вызвать при согласии пользователя (скачать или установить).
 * [onDismiss] — закрыть без установки.
 * [isDownloading] — идёт ли сейчас загрузка.
 * [isReadyToInstall] — файл уже загружен, кнопка будет "Установить".
 * [downloadProgress] — прогресс загрузки (0..1).
 * [onCancelDownload] — отменить загрузку.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateDialog(
    release: GitHubRelease,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    isDownloading: Boolean = false,
    downloadProgress: Float = 0f,
    onCancelDownload: (() -> Unit)? = null,
    isReadyToInstall: Boolean = false
) {
    val title = if (isDownloading) {
        "Загрузка обновления…"
    } else if (isReadyToInstall) {
        "Версия ${release.tagName} загружена"
    } else {
        "Доступна версия ${release.tagName}"
    }

    val text = if (isDownloading) {
        "Скачивание APK… ${(downloadProgress * 100).toInt()}%"
    } else if (isReadyToInstall) {
        "APK-файл скачан. Нажмите «Установить», чтобы обновить приложение."
    } else {
        release.body ?: "Новая версия приложения доступна для скачивания."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            if (isDownloading) {
                TextButton(onClick = { onCancelDownload?.invoke() }) {
                    Text("Отмена")
                }
            } else {
                TextButton(onClick = onInstall) {
                    Text(if (isReadyToInstall) "Установить" else "Скачать")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Позже")
            }
        },
    )
}

/**
 * Простой инфо-диалог о недоступности обновлений.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoUpdateDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Обновления", style = MaterialTheme.typography.titleMedium) },
        text = { Text("У вас уже установлена последняя версия приложения.") },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("ОК") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}

/**
 * Диалог ошибки при проверке обновлений.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ошибка", style = MaterialTheme.typography.titleMedium) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("ОК") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}
