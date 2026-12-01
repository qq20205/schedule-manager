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
    val location: String = ""
)
