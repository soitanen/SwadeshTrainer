package com.swadesh.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.swadesh.trainer.logic.SessionResult
import kotlin.math.roundToInt

/** Экран статистики после завершения занятия. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(vm: AppViewModel) {
    val result = vm.lastResult ?: return
    BackHandler { vm.backToLanguages() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Занятие завершено") }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                "${result.percent()}%",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${result.correct} из ${result.total} правильных ответов",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(24.dp))

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("По направлениям", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    DirectionLine(result, from1to2 = true)
                    Spacer(Modifier.height(4.dp))
                    DirectionLine(result, from1to2 = false)
                }
            }

            if (result.mistakes.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Ошибки · ${result.mistakes.size}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        result.mistakes.forEach { mistake ->
                            Text(
                                "${mistake.prompt} → ${mistake.correct}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "Вы ответили: ${mistake.given}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { vm.startSession() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Ещё занятие", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.backToLanguages() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Выбрать другую пару")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Строка разреза по направлению: язык → язык · верных N%. */
@Composable
private fun DirectionLine(result: SessionResult, from1to2: Boolean) {
    val (total, correct) = if (from1to2) {
        result.total12 to result.correct12
    } else {
        result.total21 to result.correct21
    }
    val pct = if (total == 0) 0 else (correct * 100.0 / total).roundToInt()
    val langs = if (from1to2) {
        "${result.lang1.native} → ${result.lang2.native}"
    } else {
        "${result.lang2.native} → ${result.lang1.native}"
    }
    Text(
        "$langs · верных $pct%",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
