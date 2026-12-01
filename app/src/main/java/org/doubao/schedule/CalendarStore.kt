package org.doubao.schedule

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import java.util.TimeZone

data class CalInfo(
    val id: Long,
    val name: String,
    val account: String,
    val color: Int,
    val writable: Boolean
)

object CalendarStore {

    private const val RANGE_BACK = 400L * 24 * 3600 * 1000
    private const val RANGE_FORWARD = 400L * 24 * 3600 * 1000

    fun hasPermission(ctx: Context): Boolean {
        val r = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR)
        val w = ctx.checkSelfPermission(Manifest.permission.WRITE_CALENDAR)
        return r == PackageManager.PERMISSION_GRANTED && w == PackageManager.PERMISSION_GRANTED
    }

    /** 系统里所有日历 */
    fun calendars(ctx: Context): List<CalInfo> {
        val out = ArrayList<CalInfo>()
        val proj = arrayOf(
            Calendars._ID,
            Calendars.CALENDAR_DISPLAY_NAME,
            Calendars.ACCOUNT_NAME,
            Calendars.CALENDAR_COLOR,
            Calendars.CALENDAR_ACCESS_LEVEL,
            Calendars.VISIBLE
        )
        ctx.contentResolver.query(Calendars.CONTENT_URI, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val name = c.getString(1) ?: "日历"
                val account = c.getString(2) ?: ""
                val color = c.getInt(3)
                val access = c.getInt(4)
                val accessOwner = Calendars.CAL_ACCESS_OWNER
                val accessContributor = Calendars.CAL_ACCESS_CONTRIBUTOR
                val writable = access == accessOwner || access == accessContributor
                out.add(CalInfo(id, name, account, color, writable))
            }
        }
        return out
    }

    fun writableCalendars(ctx: Context): List<CalInfo> = calendars(ctx).filter { it.writable }

    /** 读取系统日程（含重复日程展开），按开始时间升序 */
    fun instances(ctx: Context, query: String?): List<Event> {
        val now = System.currentTimeMillis()
        val builder = Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now - RANGE_BACK)
        ContentUris.appendId(builder, now + RANGE_FORWARD)
        val uri: Uri = builder.build()

        val proj = arrayOf(
            Instances.EVENT_ID,
            Instances.CALENDAR_ID,
            Instances.TITLE,
            Instances.DESCRIPTION,
            Instances.BEGIN,
            Instances.END,
            Instances.ALL_DAY,
            Instances.RRULE,
            Instances.EVENT_LOCATION,
            Instances.CALENDAR_COLOR
        )

        val sb = StringBuilder("${Instances.VISIBLE}=1")
        var args: Array<String>? = null
        if (!query.isNullOrBlank()) {
            sb.append(" AND (${Instances.TITLE} LIKE ? OR ${Instances.DESCRIPTION} LIKE ?)")
            args = arrayOf("%${query.trim()}%", "%${query.trim()}%")
        }

        val out = ArrayList<Event>()
        try {
            ctx.contentResolver.query(uri, proj, sb.toString(), args, null)?.use { c ->
                while (c.moveToNext()) {
                    val eventId = c.getLong(0)
                    val calId = c.getLong(1)
                    val title = c.getString(2) ?: ""
                    val desc = c.getString(3) ?: ""
                    val rawBegin = c.getLong(4)
                    val rawEnd = c.getLong(5)
                    val allDay = c.getInt(6) == 1
                    val rrule = c.getString(7)
                    val loc = c.getString(8) ?: ""
                    val color = c.getInt(9)

                    val begin: Long
                    var end: Long
                    if (allDay) {
                        begin = Time.allDayToLocal(rawBegin)
                        end = if (rawEnd > 0) Time.allDayToLocal(rawEnd) - 1L else Time.dayEnd(begin)
                    } else {
                        begin = rawBegin
                        end = if (rawEnd > 0) rawEnd else rawBegin + 3600_000L
                    }
                    out.add(
                        Event(
                            id = eventId,
                            title = title,
                            note = desc,
                            start = begin,
                            end = end,
                            allDay = allDay,
                            calendarId = calId,
                            recurring = !rrule.isNullOrBlank(),
                            color = color,
                            location = loc
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return out
    }

    /** 按 event id 读单条（不含重复展开） */
    fun loadOne(ctx: Context, eventId: Long): Event? {
        val proj = arrayOf(
            Events._ID,
            Events.CALENDAR_ID,
            Events.TITLE,
            Events.DESCRIPTION,
            Events.DTSTART,
            Events.DTEND,
            Events.ALL_DAY,
            Events.RRULE,
            Events.EVENT_LOCATION,
            Events.CALENDAR_COLOR
        )
        ctx.contentResolver.query(
            ContentUris.withAppendedId(Events.CONTENT_URI, eventId), proj, null, null, null
        )?.use { c ->
            if (c.moveToFirst()) {
                val allDay = c.getInt(6) == 1
                val rawStart = c.getLong(4)
                val rawEnd = c.getLong(5)
                val start = if (allDay) Time.allDayToLocal(rawStart) else rawStart
                val end = when {
                    rawEnd > 0 -> if (allDay) Time.allDayToLocal(rawEnd) - 1L else rawEnd
                    else -> Time.dayEnd(start)
                }
                return Event(
                    id = c.getLong(0),
                    title = c.getString(2) ?: "",
                    note = c.getString(3) ?: "",
                    start = start,
                    end = end,
                    allDay = allDay,
                    calendarId = c.getLong(1),
                    recurring = !c.getString(7).isNullOrBlank(),
                    location = c.getString(8) ?: "",
                    color = c.getInt(9)
                )
            }
        }
        return null
    }

    fun insert(ctx: Context, e: Event): Long {
        val calId = e.calendarId
        val cv = ContentValues().apply {
            put(Events.CALENDAR_ID, calId)
            put(Events.TITLE, e.title)
            put(Events.DESCRIPTION, e.note)
            put(Events.ALL_DAY, if (e.allDay) 1 else 0)
            if (e.allDay) {
                val s = Time.localToAllDay(e.start)
                val en = Time.localToAllDay(Time.dayStart(e.end)) + 24L * 3600 * 1000
                put(Events.DTSTART, s)
                put(Events.DTEND, en)
            } else {
                put(Events.DTSTART, e.start)
                put(Events.DTEND, e.end)
            }
            put(Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(Events.HAS_ALARM, 0)
            if (e.location.isNotBlank()) put(Events.EVENT_LOCATION, e.location)
        }
        val uri = ctx.contentResolver.insert(Events.CONTENT_URI, cv)
            ?: throw IllegalException("系统日历拒绝写入，换一个日历试试")
        return ContentUris.parseId(uri)
    }

    fun update(ctx: Context, e: Event) {
        val cv = ContentValues().apply {
            put(Events.TITLE, e.title)
            put(Events.DESCRIPTION, e.note)
            put(Events.ALL_DAY, if (e.allDay) 1 else 0)
            if (e.allDay) {
                val s = Time.localToAllDay(e.start)
                val en = Time.localToAllDay(Time.dayStart(e.end)) + 24L * 3600 * 1000
                put(Events.DTSTART, s)
                put(Events.DTEND, en)
            } else {
                put(Events.DTSTART, e.start)
                put(Events.DTEND, e.end)
            }
            put(Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }
        val n = ctx.contentResolver.update(
            ContentUris.withAppendedId(Events.CONTENT_URI, e.id), cv, null, null
        )
        if (n == 0) throw IllegalException("这条日程所在日历是只读的，改不了")
    }

    fun delete(ctx: Context, eventId: Long) {
        val n = ctx.contentResolver.delete(
            ContentUris.withAppendedId(Events.CONTENT_URI, eventId), null, null
        )
        if (n == 0) throw IllegalException("这条日程所在日历是只读的，删不掉")
    }

    class IllegalException(msg: String) : Exception(msg)
}
