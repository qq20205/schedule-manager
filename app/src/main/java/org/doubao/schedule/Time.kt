package org.doubao.schedule

import java.util.Calendar
import java.util.Date
import java.util.Locale

object Time {
    private val WEEK = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

    private fun cal(ms: Long): Calendar = Calendar.getInstance().apply { timeInMillis = ms }

    fun dayStart(ms: Long): Long = cal(ms).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun dayEnd(ms: Long): Long = dayStart(ms) + 24L * 3600 * 1000 - 1

    fun dateKey(ms: Long): String = String.format(
        Locale.US, "%04d-%02d-%02d",
        cal(ms).get(Calendar.YEAR),
        cal(ms).get(Calendar.MONTH) + 1,
        cal(ms).get(Calendar.DAY_OF_MONTH)
    )

    fun fmtTime(ms: Long): String = String.format(
        Locale.US, "%02d:%02d",
        cal(ms).get(Calendar.HOUR_OF_DAY), cal(ms).get(Calendar.MINUTE)
    )

    fun fmtDate(ms: Long): String = String.format(
        Locale.US, "%04d-%02d-%02d",
        cal(ms).get(Calendar.YEAR),
        cal(ms).get(Calendar.MONTH) + 1,
        cal(ms).get(Calendar.DAY_OF_MONTH)
    )

    fun fmtDayCn(ms: Long): String {
        val c = cal(ms)
        return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 " +
            WEEK[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    fun weekday(ms: Long): String = WEEK[cal(ms).get(Calendar.DAY_OF_WEEK) - 1]

    fun isSameDay(a: Long, b: Long): Boolean = dateKey(a) == dateKey(b)

    /** a 比 b 早/晚几天（按自然日算，不受夏令时影响） */
    fun dayDiff(a: Long, b: Long): Int {
        val ca = cal(a).apply { set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val cb = cal(b).apply { set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        return Math.round((ca.timeInMillis - cb.timeInMillis) / (24.0 * 3600 * 1000)).toInt()
    }

    fun withDate(base: Long, y: Int, m: Int, d: Int): Long = cal(base).apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, d)
    }.timeInMillis

    fun withTime(base: Long, hour: Int, minute: Int): Long = cal(base).apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun fmtRelativeDay(ms: Long): String {
        val diff = dayDiff(dayStart(ms), dayStart(System.currentTimeMillis()))
        val y = cal(ms).get(Calendar.YEAR)
        val cy = cal(System.currentTimeMillis()).get(Calendar.YEAR)
        return when {
            diff == 0 -> "今天"
            diff == 1 -> "明天"
            diff == -1 -> "昨天"
            diff == 2 -> "后天"
            y != cy -> "${y}年${fmtDayCn(ms)}"
            else -> fmtDayCn(ms)
        }
    }

    fun untilText(start: Long, now: Long = System.currentTimeMillis()): String {
        val c1 = cal(now)
        val c2 = cal(start)
        val minutes = ((start - now) / 60000L).toInt()
        return when {
            minutes < 0 -> "已过期"
            minutes < 60 -> "${minutes} 分钟后"
            !isSameDay(start, now) -> "${dayDiff(dayStart(start), dayStart(now))} 天后"
            else -> "${c2.get(Calendar.HOUR_OF_DAY) - c1.get(Calendar.HOUR_OF_DAY)} 小时后"
        }
    }

    fun now(): Long = System.currentTimeMillis()
    fun date(ms: Long): Date = Date(ms)
}

/** 系统日历全天事件的 DTSTART 是 UTC 的 00:00，转成本地那一天的 00:00 */
fun Time.allDayToLocal(utcMs: Long): Long {
    val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMs }
    return Calendar.getInstance().apply {
        clear()
        set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            0, 0, 0
        )
    }.timeInMillis
}

/** 本地某一天 00:00，转成系统日历要求的 UTC 毫秒 */
fun Time.localToAllDay(localMs: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = localMs }
    return Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
    }.timeInMillis
}
