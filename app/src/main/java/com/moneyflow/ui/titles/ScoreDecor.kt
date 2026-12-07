package com.moneyflow.ui.titles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.domain.CardFrame
import com.moneyflow.domain.GaugeStyle
import com.moneyflow.domain.ScoreAccent
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlueText

fun ScoreAccent.color(): Color = Color(argb)

/** 살림 점수 게이지 (칭호 보상 모양 포함). 크기는 [modifier]로 정한다 (기본 120×72). */
@Composable
fun StyledScoreGauge(total: Int, style: GaugeStyle, accent: ScoreAccent, modifier: Modifier = Modifier) {
  val t = total.coerceIn(0, 100)
  val track = Gray200
  val fill = accent.color()
  val ratio = t / 100f
  Box(modifier.semantics { contentDescription = "살림 점수 ${total}점, 100점 만점" }, contentAlignment = Alignment.Center) {
    when (style) {
      GaugeStyle.HALF -> Canvas(Modifier.fillMaxSize()) {
        val stroke = 12.dp.toPx()
        val d = minOf(size.width, size.height * 2) - stroke
        val topLeft = Offset((size.width - d) / 2, stroke / 2)
        drawArc(track, 180f, 180f, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(fill, 180f, 180f * ratio, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
      }
      GaugeStyle.RING, GaugeStyle.DOUBLE_RING -> Canvas(Modifier.fillMaxSize()) {
        val stroke = if (style == GaugeStyle.RING) 9.dp.toPx() else 6.dp.toPx()
        val d = minOf(size.width, size.height) - stroke
        val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
        drawArc(track, -90f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
        drawArc(fill, -90f, 360f * ratio, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        if (style == GaugeStyle.DOUBLE_RING) {
          val gap = stroke * 1.8f
          val d2 = d - gap * 2
          val tl2 = Offset(topLeft.x + gap, topLeft.y + gap)
          drawArc(fill.copy(alpha = 0.35f), -90f, 360f, false, tl2, Size(d2, d2), style = Stroke(stroke / 2))
        }
      }
      GaugeStyle.BAR -> Canvas(Modifier.fillMaxSize()) {
        val h = 10.dp.toPx()
        val y = size.height - h
        drawRoundRect(track, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(fill, Offset(0f, y), Size(size.width * ratio, h), CornerRadius(h / 2))
      }
      GaugeStyle.PIGGY -> Canvas(Modifier.fillMaxSize()) {
        val w = size.height * 0.9f
        val left = (size.width - w) / 2
        val r = CornerRadius(14.dp.toPx())
        drawRoundRect(track, Offset(left, 0f), Size(w, size.height), r)
        val fh = size.height * ratio
        drawRoundRect(fill.copy(alpha = 0.55f), Offset(left, size.height - fh), Size(w, fh), r)
      }
      GaugeStyle.STAIRS -> Canvas(Modifier.fillMaxSize()) {
        val n = 5
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        val filled = kotlin.math.ceil(t / 20.0).toInt()
        for (i in 0 until n) {
          val h = size.height * 0.3f + size.height * 0.7f * (i + 1) / n
          drawRoundRect(
            if (i < filled) fill.copy(alpha = 0.6f) else track,
            Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(4.dp.toPx())
          )
        }
      }
      GaugeStyle.NUMBER -> Unit
    }
    val numberSize = if (style == GaugeStyle.NUMBER) 36.sp else 28.sp
    Text(
      buildAnnotatedString {
        withStyle(SpanStyle(fontSize = numberSize, fontWeight = FontWeight.Bold)) { append("$total") }
        withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)) { append("점") }
      },
      color = if (style == GaugeStyle.NUMBER) TossBlueText.takeIf { accent == ScoreAccent.BLUE } ?: fill else Gray900,
      modifier = when (style) {
        GaugeStyle.HALF -> Modifier.align(Alignment.BottomCenter)
        GaugeStyle.BAR -> Modifier.align(Alignment.TopCenter)
        else -> Modifier
      }
    )
  }
}

/** 점수 카드 테두리 (칭호 보상). 카드 모서리 20에 맞춘다. */
fun Modifier.scoreFrame(frame: CardFrame, accent: ScoreAccent): Modifier {
  val c = accent.color()
  val shape = RoundedCornerShape(20.dp)
  return when (frame) {
    CardFrame.NONE -> this
    CardFrame.ROUND -> this.border(2.dp, c.copy(alpha = 0.6f), shape)
    CardFrame.FAMILY -> this.border(1.dp, c.copy(alpha = 0.6f), shape).padding(3.dp).border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(17.dp))
    CardFrame.DOTTED -> this.drawWithContent {
      drawContent()
      drawRoundRect(
        c.copy(alpha = 0.7f), cornerRadius = CornerRadius(20.dp.toPx()),
        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
      )
    }
    CardFrame.RIBBON -> this.drawWithContent {
      drawContent()
      val w = 4.dp.toPx(); val inset = 24.dp.toPx()
      drawLine(c.copy(alpha = 0.85f), Offset(inset, w), Offset(size.width - inset, w), w, cap = StrokeCap.Round)
    }
    CardFrame.NOTE -> this.drawWithContent {
      drawContent()
      val w = 4.dp.toPx(); val inset = 24.dp.toPx()
      drawLine(c.copy(alpha = 0.85f), Offset(w, inset), Offset(w, size.height - inset), w, cap = StrokeCap.Round)
    }
  }
}

/** 작은 미리보기 칸 (꾸미기 고르기). */
@Composable
fun FramePreview(frame: CardFrame, accent: ScoreAccent, modifier: Modifier = Modifier) {
  Box(modifier.scoreFrame(frame, accent).padding(if (frame == CardFrame.NONE) 0.dp else 2.dp)) {
    Box(Modifier.fillMaxWidth().height(40.dp).background(Color.Transparent))
  }
}
