package com.schedule6a.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule6a.widget.data.ScheduleStore
import com.schedule6a.widget.logic.ScheduleStateEvaluator
import com.schedule6a.widget.sync.AppReleaseInfo
import com.schedule6a.widget.sync.AppUpdateChecker
import com.schedule6a.widget.sync.FirestoreSyncClient
import com.schedule6a.widget.sync.ScheduleSyncWorker
import com.schedule6a.widget.ui.GraphicsQualitySelectorCard
import com.schedule6a.widget.ui.IosWidgetPreviewCard
import com.schedule6a.widget.ui.UpdateBannerCard
import com.schedule6a.widget.ui.requestPinHomeWidget
import com.schedule6a.widget.widget.LessonWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScheduleSyncWorker.schedulePeriodic(this)
        ScheduleSyncWorker.syncNow(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0B0B0F),
                    surface = Color(0xFF16161B),
                    primary = Color(0xFF0A84FF)
                )
            ) {
                PublicScreen()
            }
        }
    }
}

@Composable
private fun PublicScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ScheduleStore(context) }
    val syncClient = remember { FirestoreSyncClient(store) }

    var schedule by remember { mutableStateOf(store.loadSchedule()) }
    var graphicsQuality by remember { mutableStateOf(store.getGraphicsQuality()) }
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var statusText by remember { mutableStateOf(store.getLastSyncStatus()) }
    var isSyncing by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isUpdatingApk by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch {
            availableUpdate = withContext(Dispatchers.IO) {
                AppUpdateChecker.checkLatestRelease().getOrNull()
            }
        }
        if (syncClient.isConfigured()) {
            isSyncing = true
            val res = withContext(Dispatchers.IO) { syncClient.fetchLatestSchedule() }
            isSyncing = false
            res.onSuccess {
                schedule = it
                LessonWidgetProvider.updateAllWidgets(context)
                statusText = store.getLastSyncStatus()
            }.onFailure {
                statusText = it.message ?: "Ошибка синхронизации"
            }
        }
        while (true) {
            nowTime = LocalTime.now()
            schedule = store.loadSchedule()
            delay(15_000L)
        }
    }

    val today = LocalDate.now()
    val previewState = ScheduleStateEvaluator.evaluate(schedule, today, nowTime)
    val (todayLessons, hasSubs) = ScheduleStateEvaluator.resolveLessonsForDate(schedule, today)
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0F))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text("Расписание 6А", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("v${BuildConfig.VERSION_NAME}", color = Color(0xFF8E8E93), fontSize = 12.sp)
        }
        Text(statusText, color = Color(0xFF8E8E93), fontSize = 12.sp)

        availableUpdate?.let { release ->
            UpdateBannerCard(
                release = release,
                isDownloading = isUpdatingApk,
                onInstallClick = {
                    isUpdatingApk = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            AppUpdateChecker.downloadAndPromptInstall(context, release)
                        }
                        isUpdatingApk = false
                        res.onFailure { statusText = "Ошибка обновления: ${it.message}" }
                    }
                }
            )
        }

        IosWidgetPreviewCard(
            state = previewState,
            nowTime = nowTime,
            quality = graphicsQuality
        )

        Button(
            onClick = { statusText = requestPinHomeWidget(context) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Добавить виджет на главный экран", color = Color.White, fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
            enabled = !isSyncing,
            onClick = {
                if (!syncClient.isConfigured()) {
                    statusText = "Сервер синхронизации ещё не привязан к этой сборке"
                    return@OutlinedButton
                }
                isSyncing = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) { syncClient.fetchLatestSchedule() }
                    isSyncing = false
                    res.onSuccess {
                        schedule = it
                        LessonWidgetProvider.updateAllWidgets(context)
                        statusText = "Расписание обновлено"
                    }.onFailure {
                        statusText = "Не удалось обновить: ${it.message}"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (isSyncing) "Обновление..." else "Обновить расписание")
        }

        GraphicsQualitySelectorCard(
            selected = graphicsQuality,
            onSelect = { mode ->
                graphicsQuality = mode
                store.saveGraphicsQuality(mode)
                LessonWidgetProvider.updateAllWidgets(context)
                statusText = "Графика виджета: ${mode.title}"
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF16161B))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Уроки на сегодня", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (hasSubs) {
                    Text("Есть замены", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (todayLessons.isEmpty()) {
                Text("Сегодня уроков нет или расписание ещё не опубликовано.", color = Color(0xFF8E8E93), fontSize = 13.sp)
            } else {
                todayLessons.forEach { lesson ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E1E25))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${lesson.lessonNumber}. ${lesson.subject}",
                                color = if (lesson.isSubstituted) Color(0xFFFFD60A) else Color.White,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (lesson.room.isNotBlank()) {
                                Text("каб. ${lesson.room}  ", color = Color(0xFFAEAEB2), fontSize = 12.sp)
                            }
                            Text(
                                "${lesson.start.format(timeFmt)}–${lesson.end.format(timeFmt)}",
                                color = Color(0xFF8E8E93),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
