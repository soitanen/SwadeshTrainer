package com.swadesh.trainer.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.swadesh.trainer.data.ApkDownloader
import com.swadesh.trainer.data.DownloadResult
import com.swadesh.trainer.data.GitHubRelease
import com.swadesh.trainer.data.Language
import com.swadesh.trainer.data.ListLevel
import com.swadesh.trainer.data.MistakeRecord
import com.swadesh.trainer.data.NumeralItem
import com.swadesh.trainer.data.PairSetup
import com.swadesh.trainer.data.PhraseItem
import com.swadesh.trainer.data.PhraseTopic
import com.swadesh.trainer.data.SessionRecord
import com.swadesh.trainer.data.SessionStorage
import com.swadesh.trainer.data.SettingsStore
import com.swadesh.trainer.data.SwadeshDatabase
import com.swadesh.trainer.data.SwadeshRepo
import com.swadesh.trainer.data.UpdateChecker
import com.swadesh.trainer.logic.QuizEngine
import com.swadesh.trainer.logic.SessionResult
import com.swadesh.trainer.R
import kotlinx.coroutines.launch

/** Экраны приложения. */
sealed interface Screen {
    data object Languages : Screen
    data object Quiz : Screen
    data object Result : Screen
    data object History : Screen
}

/** Режим занятия: слова Сводеша, числительные или разговорник. */
enum class QuizMode(val label: String) {
    /** Список Сводеша с выбором уровня (базовый/расширенный/полный). */
    SWADESH("Слова Сводеша"),

    /** Числительные от 0 до 1000 (любое число диапазона), всегда 4 варианта ответа. */
    NUMERALS("Числительные"),

    /** Бытовые фразы разговорника: по темам или все сразу. */
    PHRASES("Разговорник"),

    /** Фразы трёх уровней сложности: базовые, средние, длинные. */
    SENTENCES("Фразы"),
}

/** Главное состояние приложения: выбор языков, текущее занятие, история. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db: SwadeshDatabase = SwadeshRepo.load(app)
    private val settings = SettingsStore(app)

    /** Числительные 0–1000 (общие для всех пар языков). */
    private val numerals: List<NumeralItem> = SwadeshRepo.loadNumerals(app)

    /** Темы разговорника. */
    val phraseTopics: List<PhraseTopic> = SwadeshRepo.loadPhrases(app)

    /** Категории фраз режима «Фразы»: базовые, средние, длинные. */
    val sentenceCategories: List<PhraseTopic> = SwadeshRepo.loadSentences(app)

    /** Короткий звук ошибки (ToneGenerator). */
    private val fx = SoundFx()

    /** Список языков из таблицы (по алфавиту русских названий). */
    val languages: List<Language> = db.languages.sortedBy { it.nameRu }

    var screen by mutableStateOf<Screen>(Screen.Languages)
        private set
    var lang1 by mutableStateOf<Language?>(null)
        private set
    var lang2 by mutableStateOf<Language?>(null)
        private set
    var optionsCount by mutableIntStateOf(settings.optionsCount)
        private set
    var listLevel by mutableStateOf(parseLevel(settings.listLevel))
        private set
    var engine by mutableStateOf<QuizEngine?>(null)
        private set
    var lastResult by mutableStateOf<SessionResult?>(null)
        private set
    var history by mutableStateOf<List<SessionRecord>>(emptyList())
        private set

    /** Коды языков, включённых для озвучки (TTS); сохраняются между запусками. */
    var ttsCodes by mutableStateOf(settings.ttsCodes)
        private set
    private val tts = TtsController(app)

    /** Режим занятия и тема разговорника (сохраняются между запусками). */
    var mode by mutableStateOf(parseMode(settings.mode))
        private set
    var phraseTopic by mutableStateOf(settings.phraseTopic)
        private set
    var phrasesOptions by mutableIntStateOf(settings.phrasesOptions)
        private set
    var sentencesCategory by mutableStateOf(settings.sentencesCategory)
        private set
    var sentencesOptions by mutableIntStateOf(settings.sentencesOptions)
        private set

    /** Готов ли системный синтез речи. */
    val ttsReady: Boolean get() = tts.ready

    // ---------- Обновления ----------

    private val updateChecker = UpdateChecker(app)
    private val apkDownloader = ApkDownloader(app)

    /** Статус проверки обновления. */
    enum class UpdateStatus {
        IDLE, CHECKING, AVAILABLE, NONE, ERROR, DOWNLOADING, DOWNLOADED
    }

    var updateStatus by mutableStateOf(UpdateStatus.IDLE)
        private set
    var updateRelease by mutableStateOf<GitHubRelease?>(null)
        private set
    var updateError by mutableStateOf<String?>(null)
        private set
    var updateProgress by mutableIntStateOf(0)
        private set
    var updateApkFile by mutableStateOf<java.io.File?>(null)
        private set

    /** Проверить наличие обновления на GitHub (фоново). */
    fun checkForUpdate() {
        updateStatus = UpdateStatus.CHECKING
        updateError = null
        viewModelScope.launch {
            try {
                val release = updateChecker.checkForUpdate()
                if (release == null) {
                    updateStatus = UpdateStatus.NONE
                } else {
                    updateStatus = UpdateStatus.AVAILABLE
                    updateRelease = release
                }
            } catch (e: Exception) {
                updateStatus = UpdateStatus.ERROR
                updateError = e.message ?: contextString(R.string.update_error)
            }
        }
    }

    /** Скачать APK и подготовить к установке. */
    fun downloadUpdate() {
        val release = updateRelease ?: return
        val url = release.downloadUrl ?: return
        updateStatus = UpdateStatus.DOWNLOADING
        updateProgress = 0
        viewModelScope.launch {
            val result = apkDownloader.download(url)
            when (result) {
                is DownloadResult.Success -> {
                    updateApkFile = result.file
                    updateStatus = UpdateStatus.DOWNLOADED
                    updateProgress = 100
                }
                is DownloadResult.Failure -> {
                    updateStatus = UpdateStatus.ERROR
                    updateError = result.message
                }
            }
        }
    }

    /** Установить скачанный APK через системный инсталлятор. */
    fun installUpdate() {
        val file = updateApkFile ?: return
        val uri = apkDownloader.getInstallUri(file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        // Запускаем установку из контекста приложения
        (getApplication() as android.app.Application).startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Сбросить состояние обновления. */
    fun resetUpdateState() {
        updateStatus = UpdateStatus.IDLE
        updateRelease = null
        updateError = null
        updateProgress = 0
        updateApkFile = null
    }

    private fun contextString(id: Int): String {
        return (getApplication() as android.app.Application).getString(id)
    }

    /** Есть ли на устройстве голос для языка [code]. */
    fun ttsAvailable(code: String): Boolean = tts.isAvailable(code)

    init {
        refreshHistory()
    }

    /** Предпросмотр пары: какой список будет использован и сколько в нём слов. */
    val pairPreview: PairSetup?
        get() = pairFor(listLevel)

    /** Пара языков на конкретном уровне списка (для счётчиков в переключателе). */
    fun pairFor(level: ListLevel): PairSetup? {
        val l1 = lang1 ?: return null
        val l2 = lang2 ?: return null
        return db.pairFor(l1.code, l2.code, level)
    }

    /** Предпросмотр пула текущего режима (для счётчиков и кнопки «Начать»). */
    val modePreview: PairSetup?
        get() = modePool(listLevel)

    /** Пул слов для текущего режима на конкретном уровне списка. */
    fun modePool(level: ListLevel): PairSetup? {
        val l1 = lang1 ?: return null
        val l2 = lang2 ?: return null
        return when (mode) {
            QuizMode.NUMERALS ->
                if (numerals.isEmpty()) null
                else PairSetup(l1, l2, ListLevel.BASE, numerals, mode = "numerals")
            QuizMode.PHRASES -> {
                val items = phrasePool(phraseTopic)
                if (items.isEmpty()) null
                else PairSetup(
                    l1, l2, ListLevel.BASE, items,
                    mode = "phrases", topicName = topicLabel(phraseTopic),
                )
            }
            QuizMode.SENTENCES -> {
                val cat = sentenceCategories.firstOrNull { it.id == sentencesCategory }
                    ?: sentenceCategories.firstOrNull()
                if (cat == null || cat.phrases.isEmpty()) null
                else PairSetup(
                    l1, l2, ListLevel.BASE, cat.phrases,
                    mode = "sentences", topicName = cat.nameRu,
                )
            }
            QuizMode.SWADESH -> db.pairFor(l1.code, l2.code, level)
        }
    }

    /** Фразы выбранной темы (или все фразы разговорника). */
    fun phrasePool(topicId: String): List<PhraseItem> =
        if (topicId == ALL_TOPICS) phraseTopics.flatMap { it.phrases }
        else phraseTopics.firstOrNull { it.id == topicId }?.phrases ?: emptyList()

    /** Название темы для интерфейса и истории. */
    fun topicLabel(topicId: String): String =
        if (topicId == ALL_TOPICS) "Все фразы"
        else phraseTopics.firstOrNull { it.id == topicId }?.nameRu ?: "Все фразы"

    /** Доступные числа вариантов ответа для текущего режима. */
    val optionsChoices: List<Int>
        get() = when (mode) {
            QuizMode.SWADESH -> listOf(6, 8)
            QuizMode.PHRASES -> listOf(3, 4)
            QuizMode.SENTENCES -> listOf(3, 4)
            QuizMode.NUMERALS -> listOf(4)
        }

    /** Текущее число вариантов ответа для режима. */
    val currentOptions: Int
        get() = when (mode) {
            QuizMode.SWADESH -> optionsCount
            QuizMode.PHRASES -> phrasesOptions
            QuizMode.SENTENCES -> sentencesOptions
            QuizMode.NUMERALS -> 4
        }

    fun chooseOptionsForMode(n: Int) {
        when (mode) {
            QuizMode.SWADESH -> chooseOptionsCount(n)
            QuizMode.PHRASES -> choosePhrasesOptions(n)
            QuizMode.SENTENCES -> chooseSentencesOptions(n)
            QuizMode.NUMERALS -> {}
        }
    }

    fun chooseMode(m: QuizMode) {
        mode = m
        settings.mode = m.name
    }

    fun choosePhraseTopic(id: String) {
        phraseTopic = id
        settings.phraseTopic = id
    }

    fun choosePhrasesOptions(n: Int) {
        phrasesOptions = n
        settings.phrasesOptions = n
    }

    fun chooseSentencesCategory(id: String) {
        sentencesCategory = id
        settings.sentencesCategory = id
    }

    fun chooseSentencesOptions(n: Int) {
        sentencesOptions = n
        settings.sentencesOptions = n
    }

    fun selectLang1(l: Language) {
        lang1 = l
        if (lang2 == l) lang2 = null
    }

    fun selectLang2(l: Language) {
        lang2 = l
        if (lang1 == l) lang1 = null
    }

    fun chooseOptionsCount(n: Int) {
        optionsCount = n
        settings.optionsCount = n
    }

    fun chooseListLevel(level: ListLevel) {
        listLevel = level
        settings.listLevel = level.name
    }

    /** Включить/выключить озвучку слов на языке [code]. */
    fun setTtsEnabled(code: String, enabled: Boolean) {
        ttsCodes = if (enabled) ttsCodes + code else ttsCodes - code
        settings.ttsCodes = ttsCodes
    }

    /** Начать занятие для выбранной пары в текущем режиме. */
    fun startSession() {
        val pair = modePool(listLevel) ?: return
        engine = QuizEngine(pair, currentOptions).also { it.next() }
        screen = Screen.Quiz
        speakCurrent()
    }

    fun answer(index: Int) {
        val e = engine ?: return
        e.answer(index)
        val q = e.question ?: return
        if (e.answeredIndex == q.correctIndex) {
            // Правильный ответ на языке с включённой озвучкой произносится вслух
            // (добавляется в очередь после слова-задания).
            if (q.to.code in ttsCodes) {
                tts.speakAfter(q.options[q.correctIndex], q.to.code)
            }
        } else {
            // При ошибке речи нет — только короткий звуковой сигнал.
            fx.error()
        }
    }

    fun nextQuestion() {
        engine?.next()
        speakCurrent()
    }

    /** Озвучить слово-задание, если для его языка включён TTS. */
    private fun speakCurrent() {
        val q = engine?.question ?: return
        if (q.from.code in ttsCodes) {
            tts.speak(q.prompt, q.from.code)
        }
    }

    /**
     * Закончить занятие. Если пользователь ответил хотя бы на один вопрос —
     * результат сохраняется в историю и показывается статистика.
     */
    fun finishSession() {
        val e = engine ?: return
        engine = null
        tts.stop()
        if (e.total == 0) {
            screen = Screen.Languages
            return
        }
        val result = e.result()
        SessionStorage.add(getApplication(), result.toRecord())
        lastResult = result
        refreshHistory()
        screen = Screen.Result
    }

    fun backToLanguages() {
        tts.stop()
        screen = Screen.Languages
    }

    fun openHistory() {
        refreshHistory()
        screen = Screen.History
    }

    fun clearHistory() {
        SessionStorage.clear(getApplication())
        refreshHistory()
    }

    fun languageByCode(code: String): Language? =
        db.languages.firstOrNull { it.code == code }

    private fun refreshHistory() {
        history = SessionStorage.load(getApplication()).sortedByDescending { it.finishedAt }
    }

    private fun SessionResult.toRecord() = SessionRecord(
        finishedAt = System.currentTimeMillis(),
        lang1Code = lang1.code,
        lang2Code = lang2.code,
        extended = extended,
        full = full,
        optionsCount = optionsCount,
        total = total,
        correct = correct,
        mistakes = mistakes.map { MistakeRecord(it.prompt, it.correct, it.given, it.direction) },
        mode = mode,
        topicName = topicName,
    )

    override fun onCleared() {
        super.onCleared()
        tts.stop()
        fx.release()
    }

    companion object {
        /** Идентификатор темы «все фразы разговорника». */
        const val ALL_TOPICS = "all"

        /** Разбор сохранённого уровня; при ошибке — значение по умолчанию. */
        fun parseLevel(name: String): ListLevel =
            runCatching { ListLevel.valueOf(name) }.getOrDefault(ListLevel.EXTENDED)

        /** Разбор сохранённого режима; при ошибке — значение по умолчанию. */
        fun parseMode(name: String): QuizMode =
            runCatching { QuizMode.valueOf(name) }.getOrDefault(QuizMode.SWADESH)
    }
}
