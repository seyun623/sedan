package com.moneyflow.ai

import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.AnalysisAnswer
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Sentences shown in the analysis card, and who wrote them. */
data class PolishedAnswer(
  val lines: List<String>,
  /** true only when an AI provider actually wrote [lines]. */
  val byAi: Boolean,
  val providerLabel: String? = null
) {
  /** "AI 분석 · Google Gemini" or "자동 분석". Never claims AI for rule-based text. */
  val label: String get() = if (byAi) "AI 분석" + (providerLabel?.let { " · $it" } ?: "") else "자동 분석"
}

/**
 * Optionally rewords the rule-based analysis sentences with the user's AI (AI 설정 → 분석 문장을 AI로 다듬기).
 *
 * Only [AnalysisAnswer.facts] are sent: aggregated numbers and category names, never merchant names or
 * memos. One call per month + question + day at most (cached for the app's lifetime); any error, a
 * timeout or an odd answer falls back to the rule text, labelled "자동 분석".
 */
@Singleton
class AnalysisWriter internal constructor(
  /** Provider label when polishing is on and an AI is ready, else null. */
  private val readyProvider: suspend () -> String?,
  private val complete: suspend (prompt: String) -> String,
  private val timeoutMs: Long = TIMEOUT_MS
) {
  @Inject constructor(ai: AiService, settings: SettingsRepository) : this(
    readyProvider = {
      val s = settings.current()
      if (s.analysisAiPolish && s.isAiReady) s.aiProvider.label else null
    },
    complete = { prompt -> ai.completeJson(prompt, SCHEMA, SHAPE) }
  )

  private val cache = HashMap<String, PolishedAnswer>()
  private val callsPerDay = HashMap<String, Int>()

  /**
   * Rule text (labelled 자동 분석) unless polishing is on and the AI answered sensibly.
   * @param dayKey e.g. "2026-11|2026-11-20": at most [MAX_CALLS_PER_DAY] calls per question per day.
   */
  suspend fun polish(answer: AnalysisAnswer, dayKey: String): PolishedAnswer {
    val rule = PolishedAnswer(answer.lines, byAi = false)
    val provider = readyProvider() ?: return rule
    val key = "$dayKey|${answer.question.id}|${answer.factsKey}"
    synchronized(cache) { cache[key] }?.let { return it }
    val budgetKey = "$dayKey|${answer.question.id}"
    val allowed = synchronized(callsPerDay) {
      val n = callsPerDay[budgetKey] ?: 0
      if (n >= MAX_CALLS_PER_DAY) false else { callsPerDay[budgetKey] = n + 1; true }
    }
    if (!allowed) return rule
    val result = try {
      val raw = withTimeout(timeoutMs) { complete(prompt(answer)) }
      parse(raw)?.let { PolishedAnswer(it, byAi = true, providerLabel = provider) } ?: rule
    } catch (e: kotlinx.coroutines.CancellationException) {
      if (e is kotlinx.coroutines.TimeoutCancellationException) rule else throw e
    } catch (_: Exception) {
      rule
    }
    // Only a real AI answer is cached: a failed call may be tried again tomorrow (the key carries the day).
    if (result.byAi) synchronized(cache) { cache[key] = result }
    return result
  }

  companion object {
    const val TIMEOUT_MS = 8_000L
    /** Calls per question per day (new records change the numbers; this keeps AI use small). */
    const val MAX_CALLS_PER_DAY = 3
    private const val MAX_LINE = 120

    val SCHEMA: JSONObject = JSONObject().put("type", "OBJECT")
      .put("properties", JSONObject().put("lines", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))))
      .put("required", org.json.JSONArray().put("lines"))
    const val SHAPE = """{"lines":["문장1","문장2"]}"""

    /** The prompt carries only the aggregated facts. */
    fun prompt(answer: AnalysisAnswer): String = """
      |가계부 앱의 '분석' 카드에 들어갈 문장을 써 주세요. 질문: ${answer.question.title}
      |아래 JSON의 숫자만 근거로, 2~4개의 짧은 문장을 쓰세요.
      |- 숫자를 바꾸거나 새 숫자를 만들지 마세요. 금액은 '128.4만원', '9,800원'처럼 쓰세요.
      |- 부드러운 존댓말(~요). 한 문장은 60자 이내. 결론을 첫 문장에.
      |- 꾸짖지 말고, 할 수 있는 일 하나를 마지막에 제안하세요.
      |데이터: ${answer.facts}
    """.trimMargin()

    /** 1–4 non-blank sentences of sane length, else null. */
    fun parse(raw: String): List<String>? = runCatching {
      val arr = JSONObject(raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()).getJSONArray("lines")
      (0 until arr.length()).map { arr.getString(it).trim() }.filter { it.isNotEmpty() }
    }.getOrNull()?.takeIf { it.size in 1..4 && it.all { l -> l.length <= MAX_LINE } }
  }
}
