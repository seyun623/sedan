package com.moneyflow.ui.settings

import com.moneyflow.ui.theme.Gray900

import androidx.compose.foundation.layout.width

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import com.moneyflow.ai.AiProvider
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.ui.common.ConfirmDialog
import com.moneyflow.ui.theme.AccentGreen
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.AccentGreenText

/** AI settings: choose a provider, register its API key, pick a model. */
@Composable
fun AiSettingsScreen(
  onBack: () -> Unit,
  viewModel: AiSettingsViewModel = hiltViewModel()
) {
  val context = LocalContext.current
  val s by viewModel.settings.collectAsStateWithLifecycle()
  val check by viewModel.check.collectAsStateWithLifecycle()
  // The key typed by the user is kept only in memory (never in saved state).
  var keyInput by remember { mutableStateOf("") }
  var urlInput by rememberSaveable(s.aiCustomBaseUrl) { mutableStateOf(s.aiCustomBaseUrl) }
  var modelQuery by rememberSaveable { mutableStateOf("") }
  var freeOnly by rememberSaveable { mutableStateOf(true) }
  val provider = s.aiProvider
  fun openUrl(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
  var showConsent by rememberSaveable { mutableStateOf(false) }
  var confirmRemove by rememberSaveable { mutableStateOf(false) }

  SettingsScaffold(title = "AI 설정", onBack = onBack) {
    if (check.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = TossBlue)

    SettingsSection("AI 카테고리 추천") {
      SettingsSwitchItem(
        title = "AI 추천 사용",
        subtitle = if (s.hasAiKey) "거래 입력 화면에서 메모를 보고 카테고리를 추천해요" else "먼저 아래에서 API 키를 등록해 주세요",
        checked = s.aiEnabled && s.hasAiKey,
        enabled = s.hasAiKey,
        icon = Icons.Filled.AutoAwesome,
        onCheckedChange = { on -> if (on) showConsent = true else viewModel.setEnabled(false) },
        modifier = Modifier.testTag("ai_enabled_switch")
      )
    }

    SettingsSection("분석 문장") {
      SettingsSwitchItem(
        title = "분석 문장을 AI로 다듬기",
        subtitle = (if (s.isAiReady) "" else "먼저 위에서 AI 추천을 켜 주세요.\n") +
          "분석 탭의 답을 AI가 더 자연스러운 문장으로 써요. 합계 숫자와 카테고리 이름만 보내고, 가게 이름·메모는 보내지 않아요. 질문마다 하루 3번까지만 물어봐요. 끄면 같은 내용을 '자동 분석'으로 보여 드려요.",
        checked = s.analysisAiPolish && s.isAiReady,
        enabled = s.isAiReady,
        icon = Icons.Filled.AutoAwesome,
        onCheckedChange = { viewModel.setAnalysisPolish(it) },
        modifier = Modifier.testTag("ai_analysis_polish_switch")
      )
    }

    SettingsSection("AI 서비스 선택") {
      AiProvider.entries.forEach { p ->
        SettingsRadioItem(
          title = p.label + if (s.aiKeysEncrypted.containsKey(p)) " · 키 등록됨" else "",
          subtitle = p.description + "\n" + aiDataNote(p),
          selected = p == provider,
          onSelect = { if (p != provider) { keyInput = ""; modelQuery = ""; viewModel.selectProvider(p) } }
        )
      }
    }

    SettingsSection("${provider.label} API 키") {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (provider == AiProvider.CUSTOM) {
          OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it.trim() },
            label = { Text("API 주소 (예: https://내서버/v1)") },
            singleLine = true,
            isError = urlInput.isNotEmpty() && !urlInput.startsWith("https://"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth().testTag("ai_url_input")
          )
          Spacer(Modifier.height(8.dp))
        }
        Text(
          if (s.hasAiKey) "API 키가 등록되어 있어요 (기기에 암호화되어 저장)" else "${provider.label}에서 발급한 API 키를 입력하세요.",
          style = MaterialTheme.typography.bodyMedium,
          color = if (s.hasAiKey) AccentGreenText else Gray600
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
          value = keyInput,
          onValueChange = { keyInput = it.trim() },
          label = { Text(if (s.hasAiKey) "새 API 키로 바꾸기" else "API 키") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          isError = check.error != null,
          supportingText = check.error?.let { { Text(it) } },
          modifier = Modifier.fillMaxWidth().testTag("ai_key_input")
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Button(
            onClick = { viewModel.saveKey(keyInput, urlInput); keyInput = "" },
            enabled = keyInput.length >= 10 && !check.busy,
            colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
            modifier = Modifier.testTag("ai_key_save")
          ) { Text("확인 후 저장", fontWeight = FontWeight.Bold) }
          Spacer(Modifier.weight(1f))
          provider.keyUrl?.let { url -> TextButton(onClick = { openUrl(url) }) { Text("키 발급하러 가기") } }
        }
      }
      if (s.hasAiKey) {
        SettingsItem(
          title = "연결 테스트 / 모델 목록 새로고침",
          icon = Icons.Filled.Refresh,
          enabled = !check.busy,
          showChevron = false,
          onClick = viewModel::refreshModels
        )
        SettingsItem(
          title = "API 키 삭제",
          icon = Icons.Filled.Delete,
          iconTint = AccentRed,
          titleColor = AccentRed,
          showChevron = false,
          onClick = { confirmRemove = true }
        )
      }
    }

    if (s.hasAiKey) {
      val backupCheck by viewModel.backupCheck.collectAsStateWithLifecycle()
      val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
      var backupInput by rememberSaveable { mutableStateOf("") }
      val candidates = listOf(AiProvider.GROQ, AiProvider.OPENROUTER, AiProvider.GEMINI).filter { it != provider }
      SettingsSection("예비 AI · 한도 초과 시 자동 전환") {
        SettingsSwitchItem(
          title = "예비 AI로 자동 전환",
          subtitle = if (s.aiBackups.isEmpty()) "아래에서 Groq 키를 넣으면 켜져요. ${provider.label} 한도가 차면 예비 AI가 대신 처리해요"
          else "${provider.label} → ${s.aiBackups.joinToString(" → ") { it.label }} 순서로 넘어가요. 넘어가면 같은 내용이 그 서비스로 전송돼요",
          checked = s.aiBackupEnabled,
          icon = Icons.Filled.AutoAwesome,
          onCheckedChange = viewModel::setBackupEnabled,
          modifier = Modifier.testTag("ai_backup_switch")
        )
        candidates.forEach { p ->
          val has = !s.aiKeysEncrypted[p].isNullOrBlank()
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Column(Modifier.weight(1f)) {
              Text(p.label + if (p == AiProvider.GROQ) " (추천)" else if (p == AiProvider.OPENROUTER) " (선택)" else "", fontWeight = FontWeight.SemiBold)
              Text(
                if (has) "✅ 키 등록됨 · ${s.aiModelFor(p)}" else "키 없음",
                style = MaterialTheme.typography.bodySmall, color = if (has) AccentGreenText else Gray600
              )
            }
            if (has) TextButton(onClick = { viewModel.removeBackupKey(p) }) { Text("삭제", color = AccentRedText) }
            else p.keyUrl?.let { url -> TextButton(onClick = { openUrl(url) }, modifier = Modifier.testTag("ai_backup_get_${p.name}")) { Text("키 받으러 가기") } }
          }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
          Text(
            "키 받는 법 (Groq): '키 받으러 가기' → 구글 계정으로 로그인 → Create API Key → 이름 아무거나 → 키 복사 → 이 화면으로 돌아와 '복사한 키 넣기'",
            style = MaterialTheme.typography.bodySmall, color = Gray600
          )
          Spacer(Modifier.height(6.dp))
          OutlinedTextField(
            value = backupInput,
            onValueChange = { backupInput = it.trim() },
            label = { Text("예비 AI 키 (어느 서비스 키인지 자동으로 알아봐요)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            isError = backupCheck.error != null,
            supportingText = backupCheck.error?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth().testTag("ai_backup_input")
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
              onClick = {
                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                if (pasted.isNotEmpty()) viewModel.addBackupKey(pasted)
              },
              enabled = !backupCheck.busy,
              colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
              modifier = Modifier.testTag("ai_backup_paste")
            ) { Text("복사한 키 넣기", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { viewModel.addBackupKey(backupInput); backupInput = "" }, enabled = backupInput.length >= 10 && !backupCheck.busy) { Text("입력한 키 저장") }
          }
          if (backupCheck.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = TossBlue)
          Text(
            "예비 AI는 웹 검색이 안 돼서, 카드 혜택은 'AI가 알고 있는 정보'로 찾아요(최신이 아닐 수 있어요). 영수증 사진은 Gemini로만 읽어요.",
            style = MaterialTheme.typography.labelSmall, color = Gray600, modifier = Modifier.padding(top = 6.dp)
          )
        }
      }
    }

    if (s.hasAiKey) {
      SettingsSection("모델 · 현재 ${s.aiModel}") {
        if (check.models.size > 8) {
          OutlinedTextField(
            value = modelQuery,
            onValueChange = { modelQuery = it },
            label = { Text("모델 검색") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
          )
          if (provider != AiProvider.GEMINI) {
            SettingsSwitchItem(title = "무료 모델만 보기 (:free)", checked = freeOnly, onCheckedChange = { freeOnly = it })
          }
        }
        val models = check.models.ifEmpty { listOf(s.aiModel) }
          .filter { modelQuery.isBlank() || it.contains(modelQuery, ignoreCase = true) }
          .filter { !freeOnly || provider == AiProvider.GEMINI || check.models.size <= 8 || it.endsWith(":free") || it == s.aiModel }
          .take(40)
        models.forEach { m ->
          SettingsRadioItem(title = m, selected = m == s.aiModel, onSelect = { viewModel.setModel(m) })
        }
        if (check.models.isEmpty()) {
          Text(
            "\"연결 테스트\"를 누르면 이 키로 쓸 수 있는 모델 목록이 나와요.",
            style = MaterialTheme.typography.bodySmall,
            color = Gray600,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
          )
        }
      }
    }

    run {
      val visionCheck by viewModel.visionCheck.collectAsStateWithLifecycle()
      val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
      SettingsSection("영수증 읽기 · 구글 Vision") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
          Text(
            if (s.visionKeyEncrypted != null) "✅ 구글 Vision 키 등록됨: 휴대폰에서 못 읽은 영수증을 구글 Vision으로 읽어요 (사진이 구글로 전송돼요)"
            else "영수증은 먼저 휴대폰 안에서 읽어요. 구글 Vision 키를 넣으면 휴대폰이 못 읽은 영수증을 더 잘 읽어요 (월 1,000장 무료).",
            style = MaterialTheme.typography.bodySmall, color = if (s.visionKeyEncrypted != null) AccentGreenText else Gray600
          )
          if (s.visionKeyEncrypted == null) {
            Text(
              "키 받는 법: ① '구글 클라우드 열기' → 구글 계정 로그인 → 새 프로젝트 만들기\n" +
                "② 'Cloud Vision API' 검색 → 사용 설정 (처음이면 결제 카드 연결: 월 1,000장까지는 청구되지 않아요)\n" +
                "③ API 및 서비스 → 사용자 인증 정보 → '사용자 인증 정보 만들기' → API 키 → 복사\n" +
                "④ 이 화면으로 돌아와 '복사한 키 넣기'",
              style = MaterialTheme.typography.bodySmall, color = Gray900, modifier = Modifier.padding(top = 6.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
              Button(
                onClick = { clipboard.getText()?.text?.let { viewModel.saveVisionKey(it) } },
                enabled = !visionCheck.busy,
                colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
                modifier = Modifier.testTag("vision_paste")
              ) { Text("복사한 키 넣기", fontWeight = FontWeight.Bold) }
              Spacer(Modifier.width(8.dp))
              TextButton(onClick = { openUrl("https://console.cloud.google.com/apis/library/vision.googleapis.com") }, modifier = Modifier.testTag("vision_open")) { Text("구글 클라우드 열기") }
            }
          } else {
            TextButton(onClick = viewModel::removeVisionKey) { Text("구글 Vision 키 삭제", color = AccentRedText) }
          }
          if (visionCheck.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = TossBlue)
          visionCheck.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AccentRedText) }
        }
      }
    }

    SettingsSection("알아 두세요") {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        listOf(
          "AI 추천을 쓰면 입력한 메모(예: '스타벅스')와 카테고리 목록이 선택한 AI 서비스(${provider.label})로 전송돼요. 금액·계좌·결제 문자 내용은 보내지 않아요.",
          "사용량을 아끼기 위해 예전에 고른 카테고리나 자주 쓰는 가맹점 규칙으로 알 수 있으면 AI를 부르지 않아요.",
          "무료 사용량과 요금 정책은 각 서비스가 정하고 바뀔 수 있어요.",
          "API 키는 서비스별로 이 휴대폰에만 암호화되어 저장되고 백업 파일에는 들어가지 않아요."
        ).forEach {
          Row(Modifier.padding(vertical = 3.dp)) {
            Text("• ", style = MaterialTheme.typography.bodySmall, color = Gray600)
            Text(it, style = MaterialTheme.typography.bodySmall, color = Gray600)
          }
        }
        provider.keyUrl?.let { url ->
          TextButton(onClick = { openUrl(url) }) {
            Text("${provider.label} 키 페이지 열기")
            androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.padding(start = 4.dp))
          }
        }
      }
    }
  }

  if (showConsent) {
    AlertDialog(
      onDismissRequest = { showConsent = false },
      title = { Text("AI 추천을 켤까요?", fontWeight = FontWeight.Bold) },
      text = { Text("거래를 입력할 때 메모 내용이 ${provider.label}(으)로 전송되어 카테고리를 추천받아요. 금액·계좌 정보와 결제 문자 내용은 보내지 않아요.") },
      confirmButton = {
        TextButton(onClick = { showConsent = false; viewModel.setEnabled(true) }) { Text("동의하고 켜기", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showConsent = false }) { Text("취소") } }
    )
  }
  if (confirmRemove) {
    ConfirmDialog(
      title = "API 키를 삭제할까요?",
      message = "AI 추천이 꺼져요. 다시 쓰려면 키를 새로 등록해야 해요.",
      confirmLabel = "삭제",
      onConfirm = viewModel::removeKey,
      onDismiss = { confirmRemove = false }
    )
  }
}


/**
 * Where the text goes and whether it may be used for training, per provider. Only what the
 * provider itself says (OpenRouter's "Free model publication" setting, Gemini's free tier terms);
 * otherwise we tell the user to check the provider's policy instead of guessing.
 */
internal fun aiDataNote(p: AiProvider): String = when (p) {
  AiProvider.GEMINI -> "입력 내용: Google 서버(국외)로 가요 · 무료 등급은 서비스 개선(학습)에 쓰일 수 있어요"
  AiProvider.OPENROUTER -> "입력 내용: 국외 서버로 가요 · 무료 모델은 보낸 내용이 학습·공개에 쓰일 수 있어요"
  AiProvider.GROQ -> "입력 내용: 국외 서버로 가요 · 학습에 쓰이는지는 제공자 정책 확인"
  AiProvider.CUSTOM -> "입력 내용: 직접 넣은 주소의 서버로 가요 · 정책은 그 서버 운영자에게 확인"
}
