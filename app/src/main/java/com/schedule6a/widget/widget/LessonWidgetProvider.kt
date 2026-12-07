package com.schedule6a.widget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.schedule6a.widget.MainActivity
import com.schedule6a.widget.R
import com.schedule6a.widget.data.ScheduleStore
import com.schedule6a.widget.logic.ScheduleStateEvaluator
import com.schedule6a.widget.model.GraphicsQuality
import com.schedule6a.widget.sync.ScheduleSyncWorker
import com.schedule6a.widget.ui.LiquidGlassRenderer

class LessonWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetAlarmScheduler.scheduleNextMinuteTick(context)
        ScheduleSyncWorker.schedulePeriodic(context)
        ScheduleSyncWorker.syncNow(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetAlarmScheduler.cancel(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
        WidgetAlarmScheduler.scheduleNextMinuteTick(context)
        ScheduleSyncWorker.schedulePeriodic(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetAlarmScheduler.ACTION_TICK_UPDATE,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                updateAllWidgets(context)
                WidgetAlarmScheduler.scheduleNextMinuteTick(context)
                if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
                    intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
                ) {
                    ScheduleSyncWorker.schedulePeriodic(context)
                    ScheduleSyncWorker.syncNow(context)
                }
            }
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appContext)
            val ids = mgr.getAppWidgetIds(ComponentName(appContext, LessonWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgets(appContext, mgr, ids)
                WidgetAlarmScheduler.scheduleNextMinuteTick(appContext)
            }
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val store = ScheduleStore(context)
            val schedule = store.loadSchedule()
            val style = store.getWidgetStyleConfig()
            val devOverrides = store.getDevTestOverrides()
            val state = ScheduleStateEvaluator.evaluate(
                schedule = schedule,
                devOverrides = devOverrides.copy(
                    enableAnimatedLine = style.animatedLine && devOverrides.enableAnimatedLine
                )
            )

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val bgBitmap = LiquidGlassRenderer.renderGlassCardBitmap(
                config = style,
                isBreak = state.isBreakMode,
                isFinished = state.isFinishedMode
            )

            val phaseTick = (System.currentTimeMillis() / 60_000L).toInt()
            val liquidProgressBitmap = if (style.graphicsQuality != GraphicsQuality.LOW) {
                LiquidGlassRenderer.renderLiquidProgressBitmap(
                    config = style,
                    progressPercent = state.progressPercent,
                    isBreak = state.isBreakMode,
                    isFinished = state.isFinishedMode,
                    animatedLine = state.animatedLineEnabled,
                    phaseTick = phaseTick
                )
            } else {
                null
            }

            val sf = style.widgetScale.factor
            val padPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                style.widgetScale.padDp.toFloat(),
                context.resources.displayMetrics
            ).toInt()

            val accentLight = style.accentTheme.lightArgb

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_schedule)
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                views.setViewPadding(R.id.widget_content_root, padPx, padPx, padPx, padPx)
                views.setImageViewBitmap(R.id.iv_widget_bg, bgBitmap)

                views.setTextViewText(R.id.tv_date_main, state.headerPrimary)
                views.setTextViewTextSize(R.id.tv_date_main, TypedValue.COMPLEX_UNIT_SP, 13f * sf)
                if (state.headerAccentTag.isNotBlank()) {
                    views.setViewVisibility(R.id.tv_date_tag, View.VISIBLE)
                    views.setTextViewText(R.id.tv_date_tag, state.headerAccentTag)
                    views.setTextColor(R.id.tv_date_tag, state.headerAccentColorArgb)
                    views.setTextViewTextSize(R.id.tv_date_tag, TypedValue.COMPLEX_UNIT_SP, 12f * sf)
                } else {
                    views.setViewVisibility(R.id.tv_date_tag, View.GONE)
                }

                views.setViewVisibility(R.id.tv_class_badge, if (style.showClassBadge) View.VISIBLE else View.GONE)
                views.setTextViewText(R.id.tv_class_badge, state.className)
                views.setTextColor(R.id.tv_class_badge, accentLight)

                views.setViewVisibility(
                    R.id.tv_sub_badge,
                    if (state.hasSubstitutionsToday) View.VISIBLE else View.GONE
                )

                views.setViewVisibility(R.id.tc_clock, if (style.showClock) View.VISIBLE else View.GONE)
                views.setTextViewTextSize(R.id.tc_clock, TypedValue.COMPLEX_UNIT_SP, 20f * sf)

                views.setTextViewText(R.id.tv_status_label, state.statusLabel)
                val statusColor = when {
                    state.isBreakMode -> 0xFFFF9F0A.toInt()
                    state.isFinishedMode -> 0xFF8E8E93.toInt()
                    else -> accentLight
                }
                views.setTextColor(R.id.tv_status_label, statusColor)

                if (state.countdownPill.isNotBlank()) {
                    views.setViewVisibility(R.id.tv_countdown_pill, View.VISIBLE)
                    views.setTextViewText(R.id.tv_countdown_pill, state.countdownPill)
                } else {
                    views.setViewVisibility(R.id.tv_countdown_pill, View.GONE)
                }

                views.setTextViewText(R.id.tv_main_title, state.mainTitle)
                views.setTextViewTextSize(R.id.tv_main_title, TypedValue.COMPLEX_UNIT_SP, 16f * sf)

                if (style.showRooms && state.mainRoom.isNotBlank()) {
                    views.setViewVisibility(R.id.tv_main_room_pill, View.VISIBLE)
                    views.setTextViewText(R.id.tv_main_room_pill, "каб. ${state.mainRoom}")
                } else {
                    views.setViewVisibility(R.id.tv_main_room_pill, View.GONE)
                }
                views.setTextViewText(R.id.tv_subtitle, state.subtitle)
                views.setTextViewTextSize(R.id.tv_subtitle, TypedValue.COMPLEX_UNIT_SP, 11f * sf)

                if (style.showTimeBounds && state.startFormatted.isNotBlank() && state.endFormatted.isNotBlank()) {
                    views.setViewVisibility(R.id.tv_time_start, View.VISIBLE)
                    views.setViewVisibility(R.id.tv_time_end, View.VISIBLE)
                    views.setTextViewText(R.id.tv_time_start, state.startFormatted)
                    views.setTextViewText(R.id.tv_time_end, state.endFormatted)
                } else {
                    views.setViewVisibility(R.id.tv_time_start, View.GONE)
                    views.setViewVisibility(R.id.tv_time_end, View.GONE)
                }

                if (liquidProgressBitmap != null) {
                    views.setViewVisibility(R.id.pb_lesson, View.GONE)
                    views.setViewVisibility(R.id.pb_break, View.GONE)
                    views.setViewVisibility(R.id.iv_progress_liquid, View.VISIBLE)
                    views.setImageViewBitmap(R.id.iv_progress_liquid, liquidProgressBitmap)
                } else {
                    views.setViewVisibility(R.id.iv_progress_liquid, View.GONE)
                    if (state.isBreakMode) {
                        views.setViewVisibility(R.id.pb_lesson, View.GONE)
                        views.setViewVisibility(R.id.pb_break, View.VISIBLE)
                        views.setProgressBar(R.id.pb_break, 100, state.progressPercent, false)
                    } else {
                        views.setViewVisibility(R.id.pb_break, View.GONE)
                        views.setViewVisibility(R.id.pb_lesson, View.VISIBLE)
                        views.setProgressBar(R.id.pb_lesson, 100, state.progressPercent, false)
                    }
                }

                val maxUpcoming = style.upcomingCount.coerceIn(0, 3)
                val rowIds = listOf(R.id.row_next_1, R.id.row_next_2, R.id.row_next_3)
                val numIds = listOf(R.id.tv_next_num_1, R.id.tv_next_num_2, R.id.tv_next_num_3)
                val subjIds = listOf(R.id.tv_next_subj_1, R.id.tv_next_subj_2, R.id.tv_next_subj_3)
                val roomIds = listOf(R.id.tv_next_room_1, R.id.tv_next_room_2, R.id.tv_next_room_3)
                val timeIds = listOf(R.id.tv_next_time_1, R.id.tv_next_time_2, R.id.tv_next_time_3)

                if (maxUpcoming == 0) {
                    views.setViewVisibility(R.id.tv_upcoming_header, View.GONE)
                    views.setViewVisibility(R.id.tv_empty_upcoming, View.GONE)
                    rowIds.forEach { views.setViewVisibility(it, View.GONE) }
                } else {
                    views.setViewVisibility(R.id.tv_upcoming_header, View.VISIBLE)
                    views.setTextViewText(R.id.tv_upcoming_header, state.upcomingHeader)
                    val shown = state.upcomingLessons.take(maxUpcoming)
                    if (shown.isEmpty()) {
                        views.setViewVisibility(R.id.tv_empty_upcoming, View.VISIBLE)
                        rowIds.forEach { views.setViewVisibility(it, View.GONE) }
                    } else {
                        views.setViewVisibility(R.id.tv_empty_upcoming, View.GONE)
                        for (i in 0 until 3) {
                            val item = shown.getOrNull(i)
                            if (item == null) {
                                views.setViewVisibility(rowIds[i], View.GONE)
                            } else {
                                views.setViewVisibility(rowIds[i], View.VISIBLE)
                                views.setTextViewText(numIds[i], item.lessonNumber.toString())
                                views.setTextColor(numIds[i], accentLight)
                                views.setTextViewText(subjIds[i], item.subject)
                                views.setTextViewTextSize(subjIds[i], TypedValue.COMPLEX_UNIT_SP, 12f * sf)
                                views.setTextColor(
                                    subjIds[i],
                                    if (item.isSubstituted) 0xFFFFD60A.toInt() else 0xFFF2F2F7.toInt()
                                )
                                if (!style.showRooms || item.room.isBlank()) {
                                    views.setViewVisibility(roomIds[i], View.GONE)
                                } else {
                                    views.setViewVisibility(roomIds[i], View.VISIBLE)
                                    views.setTextViewText(roomIds[i], item.room)
                                }
                                views.setTextViewText(timeIds[i], item.startFormatted)
                            }
                        }
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
