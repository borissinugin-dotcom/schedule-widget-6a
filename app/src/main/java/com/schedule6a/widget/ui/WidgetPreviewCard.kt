package com.schedule6a.widget.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule6a.widget.logic.WidgetUiState
import com.schedule6a.widget.widget.LessonWidgetProvider
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun IosWidgetPreviewCard(
    state: WidgetUiState,
    nowTime: LocalTime,
    modifier: Modifier = Modifier
) {
    val accent = when {
        state.isBreakMode -> Color(0xFFFF9F0A)
        state.isFinishedMode -> Color(0xFF8E8E93)
        else -> Color(0xFF0A84FF)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF242429), Color(0xFF17171B), Color(0xFF111115))
                )
            )
            .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.weekdayName,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0x2E0A84FF))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = state.className,
                        color = Color(0xFF5AC8FA),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (state.hasSubstitutionsToday) {
                    Spacer(Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0x33FF9F0A))
                            .border(1.dp, Color(0x66FF9F0A), RoundedCornerShape(99.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "ЗАМЕНЫ",
                            color = Color(0xFFFFD60A),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Text(
                text = nowTime.format(DateTimeFormatter.ofPattern("HH:mm")),
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            thickness = 1.dp,
            color = Color(0x1FFFFFFF)
        )

        Text(
            text = state.statusLabel,
            color = if (state.isBreakMode) Color(0xFFFF9F0A) else if (state.isFinishedMode) Color(0xFF8E8E93) else Color(0xFF5AC8FA),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = state.mainTitle,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = state.subtitle,
            color = Color(0xFFAEAEB2),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (state.progressPercent.coerceIn(0, 100)) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = accent,
            trackColor = Color(0x28FFFFFF)
        )

        Spacer(Modifier.height(10.dp))
        Text(
            text = state.upcomingHeader,
            color = Color(0xFF8E8E93),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Spacer(Modifier.height(5.dp))

        if (state.upcomingLessons.isEmpty()) {
            Text(
                text = "Уроков больше нет",
                color = Color(0xFF8E8E93),
                fontSize = 12.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.upcomingLessons.take(3).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x1EFFFFFF))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0x2E0A84FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.lessonNumber.toString(),
                                color = Color(0xFF5AC8FA),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.subject,
                            color = if (item.isSubstituted) Color(0xFFFFD60A) else Color(0xFFF2F2F7),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.room.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = item.room,
                                color = Color(0xFFAEAEB2),
                                fontSize = 11.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.startFormatted,
                            color = Color(0xFF8E8E93),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

fun requestPinHomeWidget(context: Context): String {
    val mgr = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, LessonWidgetProvider::class.java)
    if (!mgr.isRequestPinAppWidgetSupported) {
        return "Закрепление из приложения не поддерживается лаунчером — добавьте виджет «Расписание 6А» через долгий тап по рабочему столу."
    }
    val callback = PendingIntent.getBroadcast(
        context,
        6002,
        Intent(context, LessonWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val ok = mgr.requestPinAppWidget(provider, null, callback)
    return if (ok) {
        "Запрос на добавление виджета отправлен лаунчеру."
    } else {
        "Не удалось автоматически добавить виджет — добавьте через рабочий стол."
    }
}
