package com.moneyflow.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.domain.capture.CaptureLogEntry
import com.moneyflow.ui.theme.AccentGreenText
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.ui.theme.TossBlueContainer
import com.moneyflow.ui.theme.TossBlueText

/** 출처별 상태 (시안 CaptureStart): 꺼짐 → 권한 필요 → 기다리는 중 → 기록 성공. */
enum class CaptureSourceState(val label: String) { OFF("꺼짐"), NEED_PERMISSION("권한 필요"), WAITING("첫 알림 기다리는 중"), RECORDED("기록 성공") }

/**
 * Pure: the state of one source.
 * [on] = the user turned it on, [granted] = the system permission is there,
 * [lastRecorded] = the latest recorded log entry from this source (null if none).
 */
fun captureSourceState(on: Boolean, granted: Boolean, lastRecorded: CaptureLogEntry?): CaptureSourceState = when {
  !on -> CaptureSourceState.OFF
  !granted -> CaptureSourceState.NEED_PERMISSION
  lastRecorded != null -> CaptureSourceState.RECORDED
  else -> CaptureSourceState.WAITING
}

/** The latest recorded entry for a channel ("알림" / "문자"); test entries don't count. */
fun lastRecorded(entries: List<CaptureLogEntry>, channel: String): CaptureLogEntry? =
  entries.filter { it.recorded && it.channel == channel }.maxByOrNull { it.time }

private data class SourceInfo(val name: String, val reads: String, val never: String, val permission: String, val recommended: Boolean = false)

private val NotificationSources = listOf(
  SourceInfo("카드사 앱 알림", "결제 알림의 금액·가게·카드·시각", "다른 앱 알림, 광고, 대화 내용", "알림 접근", recommended = true),
  SourceInfo("카카오 알림톡", "카드사·은행 채널이 보낸 결제·입출금 안내", "친구·단체 대화방", "알림 접근"),
  SourceInfo("은행 입출금 알림", "은행 앱의 입금·출금 금액과 보낸 사람", "잔액 외 계좌 정보, 다른 알림", "알림 접근")
)
private val SmsSource = SourceInfo("문자", "카드사·은행 번호의 결제 문자", "개인 문자, 인증번호 문자", "문자 받기")

/**
 * "결제 자동 기록 시작하기": 처음에는 모두 꺼져 있고, 하나씩 켠다. 카드사 앱 알림부터 추천.
 * 상태는 실제 권한·설정·최근 기록 로그에서 계산한다 (권한 버튼만 눌렀다고 '연결됨'이라 하지 않는다).
 */
@Composable
fun CaptureStartGuide(
  notificationOn: Boolean,
  notificationGranted: Boolean,
  smsOn: Boolean,
  smsGranted: Boolean,
  entries: List<CaptureLogEntry>
) {
  val notiState = captureSourceState(notificationOn, notificationGranted, lastRecorded(entries, "알림"))
  val smsState = captureSourceState(smsOn, smsGranted, lastRecorded(entries, "문자"))
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardSurface).padding(20.dp).testTag("capture_start_guide"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Text("결제 자동 기록 시작하기", modifier = Modifier.semantics { heading() }, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900)
    Text(
      "처음에는 모두 꺼져 있어요. 무엇을 읽는지 보고 하나씩 켜세요. 카드사 앱 알림부터 켜는 걸 추천해요. 읽은 내용은 휴대폰 밖으로 나가지 않아요.",
      fontSize = 14.sp, lineHeight = 20.sp, color = Gray700
    )
    NotificationSources.forEach { SourceCard(it, notiState, lastRecorded(entries, "알림")) }
    SourceCard(SmsSource, smsState, lastRecorded(entries, "문자"))
    Text(
      "카드사 앱 알림·카카오 알림톡·은행 알림은 아래 '알림 자동 기록' 하나로 함께 켜고 꺼요. 문자는 '문자(SMS) 자동 기록'에서 켜요.",
      fontSize = 14.sp, lineHeight = 20.sp, color = Gray700
    )
  }
}

@Composable
private fun SourceCard(info: SourceInfo, state: CaptureSourceState, last: CaptureLogEntry?) {
  val shape = RoundedCornerShape(16.dp)
  Column(
    Modifier.fillMaxWidth().clip(shape).border(1.dp, if (info.recommended) TossBlue else Gray200, shape).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(info.name, modifier = Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Gray900)
      if (info.recommended) Pill("추천", TossBlueContainer, TossBlueText)
      Pill(state.label, if (state == CaptureSourceState.RECORDED) Color.Transparent else Gray100,
        if (state == CaptureSourceState.RECORDED) AccentGreenText else Gray700)
    }
    Line("읽는 것", info.reads)
    Line("안 읽어요", info.never)
    Line("필요 권한", info.permission)
    if (state == CaptureSourceState.RECORDED && last != null) Line("최근 기록", last.result)
  }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color) {
  Text(
    text,
    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 10.dp, vertical = 2.dp),
    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = fg
  )
}

@Composable
private fun Line(label: String, value: String) {
  Row {
    Text(label, modifier = Modifier.padding(end = 8.dp), fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
    Text(value, fontSize = 14.sp, lineHeight = 20.sp, color = Gray900)
  }
}
