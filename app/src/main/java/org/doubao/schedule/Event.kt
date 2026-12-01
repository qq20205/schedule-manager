package org.doubao.schedule

data class Event(
    val id: Long = 0,
    val title: String,
    val note: String = "",
    val start: Long,
    val end: Long,
    val allDay: Boolean = false,
    val done: Boolean = false
)
