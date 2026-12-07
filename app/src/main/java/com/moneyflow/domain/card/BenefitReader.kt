package com.moneyflow.domain.card

import com.moneyflow.ai.AiService
import com.moneyflow.data.model.BenefitKind
import com.moneyflow.data.model.CardBenefitEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Turns a card's benefit description (card company benefit screen or pasted text) into
 * [CardBenefitEntity] drafts with the AI provider chosen in Settings.
 */
@Singleton
class BenefitReader @Inject constructor(private val ai: AiService) {
  /** For reading the official pages (tests replace it). */
  internal var fetcher: com.moneyflow.ai.HttpTransport = com.moneyflow.ai.UrlConnectionTransport

  suspend fun read(text: String): List<CardBenefitEntity> {
    val clean = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n").take(MAX_CHARS)
    val prompt = buildString {
      appendLine("다음은 한국 신용/체크카드의 혜택 안내 글입니다.")
      appendLine(RULES)
      appendLine()
      appendLine("=== 혜택 안내 글 ===")
      append(clean)
    }
    val json = JSONObject(ai.completeJson(prompt, schema(), """{"benefits":[$ITEM_SHAPE]}"""))
    return parse(json.optJSONArray("benefits"))
  }

  /** 실적 조건 found with the benefits: the lowest 전월 실적 tier and what doesn't count toward it. */
  data class Conditions(val performanceTarget: Long, val excluded: List<String>) {
    val isEmpty: Boolean get() = performanceTarget <= 0 && excluded.isEmpty()
  }

  /** Benefits found by searching the web for a card product, with the pages used. */
  data class Searched(
    val drafts: List<CardBenefitEntity>,
    val sources: List<Pair<String, String>>,
    val fromMemory: Boolean = false,
    val conditions: Conditions? = null,
    /** The web search found nothing on a card company's own site (other sites are not used). */
    val officialMissing: Boolean = false,
    /** Web search was not possible (Gemini over its limit or not chosen). */
    val noWebSearch: Boolean = false,
    /** Drafts whose figures were found on the official pages ([BenefitVerifier]). */
    val verified: Set<Int> = emptySet(),
    /** The official pages could be read (otherwise nothing could be checked). */
    val pagesChecked: Boolean = false
  )

  /** Text of the official pages the search used (at most 3), for checking the benefits. */
  private suspend fun pageTexts(sources: List<Pair<String, String>>): String =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      sources.mapNotNull { it.second.takeIf { u -> u.startsWith("https://") } }.distinct().take(3).mapNotNull { url ->
        runCatching {
          val (code, body) = fetcher.execute("GET", url, mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 14) Mobile", "Accept-Language" to "ko"), null)
          if (code in 200..299) BenefitVerifier.htmlToText(body.take(800_000)) else null
        }.getOrNull()
      }.joinToString("\n")
    }

  /**
   * Card products the user may mean by [query] ("신한 에코" → "신한카드 Eco Pick" …), best first,
   * so the search runs on the exact card. Empty when the AI knows none.
   */
  suspend fun candidates(query: String): List<String> {
    val prompt = "한국에서 발급되는 신용·체크카드 중 사용자가 '${query.trim().take(60)}'(이)라고 부를 만한 카드 상품의 정확한 이름을 가장 그럴듯한 순서로 최대 6개 적어 주세요. " +
      "카드사 이름을 앞에 붙여 주세요 (예: 신한카드 Deep Dream, 삼성카드 taptap O). 실제로 없는 카드는 만들지 마세요."
    val schema = JSONObject().put("type", "OBJECT").put("properties", JSONObject()
      .put("cards", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))))
      .put("required", JSONArray(listOf("cards")))
    val json = JSONObject(ai.completeJson(prompt, schema, """{"cards":["신한카드 Deep Dream"]}"""))
    val arr = json.optJSONArray("cards") ?: return emptyList()
    return (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.length in 3..40 }.distinct().take(6)
  }

  /** [read] plus the card's 실적 조건 (search answers describe them). */
  suspend fun readWithConditions(text: String): Pair<List<CardBenefitEntity>, Conditions?> {
    val clean = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n").take(MAX_CHARS)
    val prompt = buildString {
      appendLine("다음은 한국 신용/체크카드의 혜택 안내 글입니다.")
      appendLine(RULES)
      appendLine(CONDITION_RULES)
      appendLine()
      appendLine("=== 혜택 안내 글 ===")
      append(clean)
    }
    val json = JSONObject(ai.completeJson(prompt, schemaWithConditions(), FULL_SHAPE))
    return parse(json.optJSONArray("benefits")) to parseConditions(json)
  }

  /**
   * Searches the web for [cardName]'s benefits (card company product page, card comparison sites)
   * and turns the answer into drafts. Null when the AI provider can't search the web.
   */
  suspend fun search(cardName: String): Searched? {
    val name = cardName.trim().take(60)
    val web = ai.searchWeb(
      """
      한국 카드 상품 "$name"의 혜택을 웹에서 찾아 자세히 정리해 주세요.
      반드시 카드사 공식 홈페이지의 상품 안내만 근거로 쓰세요 (${OFFICIAL_SITES.joinToString(", ")}).
      카드 비교 사이트, 블로그, 카페, 뉴스, 쇼핑몰의 내용은 쓰지 마세요. 공식 홈페이지에서 찾지 못하면 "찾지 못함"이라고만 답하세요.
      혜택마다: 대상(업종·가맹점), 할인·적립·캐시백 비율이나 금액, 건당·일·월 한도, 필요한 전월 실적 구간(구간별로 다르면 모두), 제외 조건.
      그리고 "전월 실적에서 제외되는 이용" 목록(예: 관리비, 세금, 상품권, 무이자 할부 등)도 빠짐없이 적어 주세요.
      연회비, 포인트 전환, 라운지 같은 결제 할인·적립이 아닌 서비스는 빼 주세요.
      같은 이름의 카드가 여러 개면 가장 흔한 것을 고르고 첫 줄에 정확한 카드 이름을 적어 주세요. 단종된 카드면 그렇다고 적어 주세요.
      찾지 못하면 "찾지 못함"이라고만 답하세요.
      """.trimIndent()
    )
    // Without web search (another AI answered, or no Gemini) nothing is made up from memory.
    if (web == null) return Searched(emptyList(), emptyList(), officialMissing = true, noWebSearch = true)
    val (answer, sources) = web
    // Only answers that cite a card company's own site are used.
    val official = sources.filter { isOfficial(it) }
    if (answer.contains("찾지 못함") && answer.length < 40) return Searched(emptyList(), official, officialMissing = true)
    if (official.isEmpty()) return Searched(emptyList(), sources, officialMissing = true)
    val (drafts, conditions) = readWithConditions(answer)
    // Checked against the official pages themselves: a benefit counts only if its figures are there.
    val pages = pageTexts(official)
    val verified = if (pages.isBlank()) emptySet() else drafts.indices.filter { BenefitVerifier.isVerified(drafts[it], pages) }.toSet()
    return Searched(drafts, official, conditions = conditions, verified = verified, pagesChecked = pages.isNotBlank())
  }

  companion object {
    private const val MAX_CHARS = 15_000

    /** Card companies' own sites: the only sources benefit searches may use. */
    val OFFICIAL_SITES = listOf(
      "shinhancard.com", "kbcard.com", "samsungcard.com", "hyundaicard.com", "lottecard.co.kr", "hanacard.co.kr",
      "wooricard.com", "card.nonghyup.com", "bccard.com", "ibk.co.kr", "citibank.co.kr", "kbanknow.com",
      "kakaobank.com", "tossbank.com", "suhyup-bank.com", "dgb.co.kr", "busanbank.co.kr", "knbank.co.kr", "kjbank.com", "jbbank.co.kr", "jejubank.co.kr", "epostbank.go.kr", "mgcard.co.kr", "shinhan.com"
    )
    private val OFFICIAL_NAMES = Regex("신한카드|KB국민카드|국민카드|삼성카드|현대카드|롯데카드|하나카드|우리카드|NH농협카드|농협카드|BC카드|비씨카드|IBK기업은행|씨티카드|카카오뱅크|토스뱅크")

    /** A search source is the card company's own page (the title is usually the site's name). */
    fun isOfficial(source: Pair<String, String>): Boolean {
      val (title, url) = source
      val text = "$title $url".lowercase()
      if (OFFICIAL_SITES.any { text.contains(it) }) return true
      // Grounding links are redirects named after the site: accept a card company name, not blogs etc.
      return OFFICIAL_NAMES.containsMatchIn(title) && !Regex("blog|tistory|naver|daum|cafe|고릴라|gorilla|news|뉴스", RegexOption.IGNORE_CASE).containsMatchIn(text)
    }

    private val CATEGORIES = FinanceCategories.categoriesFor(TransactionType.EXPENSE)

    /** Shared with the card statement reader (benefit screens read in the card browser). */
    val RULES = """
      카드 할인·적립·캐시백 혜택을 benefits 배열로 정리해 주세요. 글에 없는 혜택은 만들지 마세요.
      - title: 짧은 이름 (예: "스타벅스 10% 할인", "편의점 건당 500원")
      - category: ${CATEGORIES.joinToString(", ")} 중 가장 알맞은 하나. 모든 가맹점이나 알 수 없으면 빈 문자열
      - merchants: 특정 가맹점(브랜드)에만 적용되면 쉼표로 구분한 가맹점 이름 (예: "스타벅스,투썸플레이스"), 아니면 빈 문자열
      - kind: 결제 금액의 %면 "PERCENT", 건당 정해진 금액이면 "FIXED"
      - value: PERCENT면 퍼센트 숫자(10% → 10, 0.5% → 0.5), FIXED면 원 단위 금액
      - monthlyCap: 월 할인·적립 한도(원), 없으면 0. 실적 구간별로 다르면 가장 낮은 구간 기준
      - minPerformance: 혜택에 필요한 전월 실적(원), 없으면 0. 구간이 여러 개면 가장 낮은 구간
      - minAmount: 최소 결제 금액(원) 조건, 없으면 0
      - 연회비, 포인트 전환, 서비스(라운지, 발레파킹 등)처럼 결제 할인·적립이 아닌 것은 빼 주세요.
    """.trimIndent()

    val CONDITION_RULES = """
      카드의 실적 조건도 함께 적어 주세요:
      - performanceTarget: 혜택을 받기 위한 전월 실적 기준 중 가장 낮은 구간(원), 없거나 모르면 0
      - excludedFromPerformance: 전월 실적에서 빠지는 이용을 짧은 단어로 (예: "관리비","세금","상품권","무이자할부","대학등록금"), 없으면 빈 배열
    """.trimIndent()

    private const val FULL_SHAPE =
      """{"benefits":[{"title":"이름","category":"","merchants":"","kind":"PERCENT","value":10,"monthlyCap":0,"minPerformance":0,"minAmount":0}],"performanceTarget":300000,"excludedFromPerformance":["관리비","세금"]}"""

    private fun schemaWithConditions(): JSONObject = JSONObject().put("type", "OBJECT").put("properties", JSONObject()
      .put("benefits", JSONObject().put("type", "ARRAY").put("items", itemSchema()))
      .put("performanceTarget", JSONObject().put("type", "INTEGER"))
      .put("excludedFromPerformance", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))))
      .put("required", JSONArray(listOf("benefits")))

    /** 실적 조건 from the AI answer: a sane target and short distinct words. */
    fun parseConditions(json: JSONObject): Conditions? {
      val target = json.optLong("performanceTarget", 0L).takeIf { it in 10_000..10_000_000 } ?: 0L
      val arr = json.optJSONArray("excludedFromPerformance")
      val excluded = if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it).trim() }
        .map { it.replace(Regex("\\s*(이용|금액|결제|납부)$"), "") }
        .filter { it.length in 2..12 }.distinct().take(15)
      return Conditions(target, excluded).takeIf { !it.isEmpty }
    }

    const val ITEM_SHAPE =
      """{"title":"이름","category":"카테고리 또는 빈 문자열","merchants":"가맹점,가맹점","kind":"PERCENT","value":10,"monthlyCap":0,"minPerformance":0,"minAmount":0}"""

    fun itemSchema(): JSONObject = JSONObject().put("type", "OBJECT").put("properties", JSONObject()
      .put("title", JSONObject().put("type", "STRING"))
      .put("category", JSONObject().put("type", "STRING"))
      .put("merchants", JSONObject().put("type", "STRING"))
      .put("kind", JSONObject().put("type", "STRING").put("enum", JSONArray(listOf("PERCENT", "FIXED"))))
      .put("value", JSONObject().put("type", "NUMBER"))
      .put("monthlyCap", JSONObject().put("type", "INTEGER"))
      .put("minPerformance", JSONObject().put("type", "INTEGER"))
      .put("minAmount", JSONObject().put("type", "INTEGER")))
      .put("required", JSONArray(listOf("title", "kind", "value")))

    private fun schema(): JSONObject = JSONObject().put("type", "OBJECT").put("properties", JSONObject()
      .put("benefits", JSONObject().put("type", "ARRAY").put("items", itemSchema())))
      .put("required", JSONArray(listOf("benefits")))

    /** Validates the AI answer; drops items that can't be used. accountId is set when saving. */
    fun parse(array: JSONArray?): List<CardBenefitEntity> {
      if (array == null) return emptyList()
      val seen = mutableSetOf<String>()
      return (0 until array.length()).mapNotNull { array.optJSONObject(it) }.mapNotNull { o ->
        val kind = if (o.optString("kind").equals("FIXED", ignoreCase = true)) BenefitKind.FIXED else BenefitKind.PERCENT
        val raw = o.optDouble("value", 0.0).takeIf { !it.isNaN() } ?: 0.0
        val value = when (kind) {
          BenefitKind.PERCENT -> raw.takeIf { it > 0 && it <= 100 }?.let { (it * 100).roundToLong() }
          BenefitKind.FIXED -> raw.roundToLong().takeIf { it > 0 }
        } ?: return@mapNotNull null
        val category = o.optString("category").trim().takeIf { it in CATEGORIES }
        val merchants = o.optString("merchants").split(',', '/', '·').map { it.trim() }.filter { it.isNotEmpty() }
          .distinct().take(10).joinToString(",")
        val title = o.optString("title").trim().ifEmpty {
          val target = merchants.substringBefore(',').ifEmpty { category ?: "전체" }
          if (kind == BenefitKind.PERCENT) "$target ${if (raw % 1.0 == 0.0) raw.toLong() else raw}% 혜택" else "$target 건당 ${value}원"
        }.take(30)
        if (!seen.add(title.replace(" ", ""))) return@mapNotNull null
        CardBenefitEntity(
          accountId = 0,
          title = title,
          category = category,
          merchantKeywords = merchants,
          kind = kind,
          value = value,
          monthlyCap = o.optLong("monthlyCap", 0L).coerceAtLeast(0),
          minPerformance = o.optLong("minPerformance", 0L).coerceAtLeast(0),
          minAmount = o.optLong("minAmount", 0L).coerceAtLeast(0)
        )
      }
    }
  }
}

/**
 * Checks AI-read benefits against the source text: a benefit is verified only when its rate or
 * amount ("10%", "2,500원") and, for a shop benefit, one of its shops appear in the text.
 */
object BenefitVerifier {
  fun isVerified(b: CardBenefitEntity, text: String): Boolean {
    val flat = text.replace(Regex("\\s+"), "")
    val valueOk = when (b.kind) {
      BenefitKind.PERCENT -> {
        val v = b.value / 100.0
        val num = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString().trimEnd('0')
        Regex("(?<![0-9.])${Regex.escape(num)}%").containsMatchIn(flat)
      }
      BenefitKind.FIXED -> {
        val plain = b.value.toString()
        val comma = "%,d".format(b.value)
        flat.contains("${comma}원") || flat.contains("${plain}원") || (b.value % 10_000 == 0L && flat.contains("${b.value / 10_000}만원"))
      }
    }
    if (!valueOk) return false
    val shops = b.merchantKeywords.split(',').map { it.replace(" ", "") }.filter { it.length >= 2 }
    return shops.isEmpty() || shops.any { flat.contains(it, ignoreCase = true) }
  }

  /** Visible text of an HTML page (scripts and tags removed). */
  fun htmlToText(html: String): String = html
    .replace(Regex("(?is)<(script|style|noscript)[^>]*>.*?</\\1>"), " ")
    .replace(Regex("(?s)<[^>]+>"), " ")
    .replace("&nbsp;", " ").replace("&amp;", "&").replace("&#37;", "%")
    .replace(Regex("\\s+"), " ")
}
