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

    /** Events 表里所有事件的最早 / 最晚 DTSTART */
    private fun bounds(ctx: Context): Pair<Long, Long>? {
        var mn = Long.MAX_VALUE
        var mx = Long.MIN_VALUE
        try {
            ctx.contentResolver.query(
                Events.CONTENT_URI, arrayOf(Events.DTSTART, Events.DTEND), null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val s = c.getLong(0)
                    val e = c.getLong(1)
                    if (s > 0) {
                        if (s < mn) mn = s
                        if (e > s && e > mx) mx = e
                        if (s > mx) mx = s
                    }
                }
            }
        } catch (t: Throwable) {
            return null
        }
        if (mn == Long.MAX_VALUE || mx == Long.MIN_VALUE) return null
        return mn to mx
    }

    /** 诊断信息：Events 表条数 / 重复条数 / 已取消条数 */
    fun diagnose(ctx: Context): String {
        var total = 0
        var recurring = 0
        var canceled = 0
        var nullStart = 0
        try {
            ctx.contentResolver.query(
                Events.CONTENT_URI,
                arrayOf(Events._ID, Events.DTSTART, Events.RRULE, Events.STATUS),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    total++
                    if (c.getLong(1) <= 0) nullStart++
                    if (!c.getString(2).isNullOrBlank()) recurring++
                    if (c.getInt(3) == Events.STATUS_CANCELED) canceled++
                }
            }
        } catch (t: Throwable) {
            return "读取失败：" + (t.message ?: t.javaClass.simpleName)
        }
        val inst = instances(ctx, null).size
        val cals = calendars(ctx).size
        return "Events 表 $total 条（其中重复 $recurring 条、已取消 $canceled 条、无开始时间 $nullStart 条）\n" +
            "展开后实例 $inst 条\n" +
            "日历账户 $cals 个"
    }

    /** 读取系统日程（含重复日程展开），按开始时间升序 */
    fun instances(ctx: Context, query: String?): List<Event> {
        val now = System.currentTimeMillis()
        // 用 Events 表里真实的最早/最晚时间决定展开范围，避免固定 ±400 天漏掉老日程
        val b = bounds(ctx)
        val from = if (b != null) minOf(b.first, now - RANGE_BACK) else now - RANGE_BACK
        val to = if (b != null) maxOf(b.second, now + RANGE_FORWARD) else now + RANGE_FORWARD
        val builder = Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, from - 24L * 3600 * 1000)
        ContentUris.appendId(builder, to + 24L * 3600 * 1000)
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

        val sb = StringBuilder("1=1")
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
