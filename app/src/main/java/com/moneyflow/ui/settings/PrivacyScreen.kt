package com.moneyflow.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900

/** 개인정보 처리방침: 앱이 무엇을 어디에 저장하고, 무엇을 밖으로 보내는지. 서버가 없는 앱이라 짧다. */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
  SettingsScaffold(title = "개인정보 처리방침", onBack = onBack) {
    PrivacyItems.forEach { (title, body) ->
      SettingsSection(title) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
          body.forEach { line ->
            Text("• $line", style = MaterialTheme.typography.bodyLarge, color = Gray700, modifier = Modifier.padding(vertical = 3.dp))
          }
        }
      }
    }
    Text(
      "머니플로우는 회원 가입이 없고, 우리 회사 서버로 보내는 데이터가 없어요.",
      style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Gray900,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
    )
  }
}

internal val PrivacyItems: List<Pair<String, List<String>>> = listOf(
  "이 휴대폰에 저장하는 것" to listOf(
    "거래·계좌·예산 기록은 이 휴대폰 안에 암호화해 저장해요.",
    "백업·가족 비밀번호는 휴대폰의 보안 저장소 키로 암호화해 보관하고, 앱 잠금 확인 뒤에만 보여 줘요."
  ),
  "결제 자동 기록" to listOf(
    "켠 경우에만 카드·은행 앱 알림과 문자에서 결제 금액·가게·시각을 읽어요.",
    "읽은 알림 원문은 저장하지 않아요. 기록이 왜 됐는지·안 됐는지 보여 주려고 최근 몇 건의 짧은 미리보기(숫자는 가림)만 이 휴대폰에 남기고, 밖으로 보내지 않아요."
  ),
  "밖으로 보내는 경우" to listOf(
    "AI 카테고리 추천을 켜면, 메모(가게 이름)만 내가 고른 AI 서비스로 보내요. 금액·계좌는 보내지 않아요.",
    "구글 드라이브 백업·가족 합산을 켜면, 비밀번호로 잠근 백업 파일을 내가 고른 드라이브 폴더에 올려요.",
    "카드사 가져오기는 카드사 홈페이지에 직접 로그인해요. 로그인 정보는 앱에 저장하지 않아요."
  ),
  "가족과 함께 보는 것" to listOf(
    "가족 합산을 켜면 서로의 수입·지출 내역과 카테고리를 봐요. 계좌 사이 이체는 빼요.",
    "가족 기록은 보기 전용이고, 내 가계부에는 섞이지 않아요."
  ),
  "지우기" to listOf(
    "앱을 지우면 이 휴대폰의 기록이 모두 지워져요. 드라이브에 올린 파일은 드라이브에서 직접 지워 주세요."
  )
)
