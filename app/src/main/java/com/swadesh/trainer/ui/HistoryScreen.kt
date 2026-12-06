package com.swadesh.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.swadesh.trainer.data.SessionRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Экран истории завершённых занятий. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: AppViewModel) {
    BackHandler { vm.backToLanguages() }
    var askClear by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("История занятий") },
                navigationIcon = {
                    IconButton(onClick = { vm.backToLanguages() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (vm.history.isNotEmpty()) {
                        TextButton(onClick = { askClear = true }) { Text("Очистить") }
                    }
                },
            )
        },
    ) { padding ->
        if (vm.history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Занятий пока нет",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(vm.history, key = { it.finishedAt }) { record ->
                    SessionCard(record, vm)
                }
            }
        }
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("Очистить историю?") },
            text = { Text("Все сохранённые занятия будут удалены. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    askClear = false
                    vm.clearHistory()
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { askClear = false }) { Text("Отмена") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionCard(record: SessionRecord, vm: AppViewModel) {
    var expanded by remember { mutableStateOf(false) }
    val l1 = vm.languageByCode(record.lang1Code)?.native ?: record.lang1Code
    val l2 = vm.languageByCode(record.lang2Code)?.native ?: record.lang2Code
    val date = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("ru")).format(Date(record.finishedAt))
    val pct = if (record.total == 0) 0 else (record.correct * 100.0 / record.total).roundToInt()

    Card(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(date, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                "$l1 ↔ $l2 · " + when (record.mode) {
                    "numerals" -> "числительные"
                    "phrases" -> "разговорник" +
                        (record.topicName?.let { " · $it" } ?: "")
                    "sentences" -> "фразы" +
                        (record.topicName?.let { " · $it" } ?: "")
                    else -> when {
                        record.full -> "полный список"
                        record.extended -> "расширенный список"
                        else -> "базовый список"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${record.correct} из ${record.total} · $pct%",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (record.mistakes.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    if (expanded) "Ошибки (${record.mistakes.size}):"
                    else "Ошибок: ${record.mistakes.size} · нажмите, чтобы раскрыть",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (expanded) {
                    Spacer(Modifier.height(6.dp))
                    record.mistakes.forEach { mistake ->
                        Text(
                            "${mistake.prompt} → ${mistake.correct}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Вы ответили: ${mistake.given} · ${mistake.direction}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}
