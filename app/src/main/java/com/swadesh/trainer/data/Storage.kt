package com.swadesh.trainer.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Ошибка в одном вопросе — для статистики и истории. */
@Serializable
data class MistakeRecord(
    val prompt: String,
    val correct: String,
    val given: String,
    val direction: String,
)

/** Запись о завершённом занятии. */
@Serializable
data class SessionRecord(
    val finishedAt: Long,
    val lang1Code: String,
    val lang2Code: String,
    val extended: Boolean,
    /** true — занятие на полном списке (частотный список 303–1121). */
    val full: Boolean = false,
    val optionsCount: Int,
    val total: Int,
    val correct: Int,
    val mistakes: List<MistakeRecord> = emptyList(),
    /** Режим занятия: swadesh | numerals | phrases. */
    val mode: String = "swadesh",
    /** Название темы разговорника (только для режима phrases). */
    val topicName: String? = null,
)

/** История занятий хранится в JSON-файле во внутреннем каталоге приложения. */
object SessionStorage {
    private val json = Json { ignoreUnknownKeys = true }
    private const val FILE_NAME = "history.json"

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    fun load(context: Context): List<SessionRecord> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(SessionRecord.serializer()), f.readText())
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, record: SessionRecord) {
        val records = load(context).toMutableList()
        records.add(record)
        file(context).writeText(
            json.encodeToString(ListSerializer(SessionRecord.serializer()), records)
        )
    }

    fun clear(context: Context) {
        file(context).delete()
    }
}

/** Настройки приложения (число вариантов ответа и уровень списка слов). */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var optionsCount: Int
        get() = prefs.getInt(KEY_OPTIONS, DEFAULT_OPTIONS)
        set(value) {
            prefs.edit().putInt(KEY_OPTIONS, value).apply()
        }

    /** Уровень списка слов: имя ListLevel. По умолчанию — как раньше: расширенный
     *  (для пар без расширения pairFor сам откатится к базовому списку). */
    var listLevel: String
        get() = prefs.getString(KEY_LIST_LEVEL, DEFAULT_LIST_LEVEL) ?: DEFAULT_LIST_LEVEL
        set(value) {
            prefs.edit().putString(KEY_LIST_LEVEL, value).apply()
        }

    /** Коды языков, слова которых озвучиваются синтезом речи (TTS). */
    var ttsCodes: Set<String>
        get() = prefs.getStringSet(KEY_TTS_CODES, emptySet()) ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_TTS_CODES, value).apply()
        }

    /** Режим занятия: имя QuizMode (SWADESH / NUMERALS / PHRASES). */
    var mode: String
        get() = prefs.getString(KEY_MODE, "SWADESH") ?: "SWADESH"
        set(value) {
            prefs.edit().putString(KEY_MODE, value).apply()
        }

    /** Выбранная тема разговорника (id или «all»). */
    var phraseTopic: String
        get() = prefs.getString(KEY_PHRASE_TOPIC, "all") ?: "all"
        set(value) {
            prefs.edit().putString(KEY_PHRASE_TOPIC, value).apply()
        }

    /** Число вариантов ответа в режиме «Разговорник» (3 или 4). */
    var phrasesOptions: Int
        get() = prefs.getInt(KEY_PHRASES_OPTIONS, 4)
        set(value) {
            prefs.edit().putInt(KEY_PHRASES_OPTIONS, value).apply()
        }

    /** Выбранная категория фраз (easy / medium / long). */
    var sentencesCategory: String
        get() = prefs.getString(KEY_SENTENCES_CATEGORY, "easy") ?: "easy"
        set(value) {
            prefs.edit().putString(KEY_SENTENCES_CATEGORY, value).apply()
        }

    /** Число вариантов ответа в режиме «Фразы» (3 или 4). */
    var sentencesOptions: Int
        get() = prefs.getInt(KEY_SENTENCES_OPTIONS, 4)
        set(value) {
            prefs.edit().putInt(KEY_SENTENCES_OPTIONS, value).apply()
        }

    companion object {
        private const val KEY_OPTIONS = "optionsCount"
        private const val KEY_LIST_LEVEL = "listLevel"
        private const val KEY_TTS_CODES = "ttsCodes"
        private const val KEY_MODE = "mode"
        private const val KEY_PHRASE_TOPIC = "phraseTopic"
        private const val KEY_PHRASES_OPTIONS = "phrasesOptions"
        private const val KEY_SENTENCES_CATEGORY = "sentencesCategory"
        private const val KEY_SENTENCES_OPTIONS = "sentencesOptions"
        const val DEFAULT_OPTIONS = 8
        const val DEFAULT_LIST_LEVEL = "EXTENDED"
    }
}
