package com.swadesh.trainer.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Язык из таблицы Сводеша. */
@Serializable
data class Language(
    val code: String,
    /** Название по-русски (для подписей интерфейса). */
    val nameRu: String,
    /** Название на самом языке (как его видит пользователь). */
    val native: String,
    /** true — у языка заполнены слова 208–302 (авторское расширение списка). */
    val extended: Boolean = false,
    /** true — у языка заполнены слова 303–1121 (частотный список). */
    val full: Boolean = false,
)

/** Элемент любого тренировочного пула: знает перевод на язык [code]. */
interface QuizItem {
    /** Перевод на язык [code] (null, если нет). */
    fun t(code: String): String?
}

/** Одна строка списка Сводеша: номер слова и переводы на доступные языки. */
@Serializable
data class SwadeshItem(
    val n: Int = 0,
    val ru: String? = null,
    val es: String? = null,
    val pt: String? = null,
    val fr: String? = null,
    val it: String? = null,
    val en: String? = null,
    val de: String? = null,
    val sv: String? = null,
    val tt: String? = null,
    val tr: String? = null,
    val fi: String? = null,
    val el: String? = null,
) : QuizItem {
    /** Перевод слова на язык [code] (null, если в таблице пусто). */
    override fun t(code: String): String? = when (code) {
        "ru" -> ru
        "es" -> es
        "pt" -> pt
        "fr" -> fr
        "it" -> it
        "en" -> en
        "de" -> de
        "sv" -> sv
        "tt" -> tt
        "tr" -> tr
        "fi" -> fi
        "el" -> el
        else -> null
    }
}

/** Полная база слов (содержимое ресурса assets/swadesh.json). */
@Serializable
data class SwadeshDatabase(
    /** Последний номер классической части списка (1..classicLast). */
    val classicLast: Int = 207,
    val languages: List<Language> = emptyList(),
    val items: List<SwadeshItem> = emptyList(),
) {
    /**
     * Готовит занятие для пары языков на уровне [level].
     *
     * Правило выбора списка: уровень используется, если у ОБЕИХ языков есть
     * нужная часть данных (расширение / частотный список); иначе — откат к
     * предыдущему доступному уровню. В любом случае берутся только слова,
     * у которых заполнены оба языка.
     */
    fun pairFor(code1: String, code2: String, level: ListLevel = ListLevel.EXTENDED): PairSetup {
        val l1 = languages.first { it.code == code1 }
        val l2 = languages.first { it.code == code2 }
        val maxN: Int? = when (level) {
            ListLevel.BASE -> classicLast
            ListLevel.EXTENDED ->
                if (l1.extended && l2.extended) 302 else classicLast
            ListLevel.FULL ->
                if (l1.full && l2.full) null
                else if (l1.extended && l2.extended) 302
                else classicLast
        }
        val pool = items.filter {
            (maxN == null || it.n <= maxN) && it.t(code1) != null && it.t(code2) != null
        }
        return PairSetup(l1, l2, level, pool)
    }
}

/** Уровень списка слов для занятия. */
enum class ListLevel(val label: String) {
    /** Классическая часть списка Сводеша (1–207). */
    BASE("Базовый"),

    /** Классическая часть + авторское расширение (1–302). */
    EXTENDED("Расширенный"),

    /** Все слова таблицы, включая частотный список (1–1121). */
    FULL("Полный"),
}

/** Загрузка баз данных из ресурсов приложения (список Сводеша, числительные, разговорник). */
object SwadeshRepo {
    private val json = Json { ignoreUnknownKeys = true }

    private fun readAsset(context: Context, name: String): String =
        context.assets.open(name).use { it.readBytes().decodeToString() }

    fun load(context: Context): SwadeshDatabase =
        json.decodeFromString(SwadeshDatabase.serializer(), readAsset(context, "swadesh.json"))

    /** Числительные 0–1000 для режима «Числительные». */
    fun loadNumerals(context: Context): List<NumeralItem> {
        val data = json.decodeFromString(
            NumeralsData.serializer(), readAsset(context, "numerals.json")
        )
        return data.items.sortedBy { it.value }
    }

    /** Темы разговорника для режима «Разговорник». */
    fun loadPhrases(context: Context): List<PhraseTopic> =
        json.decodeFromString(
            PhrasesData.serializer(), readAsset(context, "phrases.json")
        ).topics

    /** Категории фраз для режима «Фразы» (assets/sentences.json). */
    fun loadSentences(context: Context): List<PhraseTopic> =
        json.decodeFromString(
            SentencesData.serializer(), readAsset(context, "sentences.json")
        ).categories
}

/** Корень assets/numerals.json. */
@Serializable
data class NumeralsData(val items: List<NumeralItem> = emptyList())

/** Корень assets/phrases.json. */
@Serializable
data class PhrasesData(val topics: List<PhraseTopic> = emptyList())

/** Корень assets/sentences.json (режим «Фразы»). */
@Serializable
data class SentencesData(val categories: List<PhraseTopic> = emptyList())

/** Настройки занятия для выбранной пары языков. */
data class PairSetup(
    val lang1: Language,
    val lang2: Language,
    /** Выбранный уровень списка (после отката к доступному). */
    val level: ListLevel,
    /** Слова, доступные для этой пары (перевод заполнен с обеих сторон). */
    val pool: List<QuizItem>,
    /** Режим занятия: swadesh | numerals | phrases. */
    val mode: String = "swadesh",
    /** Название темы разговорника (только для режима phrases). */
    val topicName: String? = null,
)

/** Числительное из режима «Числительные» (assets/numerals.json). */
@Serializable
data class NumeralItem(
    /** Значение числа (0..1000) — для сортировки данных. */
    val value: Int = 0,
    val translations: Map<String, String> = emptyMap(),
) : QuizItem {
    override fun t(code: String): String? = translations[code]?.takeIf { it.isNotBlank() }
}

/** Фраза разговорника (assets/phrases.json). */
@Serializable
data class PhraseItem(
    val translations: Map<String, String> = emptyMap(),
) : QuizItem {
    override fun t(code: String): String? = translations[code]?.takeIf { it.isNotBlank() }
}

/** Тема разговорника: «в кафе», «в аэропорту» и т. д. */
@Serializable
data class PhraseTopic(
    val id: String,
    val nameRu: String,
    val phrases: List<PhraseItem> = emptyList(),
)

/** Русское склонение слова «слово»: 1 слово / 2 слова / 5 слов. */
fun pluralRu(n: Int): String {
    val mod100 = n % 100
    val mod10 = n % 10
    return when {
        mod10 == 1 && mod100 != 11 -> "слово"
        mod10 in 2..4 && mod100 !in 12..14 -> "слова"
        else -> "слов"
    }
}

/** Русское склонение слова «фраза»: 1 фраза / 2 фразы / 5 фраз. */
fun pluralRuPhrase(n: Int): String {
    val mod100 = n % 100
    val mod10 = n % 10
    return when {
        mod10 == 1 && mod100 != 11 -> "фраза"
        mod10 in 2..4 && mod100 !in 12..14 -> "фразы"
        else -> "фраз"
    }
}
