package com.swadesh.trainer.logic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.swadesh.trainer.data.Language
import com.swadesh.trainer.data.ListLevel
import com.swadesh.trainer.data.NumeralItem
import com.swadesh.trainer.data.PairSetup
import com.swadesh.trainer.data.QuizItem
import kotlin.math.roundToInt
import kotlin.random.Random

/** Один вопрос теста. */
class Question(
    val number: Int,
    val from: Language,
    val to: Language,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    /**
     * Для каждого варианта — перевод его исходного слова на язык промпта.
     * Используется для подсказки «вы выбрали X — это значит Y» после ошибки.
     * У правильного варианта совпадает с промптом.
     */
    val optionMeanings: List<String>,
)

/** Ошибка одного ответа. */
data class Mistake(
    val prompt: String,
    val correct: String,
    val given: String,
    val direction: String,
)

/** Итоги занятия. */
data class SessionResult(
    val lang1: Language,
    val lang2: Language,
    val extended: Boolean,
    /** true — занятие на полном списке. */
    val full: Boolean,
    val optionsCount: Int,
    val total: Int,
    val correct: Int,
    val correct12: Int,
    val total12: Int,
    val correct21: Int,
    val total21: Int,
    val mistakes: List<Mistake>,
    /** Режим занятия: swadesh | numerals | phrases (для истории). */
    val mode: String = "swadesh",
    /** Название темы разговорника (только для режима phrases). */
    val topicName: String? = null,
) {
    /** Процент правильных ответов за занятие (0..100). */
    fun percent(): Int = if (total == 0) 0 else (correct * 100.0 / total).roundToInt()
}

/**
 * Генератор вопросов и учёт ответов.
 *
 * Слова выбираются случайно, но «мешком»: слово не повторится, пока не будут
 * показаны все остальные слова пула. Направления чередуются: нечётные вопросы —
 * язык 1 → язык 2, чётные — язык 2 → язык 1.
 */
class QuizEngine(
    private val setup: PairSetup,
    private val optionsCount: Int,
    private val random: Random = Random.Default,
) {
    var question by mutableStateOf<Question?>(null)
        private set
    var answeredIndex by mutableStateOf<Int?>(null)
        private set
    var total by mutableIntStateOf(0)
        private set
    var correct by mutableIntStateOf(0)
        private set

    val mistakes = mutableListOf<Mistake>()

    private var asked = 0
    private var total12 = 0
    private var correct12 = 0
    private var total21 = 0
    private var correct21 = 0
    private val bag = ArrayDeque<Int>()
    private var lastDrawn = -1

    /** Числительные пула по значению — для близких дистракторов. */
    private val numeralsByValue: Map<Int, NumeralItem> =
        setup.pool.filterIsInstance<NumeralItem>().associateBy { it.value }

    /** Показать следующий вопрос. */
    fun next() {
        question = makeQuestion()
        answeredIndex = null
    }

    /** Пользователь выбрал вариант [index]. Повторный вызов игнорируется. */
    fun answer(index: Int) {
        val q = question ?: return
        if (answeredIndex != null) return
        answeredIndex = index
        val ok = index == q.correctIndex
        total++
        if (q.from.code == setup.lang1.code) {
            total12++
            if (ok) correct12++
        } else {
            total21++
            if (ok) correct21++
        }
        if (ok) {
            correct++
        } else {
            mistakes.add(
                Mistake(
                    prompt = q.prompt,
                    correct = q.options[q.correctIndex],
                    given = q.options[index],
                    direction = "${q.from.native} → ${q.to.native}",
                )
            )
        }
    }

    /** Снимок результатов для экрана статистики. */
    fun result(): SessionResult = SessionResult(
        lang1 = setup.lang1,
        lang2 = setup.lang2,
        extended = setup.level != ListLevel.BASE,
        full = setup.level == ListLevel.FULL,
        optionsCount = optionsCount,
        total = total,
        correct = correct,
        correct12 = correct12,
        total12 = total12,
        correct21 = correct21,
        total21 = total21,
        mistakes = mistakes.toList(),
        mode = setup.mode,
        topicName = setup.topicName,
    )

    private fun makeQuestion(): Question {
        val number = ++asked
        val l12 = number % 2 == 1
        val from = if (l12) setup.lang1 else setup.lang2
        val to = if (l12) setup.lang2 else setup.lang1
        val item: QuizItem = setup.pool[draw()]
        val prompt = item.t(from.code).orEmpty()
        val correctText = item.t(to.code).orEmpty()
        val correctKey = normalize(correctText)

        // Дистракторы. В режиме «Числительные» — похожие числа (соседи по
        // значению, сдвиги на десяток/сотню, перестановка цифр: 857 путают
        // с 875 и 867); иначе — случайные переводы других слов. Повторы
        // текста исключены, чтобы среди вариантов не было одинаковых. Рядом
        // с текстом варианта запоминаем исходное слово — из него берётся
        // «смысл» варианта для подсказки.
        val candidates = LinkedHashMap<String, Pair<String, QuizItem>>()
        val targetValue = (item as? NumeralItem)?.value
        if (targetValue != null) {
            nearMissValues(targetValue).forEach { v ->
                val other = numeralsByValue[v] ?: return@forEach
                val txt = other.t(to.code) ?: return@forEach
                val k = normalize(txt)
                if (k != correctKey) candidates.putIfAbsent(k, txt to other)
            }
        }
        if (candidates.size < optionsCount - 1) {
            setup.pool.forEach { other ->
                val v = other.t(to.code) ?: return@forEach
                val k = normalize(v)
                if (k != correctKey) candidates.putIfAbsent(k, v to other)
            }
        }
        val distractors = candidates.values.shuffled(random).take(optionsCount - 1)
        val optionPairs = (distractors + (correctText to item)).shuffled(random)
        val options = optionPairs.map { it.first }
        val optionMeanings = optionPairs.map { it.second.t(from.code).orEmpty() }
        val correctIndex = options.indexOfFirst { normalize(it) == correctKey }
        return Question(number, from, to, prompt, options, correctIndex, optionMeanings)
    }

    /** Достать случайный индекс слова: без повторов, пока «мешок» не опустеет. */
    private fun draw(): Int {
        if (bag.isEmpty()) {
            val idxs = setup.pool.indices.shuffled(random).toMutableList()
            if (lastDrawn >= 0 && idxs.size > 1 && idxs.first() == lastDrawn) {
                // после пересборки мешка не показывать то же слово дважды подряд
                val j = 1 + random.nextInt(idxs.size - 1)
                idxs[0] = idxs[j].also { idxs[j] = idxs[0] }
            }
            bag.addAll(idxs)
        }
        val i = bag.removeFirst()
        lastDrawn = i
        return i
    }

    /**
     * Значения-«ловушки» вокруг [target]: соседние числа, сдвиги на десяток
     * и сотню, перестановки цифр — то, что чаще всего путают на слух.
     */
    private fun nearMissValues(target: Int): List<Int> {
        val out = LinkedHashSet<Int>()
        listOf(-100, -10, -2, -1, 1, 2, 10, 100).forEach { d ->
            val v = target + d
            if (v in 0..1000 && v != target) out.add(v)
        }
        val digits = target.toString()
        if (digits.length > 1) {
            repeat(12) {
                val p = digits.toCharArray().apply { shuffle(random) }
                val v = String(p).toInt()
                if (p[0] != '0' && v != target) out.add(v)
            }
        }
        return out.toList()
    }

    companion object {
        fun normalize(s: String): String =
            s.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}
