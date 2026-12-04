package com.schedule6a.widget.logic

import com.schedule6a.widget.model.BellSlot
import com.schedule6a.widget.model.ScheduleData
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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

data class DevTestOverrides(
    val enabled: Boolean = false,
    val forcedSubject: String = "",
    val forcedMode: String = "auto", // "auto", "lesson", "break", "finished"
    val enableSubjectHeaders: Boolean = true,
    val enableAnimatedLine: Boolean = true
)

data class HeaderDateDisplay(
    val primaryText: String,
    val accentTag: String = "",
    val accentColorArgb: Int = 0xFFFFFFFF.toInt()
)

data class WidgetUiState(
    val headerPrimary: String,
    val headerAccentTag: String,
    val headerAccentColorArgb: Int,
    val weekdayName: String,
    val className: String,
    val hasSubstitutionsToday: Boolean,
    val statusLabel: String,
    val countdownPill: String,
    val mainTitle: String,
    val mainRoom: String,
    val subtitle: String,
    val startFormatted: String,
    val endFormatted: String,
    val progressPercent: Int,
    val isBreakMode: Boolean,
    val isFinishedMode: Boolean,
    val upcomingHeader: String,
    val upcomingLessons: List<UpcomingLessonItem>,
    val animatedLineEnabled: Boolean = true
)

object ScheduleStateEvaluator {

    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val numericDateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yy")

    fun russianWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Понедельник"
        DayOfWeek.TUESDAY -> "Вторник"
        DayOfWeek.WEDNESDAY -> "Среда"
        DayOfWeek.THURSDAY -> "Четверг"
        DayOfWeek.FRIDAY -> "Пятница"
        DayOfWeek.SATURDAY -> "Суббота"
        DayOfWeek.SUNDAY -> "Воскресенье"
    }

    fun formatHeaderForSubject(
        date: LocalDate,
        activeOrNextSubject: String?,
        enableSubjectRules: Boolean = true
    ): HeaderDateDisplay {
        val numeric = date.format(numericDateFmt)
        if (!enableSubjectRules || activeOrNextSubject.isNullOrBlank()) {
            return HeaderDateDisplay(primaryText = numeric)
        }
        val s = activeOrNextSubject.lowercase(Locale("ru"))

        return when {
            s.contains("разговор") || s.contains("важн") || s.contains("горизонт") || s.contains("рмг") ->
                HeaderDateDisplay(primaryText = "Отдыхаем")

            s.contains("физкульт") || s.contains("физра") || s.contains("физ-ра") || s == "фк" ->
                HeaderDateDisplay(primaryText = "Занимаемся")

            s.contains("музык") ->
                HeaderDateDisplay(primaryText = "Поём \uD83C\uDFB5")

            s.contains("истор") ->
                HeaderDateDisplay(
                    primaryText = numeric,
                    accentTag = "Страдаем",
                    accentColorArgb = 0xFFFF453A.toInt()
                )

            s.contains("труд") || s.contains("технолог") ->
                HeaderDateDisplay(
                    primaryText = numeric,
                    accentTag = "Шьём",
                    accentColorArgb = 0xFFFFD60A.toInt()
                )

            s.contains("англий") || s.contains("иностран") || s.contains("english") ||
                s.contains("немец") || s.contains("франц") || s.contains("испан") ->
                HeaderDateDisplay(primaryText = formatEnglishOrdinalDate(date))

            s.contains("русск") && !s.contains("литератур") ->
                HeaderDateDisplay(primaryText = formatRussianWordsDate(date))

            s.contains("матем") || s.contains("алгебр") || s.contains("геометр") ||
                s.contains("биолог") || s.contains("литератур") ->
                HeaderDateDisplay(primaryText = numeric)

            else -> HeaderDateDisplay(primaryText = numeric)
        }
    }

    fun formatRussianWordsDate(date: LocalDate): String {
        val day = russianOrdinalDayNeuter(date.dayOfMonth)
        val month = russianGenitiveMonth(date.monthValue)
        return "$day $month"
    }

    fun formatEnglishOrdinalDate(date: LocalDate): String {
        val d = date.dayOfMonth
        val suffix = if (d in 11..13) {
            "th"
        } else {
            when (d % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        val monthName = when (date.monthValue) {
            1 -> "January"
            2 -> "February"
            3 -> "March"
            4 -> "April"
            5 -> "May"
            6 -> "June"
            7 -> "July"
            8 -> "August"
            9 -> "September"
            10 -> "October"
            11 -> "November"
            12 -> "December"
            else -> ""
        }
        return "The $d$suffix of $monthName"
    }

    private fun russianOrdinalDayNeuter(day: Int): String = when (day) {
        1 -> "Первое"
        2 -> "Второе"
        3 -> "Третье"
        4 -> "Четвёртое"
        5 -> "Пятое"
        6 -> "Шестое"
        7 -> "Седьмое"
        8 -> "Восьмое"
        9 -> "Девятое"
        10 -> "Десятое"
        11 -> "Одиннадцатое"
        12 -> "Двенадцатое"
        13 -> "Тринадцатое"
        14 -> "Четырнадцатое"
        15 -> "Пятнадцатое"
        16 -> "Шестнадцатое"
        17 -> "Семнадцатое"
        18 -> "Восемнадцатое"
        19 -> "Девятнадцатое"
        20 -> "Двадцатое"
        30 -> "Тридцатое"
        in 21..29 -> "Двадцать " + russianOrdinalDayNeuter(day - 20).lowercase(Locale("ru"))
        31 -> "Тридцать первое"
        else -> day.toString()
    }

    private fun russianGenitiveMonth(month: Int): String = when (month) {
        1 -> "января"
        2 -> "февраля"
        3 -> "марта"
        4 -> "апреля"
        5 -> "мая"
        6 -> "июня"
        7 -> "июля"
        8 -> "августа"
        9 -> "сентября"
        10 -> "октября"
        11 -> "ноября"
        12 -> "декабря"
        else -> ""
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
        nowTime: LocalTime = LocalTime.now(),
        devOverrides: DevTestOverrides = DevTestOverrides()
    ): WidgetUiState {
        if (devOverrides.enabled) {
            return evaluateSimulated(schedule, nowDate, nowTime, devOverrides)
        }

        val weekday = russianWeekday(nowDate.dayOfWeek)
        val (todayLessons, hasSubsToday) = resolveLessonsForDate(schedule, nowDate)
        val hasAnySchedule = schedule.days.values.any { it.isNotEmpty() }

        if (!hasAnySchedule && !hasSubsToday) {
            val header = formatHeaderForSubject(nowDate, null, devOverrides.enableSubjectHeaders)
            return WidgetUiState(
                headerPrimary = header.primaryText,
                headerAccentTag = header.accentTag,
                headerAccentColorArgb = header.accentColorArgb,
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = false,
                statusLabel = "НЕТ ДАННЫХ",
                countdownPill = "",
                mainTitle = "Расписание не загружено",
                mainRoom = "",
                subtitle = "Откройте приложение для синхронизации",
                startFormatted = "",
                endFormatted = "",
                progressPercent = 0,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = emptyList(),
                animatedLineEnabled = devOverrides.enableAnimatedLine
            )
        }

        if (todayLessons.isEmpty()) {
            val nextDay = findNextSchoolDay(schedule, nowDate)
            val header = formatHeaderForSubject(nowDate, null, devOverrides.enableSubjectHeaders)
            return WidgetUiState(
                headerPrimary = header.primaryText,
                headerAccentTag = header.accentTag,
                headerAccentColorArgb = header.accentColorArgb,
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = hasSubsToday,
                statusLabel = if (nowDate.dayOfWeek == DayOfWeek.SUNDAY) "ВЫХОДНОЙ" else "УРОКИ ЗАКОНЧИЛИСЬ",
                countdownPill = "",
                mainTitle = if (nowDate.dayOfWeek == DayOfWeek.SUNDAY) "Сегодня выходной" else "Уроков нет",
                mainRoom = "",
                subtitle = nextDay?.let { "Далее: ${russianWeekday(it.first.dayOfWeek)}" } ?: "Отдых",
                startFormatted = "",
                endFormatted = "",
                progressPercent = 100,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = nextDay?.let { "ДАЛЕЕ • ${russianWeekday(it.first.dayOfWeek).uppercase()}" } ?: "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = nextDay?.second?.take(3)?.map { it.toUpcoming() }.orEmpty(),
                animatedLineEnabled = devOverrides.enableAnimatedLine
            )
        }

        val first = todayLessons.first()
        val last = todayLessons.last()

        if (nowTime.isBefore(first.start)) {
            val mins = minutesLeft(nowTime, first.start)
            val header = formatHeaderForSubject(nowDate, first.subject, devOverrides.enableSubjectHeaders)
            return WidgetUiState(
                headerPrimary = header.primaryText,
                headerAccentTag = header.accentTag,
                headerAccentColorArgb = header.accentColorArgb,
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = hasSubsToday,
                statusLabel = "СКОРО НАЧАЛО",
                countdownPill = "$mins мин",
                mainTitle = "1. ${first.subject}",
                mainRoom = first.room,
                subtitle = "Начало в ${first.start.format(timeFmt)}",
                startFormatted = nowTime.format(timeFmt),
                endFormatted = first.start.format(timeFmt),
                progressPercent = 0,
                isBreakMode = true,
                isFinishedMode = false,
                upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = todayLessons.take(3).map { it.toUpcoming() },
                animatedLineEnabled = devOverrides.enableAnimatedLine
            )
        }

        if (!nowTime.isBefore(last.end)) {
            val nextDay = findNextSchoolDay(schedule, nowDate)
            val header = formatHeaderForSubject(nowDate, null, devOverrides.enableSubjectHeaders)
            return WidgetUiState(
                headerPrimary = header.primaryText,
                headerAccentTag = header.accentTag,
                headerAccentColorArgb = header.accentColorArgb,
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = hasSubsToday,
                statusLabel = "ЗАВЕРШЕНО",
                countdownPill = "Готово",
                mainTitle = "Уроки закончились",
                mainRoom = "",
                subtitle = nextDay?.let { "Следующий день: ${russianWeekday(it.first.dayOfWeek)}" } ?: "На сегодня всё",
                startFormatted = first.start.format(timeFmt),
                endFormatted = last.end.format(timeFmt),
                progressPercent = 100,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = nextDay?.let { "ДАЛЕЕ • ${russianWeekday(it.first.dayOfWeek).uppercase()}" } ?: "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = nextDay?.second?.take(3)?.map { it.toUpcoming() }.orEmpty(),
                animatedLineEnabled = devOverrides.enableAnimatedLine
            )
        }

        for (i in todayLessons.indices) {
            val cur = todayLessons[i]
            if (!nowTime.isBefore(cur.start) && nowTime.isBefore(cur.end)) {
                val totalSec = Duration.between(cur.start, cur.end).seconds.coerceAtLeast(1)
                val elapsedSec = Duration.between(cur.start, nowTime).seconds.coerceIn(0, totalSec)
                val percent = ((elapsedSec * 100) / totalSec).toInt().coerceIn(0, 100)
                val leftMin = minutesLeft(nowTime, cur.end)
                val nextThree = todayLessons.drop(i + 1).take(3).map { it.toUpcoming() }
                val header = formatHeaderForSubject(nowDate, cur.subject, devOverrides.enableSubjectHeaders)

                return WidgetUiState(
                    headerPrimary = header.primaryText,
                    headerAccentTag = header.accentTag,
                    headerAccentColorArgb = header.accentColorArgb,
                    weekdayName = weekday,
                    className = schedule.className,
                    hasSubstitutionsToday = hasSubsToday,
                    statusLabel = if (cur.isSubstituted) "СЕЙЧАС УРОК • ЗАМЕНА" else "СЕЙЧАС УРОК",
                    countdownPill = "$leftMin мин",
                    mainTitle = "${cur.lessonNumber}. ${cur.subject}",
                    mainRoom = cur.room,
                    subtitle = "Осталось $leftMin мин",
                    startFormatted = cur.start.format(timeFmt),
                    endFormatted = cur.end.format(timeFmt),
                    progressPercent = percent,
                    isBreakMode = false,
                    isFinishedMode = false,
                    upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                    upcomingLessons = nextThree,
                    animatedLineEnabled = devOverrides.enableAnimatedLine
                )
            }

            if (i + 1 < todayLessons.size) {
                val next = todayLessons[i + 1]
                if (!nowTime.isBefore(cur.end) && nowTime.isBefore(next.start)) {
                    val totalSec = Duration.between(cur.end, next.start).seconds.coerceAtLeast(1)
                    val elapsedSec = Duration.between(cur.end, nowTime).seconds.coerceIn(0, totalSec)
                    val percent = ((elapsedSec * 100) / totalSec).toInt().coerceIn(0, 100)
                    val leftMin = minutesLeft(nowTime, next.start)
                    val nextThree = todayLessons.drop(i + 1).take(3).map { it.toUpcoming() }
                    val header = formatHeaderForSubject(nowDate, next.subject, devOverrides.enableSubjectHeaders)

                    return WidgetUiState(
                        headerPrimary = header.primaryText,
                        headerAccentTag = header.accentTag,
                        headerAccentColorArgb = header.accentColorArgb,
                        weekdayName = weekday,
                        className = schedule.className,
                        hasSubstitutionsToday = hasSubsToday,
                        statusLabel = "ПЕРЕМЕНА",
                        countdownPill = "$leftMin мин",
                        mainTitle = "Перемена",
                        mainRoom = next.room,
                        subtitle = "Далее ${next.lessonNumber}. ${next.subject}",
                        startFormatted = cur.end.format(timeFmt),
                        endFormatted = next.start.format(timeFmt),
                        progressPercent = percent,
                        isBreakMode = true,
                        isFinishedMode = false,
                        upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                        upcomingLessons = nextThree,
                        animatedLineEnabled = devOverrides.enableAnimatedLine
                    )
                }
            }
        }

        val fallbackHeader = formatHeaderForSubject(nowDate, null, devOverrides.enableSubjectHeaders)
        return WidgetUiState(
            headerPrimary = fallbackHeader.primaryText,
            headerAccentTag = fallbackHeader.accentTag,
            headerAccentColorArgb = fallbackHeader.accentColorArgb,
            weekdayName = weekday,
            className = schedule.className,
            hasSubstitutionsToday = hasSubsToday,
            statusLabel = "ЗАВЕРШЕНО",
            countdownPill = "",
            mainTitle = "Уроки закончились",
            mainRoom = "",
            subtitle = "На сегодня всё",
            startFormatted = "",
            endFormatted = "",
            progressPercent = 100,
            isBreakMode = false,
            isFinishedMode = true,
            upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
            upcomingLessons = emptyList(),
            animatedLineEnabled = devOverrides.enableAnimatedLine
        )
    }

    private fun evaluateSimulated(
        schedule: ScheduleData,
        nowDate: LocalDate,
        nowTime: LocalTime,
        dev: DevTestOverrides
    ): WidgetUiState {
        val subj = dev.forcedSubject.ifBlank { "Математика" }
        val header = formatHeaderForSubject(nowDate, if (dev.forcedMode == "finished") null else subj, dev.enableSubjectHeaders)
        val weekday = russianWeekday(nowDate.dayOfWeek)
        val sampleUpcoming = listOf(
            UpcomingLessonItem(4, "История", "305", "11:37", false),
            UpcomingLessonItem(5, "Английский язык", "212", "12:37", false),
            UpcomingLessonItem(6, "Музыка", "201", "13:42", false)
        )
        return when (dev.forcedMode) {
            "break" -> WidgetUiState(
                headerPrimary = header.primaryText,
                headerAccentTag = header.accentTag,
                headerAccentColorArgb = header.accentColorArgb,
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = true,
                statusLabel = "ПЕРЕМЕНА • ТЕСТ",
                countdownPill = "14 мин",
                mainTitle = "Перемена",
                mainRoom = "204",
                subtitle = "Далее 4. $subj",
                startFormatted = "11:17",
                endFormatted = "11:37",
                progressPercent = 35,
                isBreakMode = true,
                isFinishedMode = false,
                upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = listOf(UpcomingLessonItem(4, subj, "204", "11:37", false)) + sampleUpcoming.drop(1),
                animatedLineEnabled = dev.enableAnimatedLine
            )
            "finished" -> WidgetUiState(
                headerPrimary = nowDate.format(numericDateFmt),
                headerAccentTag = "",
                headerAccentColorArgb = 0xFFFFFFFF.toInt(),
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = false,
                statusLabel = "ЗАВЕРШЕНО • ТЕСТ",
                countdownPill = "Готово",
                mainTitle = "Уроки закончились",
                mainRoom = "",
                subtitle = "Тест экрана завершения",
                startFormatted = "08:32",
                endFormatted = "15:22",
                progressPercent = 100,
                isBreakMode = false,
                isFinishedMode = true,
                upcomingHeader = "ЗАВТРА • ТЕСТ",
                upcomingLessons = sampleUpcoming,
                animatedLineEnabled = dev.enableAnimatedLine
            )
            else -> WidgetUiState(
                headerPrimary = header.primaryText,
                headerAccentTag = header.accentTag,
                headerAccentColorArgb = header.accentColorArgb,
                weekdayName = weekday,
                className = schedule.className,
                hasSubstitutionsToday = true,
                statusLabel = "СЕЙЧАС УРОК • ТЕСТ",
                countdownPill = "23 мин",
                mainTitle = "3. $subj",
                mainRoom = "204",
                subtitle = "Осталось 23 мин • ${nowTime.format(timeFmt)}",
                startFormatted = "10:32",
                endFormatted = "11:17",
                progressPercent = 58,
                isBreakMode = false,
                isFinishedMode = false,
                upcomingHeader = "СЛЕДУЮЩИЕ УРОКИ",
                upcomingLessons = sampleUpcoming,
                animatedLineEnabled = dev.enableAnimatedLine
            )
        }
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

    private fun ResolvedLesson.toUpcoming(): UpcomingLessonItem = UpcomingLessonItem(
        lessonNumber = lessonNumber,
        subject = if (isSubstituted) "$subject (зам.)" else subject,
        room = room,
        startFormatted = start.format(timeFmt),
        isSubstituted = isSubstituted
    )
}
