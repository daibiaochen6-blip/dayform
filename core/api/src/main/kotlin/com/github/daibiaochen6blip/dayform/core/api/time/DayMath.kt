package com.github.daibiaochen6blip.dayform.core.api.time

import java.util.TimeZone

/**
 * 日期算术。只用整数与 [TimeZone]，不依赖 java.time（minSdk 24 上没有 desugaring 就不该用）。
 *
 * "epochDay" 指本地日历上的第几天，1970-01-01 为 0。它跨插件共享，
 * 任务、日历、成长、记录四个插件对"同一天"的理解因此完全一致。
 */
object DayMath {

    const val MILLIS_PER_DAY: Long = 86_400_000L

    /** 年月日 -> epochDay（Howard Hinnant civil 算法）。 */
    fun epochDay(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = (month + 9) % 12
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    /** epochDay -> (年, 月, 日)。 */
    fun civil(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        return Triple((if (m <= 2) y + 1 else y).toInt(), m.toInt(), d.toInt())
    }

    fun yearOf(epochDay: Long): Int = civil(epochDay).first

    fun monthOf(epochDay: Long): Int = civil(epochDay).second

    fun dayOfMonth(epochDay: Long): Int = civil(epochDay).third

    /** 1 = 周一 … 7 = 周日（ISO）。 */
    fun dayOfWeek(epochDay: Long): Int = (((epochDay + 3L) % 7L + 7L) % 7L).toInt() + 1

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        else -> if (isLeap(year)) 29 else 28
    }

    fun isLeap(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    /** 本地时区的"今天"。 */
    fun today(): Long = fromMillis(System.currentTimeMillis())

    /** 毫秒时间戳 -> 本地日期的 epochDay。 */
    fun fromMillis(millis: Long): Long {
        val offset = TimeZone.getDefault().getOffset(millis)
        val shifted = millis + offset
        return Math.floorDiv(shifted, MILLIS_PER_DAY)
    }

    /** 本地日期 + 当天第几分钟 -> 时间戳毫秒。 */
    fun toMillis(epochDay: Long, minuteOfDay: Int): Long {
        val guess = epochDay * MILLIS_PER_DAY + minuteOfDay * 60_000L
        val offset = TimeZone.getDefault().getOffset(guess)
        return guess - offset
    }

    /** 时间戳 -> 当天第几分钟。 */
    fun minuteOfDay(millis: Long): Int {
        val offset = TimeZone.getDefault().getOffset(millis)
        val local = millis + offset
        val inDay = ((local % MILLIS_PER_DAY) + MILLIS_PER_DAY) % MILLIS_PER_DAY
        return (inDay / 60_000L).toInt()
    }

    /** 该 epochDay 所在周的周一。 */
    fun startOfWeek(epochDay: Long): Long = epochDay - (dayOfWeek(epochDay) - 1)

    /** 该 epochDay 所在月的第一天。 */
    fun startOfMonth(epochDay: Long): Long {
        val (y, m, _) = civil(epochDay)
        return epochDay(y, m, 1)
    }

    fun monthLabel(epochDay: Long): String {
        val (y, m, _) = civil(epochDay)
        return "$y 年 $m 月"
    }

    fun dateLabel(epochDay: Long): String {
        val (_, m, d) = civil(epochDay)
        return "$m 月 $d 日"
    }

    fun weekdayLabel(epochDay: Long): String = when (dayOfWeek(epochDay)) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }

    /** 相对今天的说法：今天 / 明天 / 昨天 / 具体日期。 */
    fun relativeLabel(epochDay: Long, today: Long = today()): String = when (epochDay - today) {
        0L -> "今天"
        1L -> "明天"
        2L -> "后天"
        -1L -> "昨天"
        else -> dateLabel(epochDay)
    }

    fun minuteLabel(minuteOfDay: Int): String {
        val h = (minuteOfDay / 60).coerceIn(0, 23)
        val m = (minuteOfDay % 60).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
}
