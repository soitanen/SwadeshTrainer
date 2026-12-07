package com.swadesh.trainer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.swadesh.trainer.data.Language
import com.swadesh.trainer.data.ListLevel
import com.swadesh.trainer.data.PairSetup
import com.swadesh.trainer.data.pluralRu
import com.swadesh.trainer.data.pluralRuPhrase
import com.swadesh.trainer.ui.AppViewModel.UpdateStatus

/** Экран выбора пары языков и настроек занятия. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageScreen(vm: AppViewModel) {
    var showNoUpdate by remember { mutableStateOf(false) }
    var showUpdateError by remember { mutableStateOf(false) }
    var updateErrorMsg by remember { mutableStateOf("") }

    // Авто-проверка обновлений при открытии экрана
    LaunchedEffect(Unit) {
        vm.checkForUpdate()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Text("Тренажёр Сводеша", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Учим базовую лексику по списку Сводеша",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        LanguageDropdown(
            label = "Язык 1",
            selected = vm.lang1,
            options = vm.languages.filter { it.code != vm.lang2?.code },
            onSelect = vm::selectLang1,
        )
        vm.lang1?.let { TtsToggle(vm, it) }
        Spacer(Modifier.height(12.dp))
        LanguageDropdown(
            label = "Язык 2",
            selected = vm.lang2,
            options = vm.languages.filter { it.code != vm.lang1?.code },
            onSelect = vm::selectLang2,
        )
        vm.lang2?.let { TtsToggle(vm, it) }
        Spacer(Modifier.height(20.dp))

        // Режим занятия: слова Сводеша / числительные / разговорник
        Text("Режим занятия", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        val modes = QuizMode.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, m ->
                SegmentedButton(
                    selected = vm.mode == m,
                    onClick = { vm.chooseMode(m) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                ) {
                    Text(
                        m.label,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        val pair = vm.modePreview
        when (vm.mode) {
            QuizMode.SWADESH -> {
                if (pair != null) {
                    ListLevelSwitcher(vm, pair)
                    Spacer(Modifier.height(12.dp))
                    PairInfoCard(pair)
                } else {
                    NoPairHint()
                }
            }
            QuizMode.NUMERALS -> {
                if (pair != null) {
                    NumeralInfoCard(pair)
                } else {
                    NoPairHint()
                }
            }
            QuizMode.PHRASES -> {
                TopicChips(vm)
                Spacer(Modifier.height(12.dp))
                if (pair != null) {
                    PhrasesInfoCard(vm, pair)
                } else {
                    NoPairHint()
                }
            }
            QuizMode.SENTENCES -> {
                CategoryChips(vm)
                Spacer(Modifier.height(12.dp))
                if (pair != null) {
                    SentencesInfoCard(vm, pair)
                } else {
                    NoPairHint()
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // Число вариантов ответа: в режиме «Числительные» всегда 4 — селектор скрыт
        if (vm.mode != QuizMode.NUMERALS) {
            Text("Вариантов ответа", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            val counts = vm.optionsChoices
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                counts.forEachIndexed { index, n ->
                    SegmentedButton(
                        selected = vm.currentOptions == n,
                        onClick = { vm.chooseOptionsForMode(n) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = counts.size),
                    ) {
                        Text(n.toString())
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        Button(
            onClick = { vm.startSession() },
            enabled = pair != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Начать занятие", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { vm.openHistory() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            val suffix = if (vm.history.isEmpty()) "" else " · ${vm.history.size}"
            Text("История занятий$suffix")
        }
        Spacer(Modifier.height(12.dp))
        val ctx = LocalContext.current
        OutlinedButton(
            onClick = { vm.checkForUpdate() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                when (vm.updateStatus) {
                    AppViewModel.UpdateStatus.CHECKING -> "Проверка…"
                    else -> ctx.getString(com.swadesh.trainer.R.string.update_check_button)
                },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(Modifier.height(32.dp))
    }

    // Диалоги обновлений
    when (vm.updateStatus) {
        AppViewModel.UpdateStatus.AVAILABLE -> {
            val release = vm.updateRelease ?: return
            UpdateDialog(
                release = release,
                onInstall = { vm.downloadUpdate() },
                onDismiss = { vm.resetUpdateState() },
            )
        }
        AppViewModel.UpdateStatus.DOWNLOADED -> {
            UpdateDialog(
                release = vm.updateRelease ?: return,
                onInstall = { vm.installUpdate() },
                onDismiss = { vm.resetUpdateState() },
                isDownloading = false,
                isReadyToInstall = true,
            )
        }
        AppViewModel.UpdateStatus.ERROR -> {
            UpdateErrorDialog(
                message = vm.updateError ?: "Неизвестная ошибка",
                onDismiss = { vm.resetUpdateState() },
            )
        }
        else -> Unit
    }
}

/** Переключатель уровня списка слов: базовый / расширенный / полный. */
@Composable
private fun ListLevelSwitcher(vm: AppViewModel, pair: PairSetup) {
    Text("Список слов", style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(8.dp))
    val levels = ListLevel.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        levels.forEachIndexed { index, level ->
            val available = pairIsAvailable(vm, pair, level)
            SegmentedButton(
                selected = vm.listLevel == level,
                onClick = { vm.chooseListLevel(level) },
                enabled = available,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = levels.size),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(level.label, style = MaterialTheme.typography.labelLarge)
                    val count = vm.pairFor(level)?.pool?.size ?: 0
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Уровень доступен, если у обоих языков пары есть нужная часть данных. */
private fun pairIsAvailable(vm: AppViewModel, pair: PairSetup, level: ListLevel): Boolean {
    val l1 = pair.lang1
    val l2 = pair.lang2
    return when (level) {
        ListLevel.BASE -> true
        ListLevel.EXTENDED -> l1.extended && l2.extended
        ListLevel.FULL -> l1.full && l2.full
    }
}

/** Карточка с информацией о том, какой список будет использован для пары. */
@Composable
private fun PairInfoCard(pair: PairSetup) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val n = pair.pool.size
            Text(
                "${pair.level.label} список · $n ${pluralRu(n)}",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            val note = when (pair.level) {
                ListLevel.BASE ->
                    "Классический список Сводеша (слова 1–207) с переводами, " +
                        "заполненными для обоих языков."
                ListLevel.EXTENDED ->
                    "Классический список и авторское расширение до 302 слов " +
                        "(у обоих языков есть расширение)."
                ListLevel.FULL ->
                    "Все слова таблицы: 302 слова Сводеша плюс частотный список " +
                        "(303–1121, по данным Национального корпуса русского языка)."
            }
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Подсказка, пока не выбраны оба языка. */
@Composable
private fun NoPairHint() {
    Text(
        "Выберите оба языка",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Карточка режима «Числительные». */
@Composable
private fun NumeralInfoCard(pair: PairSetup) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val n = pair.pool.size
            Text(
                "Числительные · $n ${pluralRu(n)}",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Любые числа от 0 до 1000, например 857. Варианты ответа — " +
                    "похожие числа (±1, ±10, ±100 и перестановка цифр). " +
                    "В этом режиме всегда 4 варианта ответа.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Выбор темы разговорника: «все фразы» и пять бытовых тем. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicChips(vm: AppViewModel) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(
            selected = vm.phraseTopic == AppViewModel.ALL_TOPICS,
            onClick = { vm.choosePhraseTopic(AppViewModel.ALL_TOPICS) },
            label = {
                Text("Все фразы (${vm.phraseTopics.sumOf { it.phrases.size }})")
            },
        )
        vm.phraseTopics.forEach { topic ->
            FilterChip(
                selected = vm.phraseTopic == topic.id,
                onClick = { vm.choosePhraseTopic(topic.id) },
                label = { Text("${topic.nameRu} (${topic.phrases.size})") },
            )
        }
    }
}

/** Выбор категории фраз: базовые, средние, длинные. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(vm: AppViewModel) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        vm.sentenceCategories.forEach { category ->
            FilterChip(
                selected = vm.sentencesCategory == category.id,
                onClick = { vm.chooseSentencesCategory(category.id) },
                label = { Text("${category.nameRu} (${category.phrases.size})") },
            )
        }
    }
}

/** Карточка режима «Фразы»: выбранная категория и её размер. */
@Composable
private fun SentencesInfoCard(vm: AppViewModel, pair: PairSetup) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val n = pair.pool.size
            Text(
                "Фразы · ${pair.topicName} · $n ${pluralRuPhrase(n)}",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Предложения трёх уровней: базовые (3–4 слова из списка Сводеша), " +
                    "средние (с прилагательными) и длинные (7–10 слов, " +
                    "энциклопедический стиль). Перевод в обе стороны, " +
                    "${vm.currentOptions} варианта ответа.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Карточка режима «Разговорник»: выбранная тема и её размер. */
@Composable
private fun PhrasesInfoCard(vm: AppViewModel, pair: PairSetup) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val n = pair.pool.size
            Text(
                "${pair.topicName} · $n ${pluralRuPhrase(n)}",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Бытовые фразы для общения: перевод в обе стороны — с иностранного " +
                    "на русский и наоборот. ${vm.currentOptions} варианта ответа.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Переключатель озвучки слов на языке (системный синтез речи). */
@Composable
private fun TtsToggle(vm: AppViewModel, language: Language) {
    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Switch(
            checked = language.code in vm.ttsCodes,
            onCheckedChange = { vm.setTtsEnabled(language.code, it) },
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "Озвучивать слова (TTS)",
                style = MaterialTheme.typography.bodyMedium,
            )
            val note = when {
                !vm.ttsReady -> null
                vm.ttsAvailable(language.code) -> "Голос найден: слово будет произноситься вслух"
                else -> "Голос для этого языка не найден на устройстве — установите его в системных настройках TTS"
            }
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Выпадающий список выбора языка. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageDropdown(
    label: String,
    selected: Language?,
    options: List<Language>,
    onSelect: (Language) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.let { displayName(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { language ->
                DropdownMenuItem(
                    text = { Text(displayName(language)) },
                    onClick = {
                        expanded = false
                        onSelect(language)
                    },
                )
            }
        }
    }
}

private fun displayName(l: Language): String =
    if (l.native == l.nameRu) l.native else "${l.native} (${l.nameRu})"
