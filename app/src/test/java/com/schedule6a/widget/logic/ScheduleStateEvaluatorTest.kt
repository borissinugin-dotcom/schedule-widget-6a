package com.schedule6a.widget.logic

import com.schedule6a.widget.model.DaySubstitutions
import com.schedule6a.widget.model.LessonEntry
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
    fun `bell offset shifts 5th lesson 12_35 to 12_37 and evaluates progress`() {
        val monday = LocalDate.of(2026, 12, 7) // Monday
        val state = ScheduleStateEvaluator.evaluate(
            sampleSchedule(),
            nowDate = monday,
            nowTime = LocalTime.of(12, 59, 30) // halfway through 12:37..13:22
        )
        assertEquals("СЕЙЧАС УРОК", state.statusLabel)
        assertTrue(state.mainTitle.contains("Английский язык"))
        assertEquals(50, state.progressPercent)
        assertFalse(state.isBreakMode)
        assertEquals(1, state.upcomingLessons.size)
        assertEquals("Физкультура", state.upcomingLessons.first().subject)
    }

    @Test
    fun `break mode detects 2 min late bell between 1st and 2nd lesson`() {
        val monday = LocalDate.of(2026, 12, 7)
        // Official 1st ends 09:15 -> +2 min = 09:17; 2nd starts 09:30 -> +2 min = 09:32
        val state = ScheduleStateEvaluator.evaluate(
            sampleSchedule(),
            nowDate = monday,
            nowTime = LocalTime.of(9, 20)
        )
        assertTrue(state.isBreakMode)
        assertEquals("ПЕРЕМЕНА", state.statusLabel)
        assertEquals(3, state.upcomingLessons.size)
        assertEquals(2, state.upcomingLessons.first().lessonNumber)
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
        assertTrue(fridayState.mainTitle.contains("115"))
        // 6th cancelled -> only 3, 4, 5 remain
        assertEquals(3, fridayState.upcomingLessons.size)

        val nextFridayState = ScheduleStateEvaluator.evaluate(withSub, nextFriday, LocalTime.of(9, 40))
        assertFalse(nextFridayState.hasSubstitutionsToday)
        assertTrue(nextFridayState.mainTitle.contains("Математика"))
    }
}
