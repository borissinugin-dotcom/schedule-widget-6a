package com.schedule6a.widget.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule6a.widget.logic.WidgetUiState
import com.schedule6a.widget.model.GraphicsQuality
import com.schedule6a.widget.sync.AppReleaseInfo
import com.schedule6a.widget.widget.LessonWidgetProvider
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin

private const val HYPEROS_LIQUID_GLASS_AGSL = """
    uniform shader composable;
    uniform float2 resolution;
    uniform float time;

    half4 main(float2 fragCoord) {
        float2 res = max(resolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float edgeX = min(uv.x, 1.0 - uv.x);
        float edgeY = min(uv.y, 1.0 - uv.y);
        float edgeDist = min(edgeX, edgeY);
        float rim = smoothstep(0.14, 0.0, edgeDist);
        float2 centerDir = normalize(uv - float2(0.5, 0.5) + float2(0.0001, 0.0001));
        float wave = sin(uv.x * 10.0 + time * 1.6) * cos(uv.y * 8.0 - time * 1.2);
        float2 offset = centerDir * rim * (7.0 + wave * 2.8);
        float2 samplePos = clamp(fragCoord + offset, float2(0.0), res - float2(1.0));
        float2 chroma = centerDir * rim * 1.8;
        half r = composable.eval(clamp(samplePos + chroma, float2(0.0), res - float2(1.0))).r;
        half4 base = composable.eval(samplePos);
        half b = composable.eval(clamp(samplePos - chroma, float2(0.0), res - float2(1.0))).b;
        half3 refracted = half3(r, base.g, b);
        float sweep = abs((uv.x * 0.72 + uv.y * 0.42) - fract(time * 0.14) * 1.7 + 0.28);
        float glint = pow(max(0.0, 1.0 - sweep), 10.0) * rim * 0.42;
        return half4(refracted + half3(glint * 0.85, glint * 0.95, glint), base.a);
    }
"""

@Composable
fun IosWidgetPreviewCard(
    state: WidgetUiState,
    nowTime: LocalTime,
    quality: GraphicsQuality,
    modifier: Modifier = Modifier
) {
    val accent = when {
        state.isBreakMode -> Color(0xFFFF9F0A)
        state.isFinishedMode -> Color(0xFF8E8E93)
        else -> Color(0xFF0A84FF)
    }
    val accentLight = when {
        state.isBreakMode -> Color(0xFFFFD60A)
        state.isFinishedMode -> Color(0xFFAEAEB2)
        else -> Color(0xFF5AC8FA)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "liquidAnim")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val shaderTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shaderTime"
    )

    val agslShader = remember(quality) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && quality == GraphicsQuality.LIQUID_GLASS) {
            runCatching { RuntimeShader(HYPEROS_LIQUID_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val containerBgModifier = when (quality) {
        GraphicsQuality.LOW -> Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF151519))
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(24.dp))

        GraphicsQuality.MEDIUM -> Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xDD23252F), Color(0xD4171820), Color(0xDD111218))
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color(0x55FFFFFF), Color(0x18FFFFFF), Color(0x385AC8FA))),
                RoundedCornerShape(24.dp)
            )

        GraphicsQuality.LIQUID_GLASS -> Modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xB8212636), Color(0xB0171A26), Color(0xC211131D))
                )
            )
            .border(
                1.4.dp,
                Brush.linearGradient(
                    listOf(
                        Color(0xB8FFFFFF),
                        Color(0x705AC8FA),
                        Color(0x26FFFFFF),
                        Color(0x80FFFFFF)
                    )
                ),
                RoundedCornerShape(26.dp)
            )
    }

    val shaderModifier = if (agslShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.graphicsLayer {
            if (size.width > 1f && size.height > 1f) {
                runCatching {
                    agslShader.setFloatUniform("resolution", size.width, size.height)
                    agslShader.setFloatUniform("time", shaderTime)
                    renderEffect = RenderEffect.createRuntimeShaderEffect(agslShader, "composable")
                        .asComposeRenderEffect()
                    clip = true
                }
            }
        }
    } else {
        Modifier
    }

    // Ambient backdrop so HyperOS 3 Liquid Glass refraction is visibly appreciable in preview
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (quality == GraphicsQuality.LIQUID_GLASS) {
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.28f), Color(0xFF0E111B)),
                        radius = 750f
                    )
                } else {
                    Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .padding(if (quality == GraphicsQuality.LIQUID_GLASS) 4.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(shaderModifier)
                .then(containerBgModifier)
                .padding(14.dp)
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
                        text = state.headerPrimary,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.headerAccentTag.isNotBlank()) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = state.headerAccentTag,
                            color = Color(state.headerAccentColorArgb),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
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
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "ЗАМ",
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

            Spacer(Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (quality == GraphicsQuality.LOW) Color(0xFF1E1E24) else Color(0x18FFFFFF))
                    .border(0.8.dp, Color(0x24FFFFFF), RoundedCornerShape(16.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.statusLabel,
                        color = accentLight,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.countdownPill.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(accent.copy(alpha = 0.25f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = state.countdownPill,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.mainTitle,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.mainRoom.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0x26FFFFFF))
                                .border(0.8.dp, Color(0x32FFFFFF), RoundedCornerShape(99.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "каб. ${state.mainRoom}",
                                color = Color(0xFFE5E5EA),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = state.subtitle,
                    color = Color(0xFFAEAEB2),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(7.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.startFormatted.isNotBlank()) {
                        Text(
                            text = state.startFormatted,
                            color = Color(0xFF8E8E93),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                    }

                    AnimatedLiquidProgressLine(
                        progress = state.progressPercent.coerceIn(0, 100) / 100f,
                        accent = accent,
                        accentLight = accentLight,
                        quality = quality,
                        animated = state.animatedLineEnabled && quality != GraphicsQuality.LOW,
                        phase = wavePhase,
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                    )

                    if (state.endFormatted.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.endFormatted,
                            color = Color(0xFF8E8E93),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(9.dp))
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
                                .background(if (quality == GraphicsQuality.LOW) Color(0xFF1E1E24) else Color(0x1EFFFFFF))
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
}

@Composable
private fun AnimatedLiquidProgressLine(
    progress: Float,
    accent: Color,
    accentLight: Color,
    quality: GraphicsQuality,
    animated: Boolean,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val h = size.height
        val barH = h * 0.65f
        val topY = (h - barH) / 2f
        val r = barH / 2f

        drawRoundRect(
            color = Color(0x28FFFFFF),
            topLeft = Offset(0f, topY),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(r, r)
        )

        if (progress <= 0f) return@Canvas
        val fillW = (size.width * progress).coerceAtLeast(barH)
        val fillBrush = Brush.horizontalGradient(
            listOf(accent, accentLight),
            startX = 0f,
            endX = fillW
        )

        if (animated) {
            val path = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = 0f,
                        top = topY,
                        right = fillW,
                        bottom = topY + barH,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }
            clipPath(path) {
                drawRect(brush = fillBrush, topLeft = Offset(0f, topY), size = Size(fillW, barH))

                // Wavy liquid crest gliding along the progress fill
                val wavePath = Path().apply {
                    moveTo(0f, topY)
                    val steps = 18
                    for (i in 0..steps) {
                        val x = fillW * i / steps.toFloat()
                        val wobble = sin(i * 0.85f + phase) * (barH * 0.19f)
                        lineTo(x, topY + barH * 0.42f + wobble)
                    }
                    lineTo(fillW, topY)
                    close()
                }
                drawPath(
                    path = wavePath,
                    color = Color.White.copy(alpha = if (quality == GraphicsQuality.LIQUID_GLASS) 0.42f else 0.25f)
                )
            }
            // Breathing droplet highlight at active progress tip
            val tipPulse = (0.72f + 0.22f * sin(phase * 2f)).coerceIn(0.45f, 1.0f)
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = r * tipPulse,
                center = Offset((fillW - r).coerceAtLeast(r), h / 2f)
            )
        } else {
            drawRoundRect(
                brush = fillBrush,
                topLeft = Offset(0f, topY),
                size = Size(fillW, barH),
                cornerRadius = CornerRadius(r, r)
            )
        }
    }
}

@Composable
fun GraphicsQualitySelectorCard(
    selected: GraphicsQuality,
    onSelect: (GraphicsQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF16161B))
            .padding(14.dp)
    ) {
        Text("Настройки графики виджета", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            selected.shortDesc,
            color = Color(0xFF8E8E93),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GraphicsQuality.entries.forEach { mode ->
                val isSelected = selected == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Color(0xFF0A84FF) else Color(0xFF22222A))
                        .clickable { onSelect(mode) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.title,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
        if (selected == GraphicsQuality.LIQUID_GLASS) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Режим HyperOS 3: в приложении работает живой AGSL-шейдер преломления, на рабочем столе — многослойное стекло с френелевскими бликами.",
                color = Color(0xFF5AC8FA),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun UpdateBannerCard(
    release: AppReleaseInfo,
    isDownloading: Boolean,
    onInstallClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x290A84FF))
            .border(1.dp, Color(0x660A84FF), RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(
            "Доступно обновление ${release.tagName} на GitHub",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        if (release.releaseNotes.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                release.releaseNotes,
                color = Color(0xFFD1D1D6),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            enabled = !isDownloading,
            onClick = onInstallClick,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                if (isDownloading) "Скачивание APK..." else "Скачать и обновить приложение",
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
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
