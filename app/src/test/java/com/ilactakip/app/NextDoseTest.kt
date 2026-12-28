package com.ilactakip.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class NextDoseTest {
    private val zone = ZoneId.of("Europe/Istanbul")
    private fun ms(day: Int, h: Int, m: Int) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun med(hours: Int, fixed: Int) = Medicine(1, "X", "", hours, fixedMinute = fixed)
    private fun check(expected: Long, hours: Int, fixed: Int, now: Long) =
        assertEquals(expected, nextDoseAt(med(hours, fixed), now, zone))

    @Test fun fixedStaysAtEight() {
        check(ms(11, 8, 0), 24, 480, ms(10, 8, 0))
        check(ms(11, 8, 0), 24, 480, ms(10, 8, 20))
        check(ms(11, 8, 0), 24, 480, ms(10, 21, 0))
        check(ms(11, 8, 0), 24, 480, ms(11, 1, 30))
    }

    @Test fun earlyDoseDoesNotRingAgainSameDay() = check(ms(11, 8, 0), 24, 480, ms(10, 7, 40))

    @Test fun tooCloseSlotIsSkipped() = check(ms(12, 8, 0), 24, 480, ms(11, 5, 0))

    @Test fun multiDay() {
        check(ms(12, 8, 0), 48, 480, ms(10, 8, 20))
        check(ms(12, 8, 0), 48, 480, ms(10, 7, 40))
        check(ms(17, 8, 0), 168, 480, ms(10, 9, 0))
    }

    @Test fun notFixedCountsFromGivenTime() {
        check(ms(11, 8, 20), 24, -1, ms(10, 8, 20))
        check(ms(10, 16, 20), 8, 480, ms(10, 8, 20))
    }
}
