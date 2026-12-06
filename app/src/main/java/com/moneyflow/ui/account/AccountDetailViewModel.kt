package com.moneyflow.ui.account

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.LedgerResult
import com.moneyflow.ui.common.UserMessageBus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

const val ARG_ACCOUNT_ID = "accountId"

data class AccountDetailUiState(
  val account: AccountEntity? = null,
  val transactions: List<TransactionEntity> = emptyList(),
  val otherAccounts: List<AccountEntity> = emptyList(),
  /** Last "실적" read from the card company's site (card accounts). */
  val cardPerformance: com.moneyflow.data.repository.CardPerformance? = null,
  /** Next bill read from the card company's screen or its 청구 안내 message. */
  val cardBill: com.moneyflow.domain.card.CardBill? = null,
  val cardProfile: com.moneyflow.data.model.CardProfileEntity? = null,
  val cardBenefits: List<com.moneyflow.data.model.CardBenefitEntity> = emptyList(),
  val cardStatus: com.moneyflow.domain.card.CardStatus? = null,
  val isLoading: Boolean = true
)

/** "AI로 혜택 등록" progress. */
sealed interface BenefitReadState {
  data object Idle : BenefitReadState
  data object Loading : BenefitReadState
  data class Done(
    val drafts: List<com.moneyflow.data.model.CardBenefitEntity>,
    /** Web pages the search used (title, address); empty for pasted text. */
    val sources: List<Pair<String, String>> = emptyList(),
    /** 실적 조건 found with the benefits (web search). */
    val conditions: com.moneyflow.domain.card.BenefitReader.Conditions? = null,
    /** Drafts whose figures appear in the source (official page or pasted text); null = not checked. */
    val verified: Set<Int>? = null
  ) : BenefitReadState
  data class Failed(val message: String, val retryName: String? = null) : BenefitReadState
  /** "이 카드가 맞나요?": card products matching what the user typed. */
  data class Candidates(val query: String, val names: List<String>) : BenefitReadState
}

sealed interface AccountEvent {
  data object Deleted : AccountEvent
  /** Deletion needs confirmation because the account is in use. */
  data class ConfirmDeleteRelated(val message: String) : AccountEvent
  data class Error(val message: String) : AccountEvent
}

@HiltViewModel
class AccountDetailViewModel @Inject constructor(
  savedState: SavedStateHandle,
  private val ledger: LedgerRepository,
  settings: com.moneyflow.data.repository.SettingsRepository,
  private val cards: com.moneyflow.data.repository.CardRepository,
  private val benefitReader: com.moneyflow.domain.card.BenefitReader,
  private val messages: UserMessageBus,
  @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context
) : ViewModel() {
  private val accountId: Long = checkNotNull(savedState.get<Long>(ARG_ACCOUNT_ID))

  val uiState: StateFlow<AccountDetailUiState> = combine(
    ledger.observeAccount(accountId),
    ledger.observeAccountTransactions(accountId),
    ledger.accounts,
    settings.settings,
    kotlinx.coroutines.flow.combine(cards.observeProfile(accountId), cards.observeBenefits(accountId), cards.statuses) { p, b, st ->
      Triple(p, b, st.firstOrNull { it.accountId == accountId })
    }
  ) { account, txs, all, s, card ->
    AccountDetailUiState(
      account, txs, all.filter { it.id != accountId }, s.cardPerformance[accountId],
      cardBill = s.cardBills[accountId],
      cardProfile = card.first, cardBenefits = card.second, cardStatus = card.third, isLoading = false
    )
  }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountDetailUiState())

  /** AI provider name when AI is set up (enables "AI로 혜택 등록"), else null. */
  val aiLabel: StateFlow<String?> = settings.settings
    .map { if (it.isAiReady) it.aiProvider.label else null }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Whether "검색해서 가져오기" works (Gemini's Google Search). */
  val canSearchBenefits: StateFlow<Boolean> = settings.settings
    .map { it.isAiReady && it.aiProvider == com.moneyflow.ai.AiProvider.GEMINI }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

  private val _benefitRead = MutableStateFlow<BenefitReadState>(BenefitReadState.Idle)
  val benefitRead: StateFlow<BenefitReadState> = _benefitRead.asStateFlow()
  private var benefitJob: Job? = null

  private val _events = Channel<AccountEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  fun update(updated: AccountEntity, balanceShownWhenEditing: Long? = null) = viewModelScope.launch {
    when (val r = ledger.updateAccount(updated.copy(id = accountId), balanceShownWhenEditing)) {
      LedgerResult.Ok -> messages.show("계좌 정보를 수정했어요.")
      is LedgerResult.Rejected -> _events.send(AccountEvent.Error(r.reason))
    }
  }

  fun toggleFavorite() = viewModelScope.launch {
    ledger.toggleFavorite(accountId)
  }

  /** First call without [deleteRelated]; if the account is in use the UI is asked to confirm. */
  fun delete(deleteRelated: Boolean = false) = viewModelScope.launch {
    val name = uiState.value.account?.name ?: return@launch
    when (val r = ledger.deleteAccount(accountId, deleteRelated)) {
      LedgerResult.Ok -> {
        messages.show("'$name' 계좌를 삭제했어요.")
        _events.send(AccountEvent.Deleted)
      }
      is LedgerResult.Rejected -> _events.send(
        AccountEvent.ConfirmDeleteRelated("${r.reason}\n함께 삭제하면 관련 거래가 지워지고 다른 계좌 잔액도 되돌려집니다.")
      )
    }
  }

  fun saveCardProfile(target: Long, cycleStartDay: Int, excludedCategories: Set<String>, excludedKeywords: String) = viewModelScope.launch {
    if (target <= 0) {
      cards.deleteProfile(accountId)
      messages.show("실적 관리를 껐어요.")
    } else {
      cards.saveProfile(
        com.moneyflow.data.model.CardProfileEntity(
          accountId, target, cycleStartDay.coerceIn(1, 28), excludedCategories.joinToString(","),
          excludedKeywords.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
        )
      )
      messages.show("실적 조건을 저장했어요.")
    }
  }

  fun saveBenefit(benefit: com.moneyflow.data.model.CardBenefitEntity) = viewModelScope.launch {
    cards.saveBenefit(benefit.copy(accountId = accountId))
    messages.show("'${benefit.title}' 혜택을 저장했어요.")
  }

  fun deleteBenefit(benefit: com.moneyflow.data.model.CardBenefitEntity) = viewModelScope.launch {
    cards.deleteBenefit(benefit)
    messages.show("'${benefit.title}' 혜택을 삭제했어요.")
  }

  /** Reads benefit text (pasted from the card company's benefit page) with AI. */
  fun readBenefits(text: String) {
    if (text.isBlank() || _benefitRead.value == BenefitReadState.Loading) return
    benefitJob?.cancel()
    _benefitRead.value = BenefitReadState.Loading
    benefitJob = viewModelScope.launch {
      _benefitRead.value = try {
        val drafts = benefitReader.read(text)
        if (drafts.isEmpty()) BenefitReadState.Failed("글에서 할인·적립 혜택을 찾지 못했어요. 혜택 안내 부분을 복사해 다시 시도해 주세요.")
        else BenefitReadState.Done(drafts, verified = drafts.indices.filter { com.moneyflow.domain.card.BenefitVerifier.isVerified(drafts[it], text) }.toSet())
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        BenefitReadState.Failed(com.moneyflow.util.UserErrors.message(e, "AI가 혜택을 읽지 못했어요."))
      }
    }
  }

  /** Step 1 of 혜택 찾기: which exact card is meant (the user picks, then [searchBenefits]). */
  fun findCardCandidates(query: String) {
    if (query.isBlank() || _benefitRead.value == BenefitReadState.Loading) return
    benefitJob?.cancel()
    _benefitRead.value = BenefitReadState.Loading
    benefitJob = viewModelScope.launch {
      _benefitRead.value = try {
        val names = benefitReader.candidates(query)
        BenefitReadState.Candidates(query.trim(), names)
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: com.moneyflow.ai.AiBusyException) {
        BenefitReadState.Failed(com.moneyflow.util.UserErrors.message(e, "AI 사용 한도를 넘었어요."), retryName = query.trim())
      } catch (e: Exception) {
        // Can't list cards: search with the name as typed.
        BenefitReadState.Candidates(query.trim(), emptyList())
      }
    }
  }

  /** Searches the web for the card product's benefits (Gemini only). */
  fun searchBenefits(cardName: String) {
    if (cardName.isBlank() || _benefitRead.value == BenefitReadState.Loading) return
    benefitJob?.cancel()
    _benefitRead.value = BenefitReadState.Loading
    benefitJob = viewModelScope.launch {
      _benefitRead.value = try {
        val found = benefitReader.search(cardName)
        when {
          found == null -> BenefitReadState.Failed("AI 설정을 먼저 해 주세요.")
          found.noWebSearch -> BenefitReadState.Failed(
            "지금은 웹 검색(Gemini)을 쓸 수 없어 카드사 공식 홈페이지를 확인할 수 없어요 (한도 초과 등). 확인되지 않은 정보는 넣지 않아요.",
            retryName = cardName.trim()
          )
          found.drafts.isEmpty() && found.officialMissing -> BenefitReadState.Failed("'${cardName.trim()}'의 혜택을 카드사 공식 홈페이지에서 찾지 못했어요. 카드 이름을 카드사 안내와 똑같이 (예: 신한카드 Deep Dream) 넣거나, 카드사 앱의 혜택 안내를 복사해 아래에 붙여 넣어 주세요.")
          found.drafts.isEmpty() -> BenefitReadState.Failed("'${cardName.trim()}'의 혜택을 찾지 못했어요. 카드 이름을 정확히 (예: 신한카드 Deep Dream) 입력해 주세요.")
          else -> BenefitReadState.Done(found.drafts, found.sources, found.conditions, verified = if (found.pagesChecked) found.verified else emptySet())
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: com.moneyflow.ai.AiBusyException) {
        BenefitReadState.Failed(com.moneyflow.util.UserErrors.message(e, "AI 사용 한도를 넘었어요."), retryName = cardName.trim())
      } catch (e: Exception) {
        BenefitReadState.Failed(com.moneyflow.util.UserErrors.message(e, "검색하지 못했어요."))
      }
    }
  }

  /** AI limit reached: search again by itself later and register what it finds. */
  fun searchBenefitsLater(cardName: String) {
    com.moneyflow.work.BenefitSearchWorker.schedule(appContext, accountId, cardName)
    _benefitRead.value = BenefitReadState.Idle
    messages.show("한도가 풀리면 '$cardName' 혜택과 실적 조건을 자동으로 찾아 등록하고 알림으로 알려 드릴게요.")
  }

  fun closeBenefitRead() {
    benefitJob?.cancel()
    _benefitRead.value = BenefitReadState.Idle
  }

  fun addBenefits(
    drafts: List<com.moneyflow.data.model.CardBenefitEntity>, setTarget: Boolean,
    conditions: com.moneyflow.domain.card.BenefitReader.Conditions? = null
  ) = viewModelScope.launch {
    _benefitRead.value = BenefitReadState.Idle
    if (drafts.isEmpty() && conditions == null) return@launch
    val text = if (drafts.isEmpty()) "" else com.moneyflow.ui.cardimport.benefitMessage(cards.addBenefits(accountId, drafts, setTarget && conditions == null))
    val saved = conditions?.let { cards.applyConditions(accountId, it) }
    messages.show(listOfNotNull(text.ifEmpty { null }, saved?.let { "실적 조건도 저장했어요: $it." }).joinToString(" "))
  }

  fun transfer(to: AccountEntity, amount: Long, memo: String) = viewModelScope.launch {
    val from = uiState.value.account ?: return@launch
    runCatching { ledger.transfer(from, to, amount, memo) }
      .onSuccess { messages.show("${to.name}(으)로 이체를 기록했어요.") }
      .onFailure { _events.send(AccountEvent.Error(com.moneyflow.util.UserErrors.message(it, "이체하지 못했어요."))) }
  }
}
