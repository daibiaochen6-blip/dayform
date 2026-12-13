package com.github.daibiaochen6blip.dayform.core.api.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 日期数学是日历 / 成长 / 任务三页共用的底座，一旦偏差就是"事件落错天"这类硬伤，
 * 所以这里对已知日期和边界月做硬断言，而不是只测"能跑通"。
 */
class DayMathTest {

    @Test
    fun `epochDay 基准点`() {
        assertEquals(0L, DayMath.epochDay(1970, 1, 1))
        // 2000-01-01 距 1970-01-01 是 10957 天（含 7 个闰年日）
        assertEquals(10957L, DayMath.epochDay(2000, 1, 1))
    }

    @Test
    fun `civil 与 epochDay 互为逆运算`() {
        val samples = listOf(
            Triple(1970, 1, 1),
            Triple(1999, 12, 31),
            Triple(2000, 2, 29),
            Triple(2024, 2, 29),
            Triple(2026, 12, 13),
            Triple(2100, 3, 1),
        )
        for ((y, m, d) in samples) {
            val e = DayMath.epochDay(y, m, d)
            assertEquals(Triple(y, m, d), DayMath.civil(e))
        }
    }

    @Test
    fun `星期计算与已知历史日期一致`() {
        assertEquals(4, DayMath.dayOfWeek(DayMath.epochDay(1970, 1, 1)))   // 周四
        assertEquals(1, DayMath.dayOfWeek(DayMath.epochDay(2024, 1, 1)))   // 周一
        assertEquals(2, DayMath.dayOfWeek(DayMath.epochDay(2026, 12, 15))) // 周二
        assertEquals("周日", DayMath.weekdayLabel(DayMath.epochDay(2024, 12, 15)))
    }

    @Test
    fun `每月的天数含闰年与百年规则`() {
        assertEquals(29, DayMath.daysInMonth(2024, 2))
        assertEquals(28, DayMath.daysInMonth(2023, 2))
        assertEquals(28, DayMath.daysInMonth(2100, 2)) // 整百年不闰
        assertEquals(29, DayMath.daysInMonth(2000, 2)) // 四百年再闰
        assertEquals(31, DayMath.daysInMonth(2026, 1))
        assertEquals(30, DayMath.daysInMonth(2026, 4))
        assertTrue(DayMath.isLeap(2024))
        assertFalse(DayMath.isLeap(2100))
    }

    @Test
    fun `周与月的起点都对齐到周一和一号`() {
        val wednesday = DayMath.epochDay(2026, 12, 16)
        val monday = DayMath.startOfWeek(wednesday)
        assertEquals(1, DayMath.dayOfWeek(monday))
        assertTrue(monday <= wednesday)
        assertTrue(wednesday - monday < 7)

        // 周一自己是周起点
        assertEquals(monday, DayMath.startOfWeek(monday))

        assertEquals(DayMath.epochDay(2026, 12, 1), DayMath.startOfMonth(wednesday))
        // 已经是 1 号时保持不动
        assertEquals(DayMath.epochDay(2026, 12, 1), DayMath.startOfMonth(DayMath.epochDay(2026, 12, 1)))
    }

    @Test
    fun `毫秒与分钟换算不丢精度`() {
        val day = DayMath.epochDay(2026, 12, 13)
        assertEquals(day, DayMath.fromMillis(DayMath.toMillis(day, 0)))
        assertEquals(day, DayMath.fromMillis(DayMath.toMillis(day, 1439)))
        assertEquals(9 * 60 + 30, DayMath.minuteOfDay(DayMath.toMillis(day, 9 * 60 + 30)))
    }

    @Test
    fun `相对日期文案覆盖今天前后`() {
        val today = DayMath.epochDay(2026, 12, 13)
        assertEquals("今天", DayMath.relativeLabel(today, today))
        assertEquals("明天", DayMath.relativeLabel(today + 1, today))
        assertEquals("后天", DayMath.relativeLabel(today + 2, today))
        assertEquals("昨天", DayMath.relativeLabel(today - 1, today))
        assertEquals("12 月 20 日", DayMath.relativeLabel(today + 7, today))
    }

    @Test
    fun `月与时刻文案`() {
        val day = DayMath.epochDay(2026, 3, 5)
        assertEquals("2026 年 3 月", DayMath.monthLabel(day))
        assertEquals("3 月 5 日", DayMath.dateLabel(day))
        assertEquals("00:00", DayMath.minuteLabel(0))
        assertEquals("09:05", DayMath.minuteLabel(9 * 60 + 5))
        assertEquals("23:59", DayMath.minuteLabel(23 * 60 + 59))
    }
}
