package com.example.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingDateAndGreetingTest {

    @Test
    fun `greeting resolves morning afternoon and evening boundaries`() {
        assertEquals(GreetingPeriod.EVENING, GreetingResolver.resolve(0))
        assertEquals(GreetingPeriod.EVENING, GreetingResolver.resolve(4))
        assertEquals(GreetingPeriod.MORNING, GreetingResolver.resolve(5))
        assertEquals(GreetingPeriod.MORNING, GreetingResolver.resolve(11))
        assertEquals(GreetingPeriod.AFTERNOON, GreetingResolver.resolve(12))
        assertEquals(GreetingPeriod.AFTERNOON, GreetingResolver.resolve(16))
        assertEquals(GreetingPeriod.EVENING, GreetingResolver.resolve(17))
        assertEquals(GreetingPeriod.EVENING, GreetingResolver.resolve(23))
    }

    @Test
    fun `month boundary arithmetic handles standard and leap years`() {
        val feb28NonLeap = TrainingDate(2026, 2, 28)
        assertEquals(TrainingDate(2026, 3, 1), feb28NonLeap.plusDays(1))

        val feb28Leap = TrainingDate(2024, 2, 28)
        assertEquals(TrainingDate(2024, 2, 29), feb28Leap.plusDays(1))
        assertEquals(TrainingDate(2024, 3, 1), feb28Leap.plusDays(2))

        val nov30 = TrainingDate(2026, 11, 30)
        assertEquals(TrainingDate(2026, 12, 1), nov30.plusDays(1))
        assertEquals(TrainingDate(2026, 11, 29), nov30.minusDays(1))
    }

    @Test
    fun `year boundary week calculation spans Dec into Jan accurately`() {
        val dec31 = TrainingDate(2025, 12, 31) // Wednesday
        assertEquals(3, dec31.dayOfWeek())
        assertEquals(TrainingDate(2025, 12, 29), dec31.startOfIsoWeek())
        assertEquals(TrainingDate(2026, 1, 4), dec31.endOfIsoWeek())
        assertEquals("DEC 29, 2025 – JAN 4, 2026", dec31.weekRangeLabel())

        val week = dec31.weekDates()
        assertEquals(7, week.size)
        assertEquals(TrainingDate(2025, 12, 29), week.first())
        assertEquals(TrainingDate(2026, 1, 4), week.last())
    }

    @Test
    fun `iso serialization round-trips and preserves chronological ordering`() {
        val d1 = TrainingDate(2026, 1, 5)
        val d2 = TrainingDate(2026, 11, 30)
        assertEquals("2026-01-05", d1.toIsoString())
        assertEquals(d1, TrainingDate.fromIsoString("2026-01-05"))
        assertTrue(d1 < d2)
    }
}
