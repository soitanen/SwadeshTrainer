package com.swadesh.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Экран теста: слово-задание и варианты перевода. После выбора сразу видно,
 * правильно ли; затем — автоматически (быстрее по «Дальше») — следующий вопрос.
 * Системная «Назад» и кнопка «Завершить» прерывают занятие с подтверждением.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(vm: AppViewModel) {
    val engine = vm.engine ?: return
    val question = engine.question ?: return
    val answered = engine.answeredIndex
    var askFinish by remember { mutableStateOf(false) }
    BackHandler { askFinish = true }

    // Автопереход к следующему вопросу: после правильного ответа быстрее,
    // после ошибки — подольше, чтобы успеть прочитать подсказку. Если нажать
    // «Дальше» раньше, эффект отменится вместе с задержкой.
    LaunchedEffect(question.number, answered) {
        if (answered != null) {
            delay(if (answered == question.correctIndex) 900L else 3200L)
            vm.nextQuestion()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Слово № ${question.number}") },
                actions = {
                    TextButton(onClick = { askFinish = true }) { Text("Завершить") }
                },
            )
        },
    ) { padding ->
        // Счётчики как в ранних версиях: сколько вопросов задано и сколько верных.
        // Текущий показанный, но ещё не отвечённый вопрос тоже считается заданным.
        val asked = engine.total + if (answered == null) 1 else 0
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Верно: ${engine.correct} · Вопросов: $asked",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${question.from.native} → ${question.to.native}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                "Выберите перевод на ${question.to.native}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                question.prompt,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            // 6 или 8 вариантов (режим слов) — сетка в два столбика, как раньше;
            // 3–4 варианта (числительные, разговорник) — один столбик.
            val columns = if (question.options.size >= 6) 2 else 1
            question.options.indices.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { index ->
                        OptionCell(
                            index = index,
                            option = question.options[index],
                            answered = answered,
                            correctIndex = question.correctIndex,
                            onAnswer = vm::answer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (answered != null) {
                Spacer(Modifier.height(8.dp))
                if (answered == question.correctIndex) {
                    Text(
                        "Правильно!",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        "Правильный ответ: ${question.options[question.correctIndex]}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Вы выбрали «${question.options[answered]}» — " +
                            "это «${question.optionMeanings[answered]}»",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { vm.nextQuestion() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Дальше", style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (askFinish) {
        AlertDialog(
            onDismissRequest = { askFinish = false },
            title = { Text("Закончить занятие?") },
            text = {
                Text(
                    if (engine.total == 0) {
                        "Вы ещё не ответили ни на одно слово. " +
                            "Занятие будет прервано без сохранения статистики."
                    } else {
                        "Отвечено слов: ${engine.total}. " +
                            "Занятие завершится и будет показана статистика."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askFinish = false
                    vm.finishSession()
                }) { Text("Закончить") }
            },
            dismissButton = {
                TextButton(onClick = { askFinish = false }) { Text("Продолжить") }
            },
        )
    }
}

/** Кнопка варианта ответа: подсветка после выбора (верно/ошибка), блокировка повтора. */
@Composable
private fun OptionCell(
    index: Int,
    option: String,
    answered: Int?,
    correctIndex: Int,
    onAnswer: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCorrect = answered != null && index == correctIndex
    val isChosenWrong = answered == index && index != correctIndex
    OutlinedButton(
        onClick = { if (answered == null) onAnswer(index) },
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = when {
                isCorrect -> MaterialTheme.colorScheme.primaryContainer
                isChosenWrong -> MaterialTheme.colorScheme.errorContainer
                else -> Color.Transparent
            },
            contentColor = when {
                isCorrect -> MaterialTheme.colorScheme.onPrimaryContainer
                isChosenWrong -> MaterialTheme.colorScheme.onErrorContainer
                else -> MaterialTheme.colorScheme.onSurface
            },
        ),
    ) {
        Text(option, textAlign = TextAlign.Center)
    }
}
