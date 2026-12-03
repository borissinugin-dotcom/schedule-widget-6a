package com.schedule6a.widget.logic

import com.schedule6a.widget.model.BellSlot
import com.schedule6a.widget.model.LessonEntry
import com.schedule6a.widget.model.ScheduleData
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class ResolvedLesson(
    val lessonNumber: Int,
    val subject: String,
    val room: String,
    val start: LocalTime,
    val end: LocalTime,
    val isSubstituted: Boolean
)

data class UpcomingLessonItem(
    val lessonNumber: Int,
    val subject: String,
    val room: String,
    val startFormatted: String,
    val isSubstituted: Boolean
)

data class WidgetUiState(
    val weekdayName: String,
    val className: String,
    val hasSubstitutionsToday: Boolean,
    val statusLabel: String,
    val mainTitle: String,
    val subtitle: String,
    val progressPercent: Int,
    val isBreakMode: Boolean,
    val isFinishedMode: Boolean,
    val upcomingHeader: String,
    val upcomingLessons: List<UpcomingLessonItem>
)

object ScheduleStateEvaluator {

    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun russianWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Понедельник"
        DayOfWeek.TUESDAY -> "Вторник"
        DayOfWeek.WEDNESDAY -> "Среда"
        DayOfWeek.THURSDAY -> "Четверг"
        DayOfWeek.FRIDAY -> "Пятница"
        DayOfWeek.SATURDAY -> "Суббота"
        DayOfWeek.SUNDAY -> "Воскресенье"
    }

    fun resolveLessonsForDate(schedule: ScheduleData, date: LocalDate): Pair<List<ResolvedLesson>, Boolean> {
        val base = schedule.days[date.dayOfWeek.value].orEmpty()
        val sub = schedule.substitutions[date.toString()]
        val overrideMap = sub?.overrides?.associateBy { it.lessonNumber }.orEmpty()
        val hasSubs = sub != null && sub.overrides.isNotEmpty()

        val slotMap = schedule.bellSlots.associateBy { it.lessonNumber }
        val allNumbers = (base.map { it.lessonNumber } + overrideMap.keys).distinct().sorted()
        val baseMap = base.associateBy { it.lessonNumber }

        val resolved = mutableListOf<ResolvedLesson>()
        for (num in allNumbers) {
            val slot = slotMap[num] ?: continue
            val ov = overrideMap[num]
            val baseLesson = baseMap[num]

            if (ov != null) {
                if (ov.cancelled) continue
                val subj = ov.subject.ifBlank { baseLesson?.subject.orEmpty() }
                if (subj.isBlank()) continue
                val room = ov.room.ifBlank { baseLesson?.room.orEmpty() }
                val (start, end) = shiftedTimes(slot, schedule.bellOffsetMinutes) ?: continue
                resolved.add(ResolvedLesson(num, subj, room, start, end, isSubstituted = true))
            } else if (baseLesson != null && baseLesson.subject.isNotBlank()) {
                val (start, end) = shiftedTimes(slot, schedule.bellOffsetMinutes) ?: continue
                resolved.add(ResolvedLesson(num, baseLesson.subject, baseLesson.room, start, end, isSubstituted = false))
            }
        }
        return resolved to hasSubs
    }

    fun evaluate(
        schedule: ScheduleData,
        nowDate: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): WidgetUiState {
        val weekday = russianWeekday(nowDate.dayOfWeek)
        val (todayLessons, hasSubsToday) = resolveLessonsForDate(schedule, nowDate)
        val hasAnySchedule = schedule.days.values.any { it.isNotEmpty() }

        if (!hasAnySchedule && !hasSubsToday) {
            return WidgetUiState(
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = false,
                statusLabel = "НЕТ ДАННЫХ",
                mainTitle = "Расписание не загружено",
                subtitle = "Откройте приложение для синхронизации",
                progressPercent = 0,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = emptyList()
            )
        }

        if (todayLessons.isEmpty()) {
            val nextDay = findNextSchoolDay(schedule, nowDate)
            return WidgetUiState(
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = hasSubsToday,
                statusLabel = if (nowDate.dayOfWeek == DayOfWeek.SUNDAY) "ВЫХОДНОЙ" else "УРОКИ ЗАКОНЧИЛИСЬ",
                mainTitle = if (nowDate.dayOfWeek == DayOfWeek.SUNDAY) "Сегодня выходной" else "Уроков нет",
                subtitle = nextDay?.let { "Далее: ${russianWeekday(it.first.dayOfWeek)}" } ?: "Отдых",
                progressPercent = 100,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = nextDay?.let { "ЗАВТРА • ${russianWeekday(it.first.dayOfWeek).uppercase()}" } ?: "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = nextDay?.second?.take(3)?.map { it.toUpcoming() }.orEmpty()
            )
        }

        val first = todayLessons.first()
        val last = todayLessons.last()

        // Before first lesson
        if (nowTime.isBefore(first.start)) {
            val mins = minutesLeft(nowTime, first.start)
            return WidgetUiState(
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = hasSubsToday,
                statusLabel = "СКОРО НАЧАЛО",
                mainTitle = "До уроков $mins мин",
                subtitle = "1-й: ${first.subject}${roomSuffix(first.room)} в ${first.start.format(timeFmt)}",
                progressPercent = 0,
                isBreakMode = true,
                isFinishedMode = false,
                upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = todayLessons.take(3).map { it.toUpcoming() }
            )
        }

        // After last lesson
        if (!nowTime.isBefore(last.end)) {
            val nextDay = findNextSchoolDay(schedule, nowDate)
            return WidgetUiState(
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = hasSubsToday,
                statusLabel = "ЗАВЕРШЕНО",
                mainTitle = "Уроки закончились",
                subtitle = nextDay?.let { "Следующий учебный день: ${russianWeekday(it.first.dayOfWeek)}" } ?: "На сегодня всё",
                progressPercent = 100,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = nextDay?.let { "ДАЛЕЕ • ${russianWeekday(it.first.dayOfWeek).uppercase()}" } ?: "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = nextDay?.second?.take(3)?.map { it.toUpcoming() }.orEmpty()
            )
        }

        // Inside a lesson
        for (i in todayLessons.indices) {
            val cur = todayLessons[i]
            if (!nowTime.isBefore(cur.start) && nowTime.isBefore(cur.end)) {
                val totalSec = Duration.between(cur.start, cur.end).seconds.coerceAtLeast(1)
                val elapsedSec = Duration.between(cur.start, nowTime).seconds.coerceIn(0, totalSec)
                val percent = ((elapsedSec * 100) / totalSec).toInt().coerceIn(0, 100)
                val leftMin = minutesLeft(nowTime, cur.end)
                val nextThree = todayLessons.drop(i + 1).take(3).map { it.toUpcoming() }

                return WidgetUiState(
                    weekdayName = weekday,
                    className = schedule.className,
                    hasSubstitutionsToday = hasSubsToday,
                    statusLabel = if (cur.isSubstituted) "СЕЙЧАС УРОК • ЗАМЕНА" else "СЕЙЧАС УРОК",
                    mainTitle = "${cur.lessonNumber}. ${cur.subject}${roomSuffix(cur.room)}",
                    subtitle = "Осталось $leftMin мин • ${cur.start.format(timeFmt)}–${cur.end.format(timeFmt)}",
                    progressPercent = percent,
                    isBreakMode = false,
                    isFinishedMode = false,
                    upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                    upcomingLessons = nextThree
                )
            }

            // Break before next lesson
            if (i + 1 < todayLessons.size) {
                val next = todayLessons[i + 1]
                if (!nowTime.isBefore(cur.end) && nowTime.isBefore(next.start)) {
                    val totalSec = Duration.between(cur.end, next.start).seconds.coerceAtLeast(1)
                    val elapsedSec = Duration.between(cur.end, nowTime).seconds.coerceIn(0, totalSec)
                    val percent = ((elapsedSec * 100) / totalSec).toInt().coerceIn(0, 100)
                    val leftMin = minutesLeft(nowTime, next.start)
                    val nextThree = todayLessons.drop(i + 1).take(3).map { it.toUpcoming() }

                    return WidgetUiState(
                        weekdayName = weekday,
                        className = schedule.className,
                        hasSubstitutionsToday = hasSubsToday,
                        statusLabel = "ПЕРЕМЕНА",
                        mainTitle = "Перемена • $leftMin мин",
                        subtitle = "Далее ${next.lessonNumber}. ${next.subject}${roomSuffix(next.room)} в ${next.start.format(timeFmt)}",
                        progressPercent = percent,
                        isBreakMode = true,
                        isFinishedMode = false,
                        upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                        upcomingLessons = nextThree
                    )
                }
            }
        }

        return WidgetUiState(
            weekdayName = weekday,
            className = schedule.className,
            hasSubstitutionsToday = hasSubsToday,
            statusLabel = "ЗАВЕРШЕНО",
            mainTitle = "Уроки закончились",
            subtitle = "На сегодня всё",
            progressPercent = 100,
            isBreakMode = false,
            isFinishedMode = true,
            upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
            upcomingLessons = emptyList()
        )
    }

    private fun findNextSchoolDay(schedule: ScheduleData, fromDate: LocalDate): Pair<LocalDate, List<ResolvedLesson>>? {
        for (offset in 1L..7L) {
            val candidate = fromDate.plusDays(offset)
            val (lessons, _) = resolveLessonsForDate(schedule, candidate)
            if (lessons.isNotEmpty()) return candidate to lessons
        }
        return null
    }

    private fun shiftedTimes(slot: BellSlot, offsetMinutes: Int): Pair<LocalTime, LocalTime>? {
        return try {
            val s = LocalTime.parse(slot.start, timeFmt).plusMinutes(offsetMinutes.toLong())
            val e = LocalTime.parse(slot.end, timeFmt).plusMinutes(offsetMinutes.toLong())
            s to e
        } catch (_: Exception) {
            null
        }
    }

    private fun minutesLeft(from: LocalTime, to: LocalTime): Long {
        val secs = Duration.between(from, to).seconds.coerceAtLeast(0)
        return ((secs + 59) / 60).coerceAtLeast(1)
    }

    private fun roomSuffix(room: String): String =
        if (room.isBlank()) "" else " • $room"

    private fun ResolvedLesson.toUpcoming(): UpcomingLessonItem = UpcomingLessonItem(
        lessonNumber = lessonNumber,
        subject = if (isSubstituted) "$subject (зам.)" else subject,
        room = room,
        startFormatted = start.format(timeFmt),
        isSubstituted = isSubstituted
    )
}
