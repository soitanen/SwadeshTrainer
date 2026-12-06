package com.swadesh.trainer.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Обёртка над системным синтезом речи (TextToSpeech).
 *
 * Приложение остаётся офлайн: голоса обычно установлены на устройстве
 * вместе с системным TTS-движком (Google TTS и т. п.). Для каждого языка
 * из таблицы перебираем варианты локалей и используем первый, для которого
 * на устройстве есть голос.
 *
 * Речь не обрывается при переходе к следующему вопросу: всё, что звучит
 * (например, правильный ответ), договаривает до конца, затем пауза — и
 * только после неё звучит новое слово-задание. Чтобы при быстром листании
 * вопросов (не дожидаясь речи) очередь не разрасталась, при переполнении
 * она сбрасывается целиком.
 */
class TtsController(context: Context) {
    /** Готов ли движок (инициализация асинхронная). */
    var ready by mutableStateOf(false)
        private set

    private var engine: TextToSpeech? = null
    private val localeCache = mutableMapOf<String, Locale?>()

    /** Идентификаторы фраз, которые звучат или ждут своей очереди. */
    private val pending = ConcurrentHashMap.newKeySet<String>()

    /** Порядковый номер очередной фразы — для уникальных идентификаторов. */
    private var seq = 0

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) {
            utteranceId?.let(pending::remove)
        }

        override fun onError(utteranceId: String?) {
            utteranceId?.let(pending::remove)
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            utteranceId?.let(pending::remove)
        }
    }

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) engine?.setOnUtteranceProgressListener(progressListener)
        }
    }

    /** Есть ли на устройстве голос для языка [code]. */
    fun isAvailable(code: String): Boolean {
        if (!ready) return false
        return localeCache.getOrPut(code) { pickLocale(code) } != null
    }

    /**
     * Произнести новое слово-задание. Текущая речь не обрывается: сначала
     * договаривает всё, что звучит (например, правильный ответ), затем пауза
     * отделяет новое задание от ответа — и только потом звучит само слово.
     */
    fun speak(text: String, code: String) {
        if (!ready) return
        val locale = localeCache.getOrPut(code) { pickLocale(code) } ?: return
        engine?.language = locale
        makeRoom()
        engine?.playSilentUtterance(PROMPT_PAUSE_MS, TextToSpeech.QUEUE_ADD, "swadesh-pause")
        enqueue(text)
    }

    /**
     * Произнести текст, добавив в конец очереди. Используется для правильного
     * ответа: сначала договаривает слово-задание, затем — ответ.
     */
    fun speakAfter(text: String, code: String) {
        if (!ready) return
        val locale = localeCache.getOrPut(code) { pickLocale(code) } ?: return
        engine?.language = locale
        makeRoom()
        enqueue(text)
    }

    /** Остановить воспроизведение (выход с экрана теста). */
    fun stop() {
        if (ready) {
            pending.clear()
            engine?.stop()
        }
    }

    /** Сбросить очередь, если фраз накопилось слишком много. */
    private fun makeRoom() {
        if (pending.size >= MAX_PENDING) {
            pending.clear()
            engine?.stop()
        }
    }

    /** Добавить фразу в конец очереди и запомнить её идентификатор. */
    private fun enqueue(text: String) {
        val id = "swadesh-u${seq++}"
        pending.add(id)
        val result = engine?.speak(text, TextToSpeech.QUEUE_ADD, null, id) ?: TextToSpeech.ERROR
        if (result < 0) pending.remove(id)
    }

    private fun pickLocale(code: String): Locale? {
        val tts = engine ?: return null
        for (tag in CANDIDATES[code].orEmpty()) {
            val locale = Locale.forLanguageTag(tag)
            if (tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) {
                return locale
            }
        }
        return null
    }

    companion object {
        /** Пауза перед новым словом (мс), отделяющая его от ответа на слух. */
        private const val PROMPT_PAUSE_MS = 700L

        /** Сколько фраз может накапливаться в очереди, прежде чем она сбросится. */
        private const val MAX_PENDING = 3

        /** Варианты локалей по кодам языков таблицы: первый установленный побеждает. */
        private val CANDIDATES = mapOf(
            "ru" to listOf("ru-RU", "ru"),
            "es" to listOf("es-ES", "es-MX", "es-US", "es"),
            "pt" to listOf("pt-BR", "pt-PT", "pt"),
            "fr" to listOf("fr-FR", "fr"),
            "it" to listOf("it-IT", "it"),
            "en" to listOf("en-US", "en-GB", "en"),
            "de" to listOf("de-DE", "de"),
            "sv" to listOf("sv-SE", "sv"),
            "tt" to listOf("tt-RU", "tt"),
            "tr" to listOf("tr-TR", "tr"),
            "fi" to listOf("fi-FI", "fi"),
            "el" to listOf("el-GR", "el"),
        )
    }
}
