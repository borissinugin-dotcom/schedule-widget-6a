package com.schedule6a.widget.logic

import com.schedule6a.widget.model.DaySubstitutions
import com.schedule6a.widget.model.ScheduleData
import com.schedule6a.widget.model.SubstitutionItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ScheduleStateEvaluatorTest {

    private fun sampleSchedule(): ScheduleData = ScheduleData.demoSchedule()

    @Test
    fun `bell offset shifts 4th lesson 11_35 to 11_37 and 20 min break precedes it`() {
        val monday = LocalDate.of(2026, 12, 7) // Monday
        // Official 3rd ends 11:15 (+2 = 11:17); 4th starts 11:35 (+2 = 11:37) -> 20 min break
        val breakState = ScheduleStateEvaluator.evaluate(
            sampleSchedule(),
            nowDate = monday,
            nowTime = LocalTime.of(11, 25)
        )
        assertTrue(breakState.isBreakMode)
        assertEquals("11:17", breakState.startFormatted)
        assertEquals("11:37", breakState.endFormatted)

        // During 4th lesson (История): 11:37..12:22
        val lesson4State = ScheduleStateEvaluator.evaluate(
            sampleSchedule(),
            nowDate = monday,
            nowTime = LocalTime.of(11, 50)
        )
        assertFalse(lesson4State.isBreakMode)
        assertEquals("07.12.26", lesson4State.headerPrimary)
        assertEquals("Страдаем", lesson4State.headerAccentTag)
        assertEquals(0xFFFF453A.toInt(), lesson4State.headerAccentColorArgb)
    }

    @Test
    fun `bell offset shifts 5th lesson 12_35 to 12_37 and english date formats correctly`() {
        val monday = LocalDate.of(2026, 12, 7)
        val state = ScheduleStateEvaluator.evaluate(
            sampleSchedule(),
            nowDate = monday,
            nowTime = LocalTime.of(12, 59, 30)
        )
        assertEquals("СЕЙЧАС УРОК", state.statusLabel)
        assertTrue(state.mainTitle.contains("Английский язык"))
        assertEquals("The 7th of December", state.headerPrimary)
        assertEquals(50, state.progressPercent)
        assertFalse(state.isBreakMode)
        assertEquals(1, state.upcomingLessons.size)
        assertEquals("Физкультура", state.upcomingLessons.first().subject)
    }

    @Test
    fun `subject date headers match all configured rules`() {
        val dec4 = LocalDate.of(2026, 12, 4)
        assertEquals("Четвёртое декабря", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Русский язык").primaryText)
        assertEquals("The 4th of December", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Английский язык").primaryText)
        assertEquals("The 1st of December", ScheduleStateEvaluator.formatHeaderForSubject(LocalDate.of(2026, 12, 1), "Английский").primaryText)
        assertEquals("The 2nd of December", ScheduleStateEvaluator.formatHeaderForSubject(LocalDate.of(2026, 12, 2), "Иностранный язык").primaryText)
        assertEquals("The 3rd of December", ScheduleStateEvaluator.formatHeaderForSubject(LocalDate.of(2026, 12, 3), "Английский").primaryText)
        assertEquals("The 12th of December", ScheduleStateEvaluator.formatHeaderForSubject(LocalDate.of(2026, 12, 12), "Английский").primaryText)
        assertEquals("The 22nd of December", ScheduleStateEvaluator.formatHeaderForSubject(LocalDate.of(2026, 12, 22), "Английский").primaryText)

        assertEquals("04.12.26", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Математика").primaryText)
        assertEquals("04.12.26", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Биология").primaryText)
        assertEquals("04.12.26", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Литература").primaryText)

        assertEquals("Отдыхаем", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Разговоры о важном").primaryText)
        assertEquals("Отдыхаем", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Россия — мои горизонты").primaryText)
        assertEquals("Занимаемся", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Физкультура").primaryText)
        assertEquals("Занимаемся", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Физ-ра (Малый зал)").primaryText)
        assertEquals("Поём \uD83C\uDFB5", ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Музыка").primaryText)

        val tech = ScheduleStateEvaluator.formatHeaderForSubject(dec4, "Труд (Технология)")
        assertEquals("04.12.26", tech.primaryText)
        assertEquals("Шьём", tech.accentTag)

        val hist = ScheduleStateEvaluator.formatHeaderForSubject(dec4, "История")
        assertEquals("04.12.26", hist.primaryText)
        assertEquals("Страдаем", hist.accentTag)
        assertEquals(0xFFFF453A.toInt(), hist.accentColorArgb)
    }

    @Test
    fun `substitutions apply only to targetDate and revert next week`() {
        val friday = LocalDate.of(2026, 12, 4)
        val nextFriday = LocalDate.of(2026, 12, 11)
        val base = sampleSchedule()
        val withSub = base.copy(
            substitutions = mapOf(
                friday.toString() to DaySubstitutions(
                    targetDate = friday.toString(),
                    overrides = listOf(
                        SubstitutionItem(2, subject = "Информатика", room = "115", cancelled = false),
                        SubstitutionItem(6, cancelled = true)
                    )
                )
            )
        )

        val fridayState = ScheduleStateEvaluator.evaluate(withSub, friday, LocalTime.of(9, 40))
        assertTrue(fridayState.hasSubstitutionsToday)
        assertTrue(fridayState.mainTitle.contains("Информатика"))
        assertEquals("115", fridayState.mainRoom)
        assertEquals(3, fridayState.upcomingLessons.size)

        val nextFridayState = ScheduleStateEvaluator.evaluate(withSub, nextFriday, LocalTime.of(9, 40))
        assertFalse(nextFridayState.hasSubstitutionsToday)
        assertTrue(nextFridayState.mainTitle.contains("Математика"))
    }
}
