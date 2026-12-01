package org.doubao.schedule

data class Event(
    val id: Long = 0,
    val title: String,
    val note: String = "",
    val start: Long,
    val end: Long,
    val allDay: Boolean = false,
    val done: Boolean = false,
    val calendarId: Long = 0,
    val recurring: Boolean = false,
    val color: Int = 0,
    val location: String = "",
    val freq: String = "",
    val canceled: Boolean = false,
    val hasTime: Boolean = true,
    val rawStart: Long = 0
) {
    val freqLabel: String
        get() = when (freq) {
            "DAILY" -> "每天"
            "WEEKLY" -> "每周"
            "MONTHLY" -> "每月"
            "YEARLY" -> "每年"
            "HOURLY" -> "每小时"
            "MINUTELY" -> "每分钟"
            "" -> ""
            else -> "重复"
        }
}
