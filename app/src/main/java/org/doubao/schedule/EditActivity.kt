package org.doubao.schedule

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class EditActivity : Activity() {

    private lateinit var titleInput: EditText
    private lateinit var noteInput: EditText
    private lateinit var startDateBtn: TextView
    private lateinit var startTimeBtn: TextView
    private lateinit var endDateBtn: TextView
    private lateinit var endTimeBtn: TextView
    private lateinit var allDayBox: CheckBox
    private lateinit var headTitle: TextView
    private lateinit var deleteBtn: TextView
    private lateinit var calBtn: TextView

    private var editId: Long = -1
    private var startMs: Long = 0
    private var endMs: Long = 0
    private var allDay: Boolean = false
    private var calendarId: Long = 0
    private var recurring: Boolean = false
    private var location: String = ""

    companion object {
        private const val SP = "schedule_prefs"
        private const val KEY_LAST_CAL = "last_calendar_id"
        private const val KEY_LAST_CAL_NAME = "last_calendar_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor(Ui.BG)
        window.navigationBarColor = Color.parseColor(Ui.BG)

        editId = intent.getLongExtra("id", -1L)
        val fromIntent = intent.getLongExtra("calendar_id", 0L)

        val existing = if (editId > 0) CalendarStore.loadOne(this, editId) else null

        if (editId > 0) {
            if (existing == null) {
                Toast.makeText(this, "这条日程已经被删掉了", Toast.LENGTH_LONG).show()
                finish()
                return
            }
            startMs = existing.start
            endMs = existing.end
            allDay = existing.allDay
            calendarId = existing.calendarId
            recurring = existing.recurring
            location = existing.location
        } else {
            val now = System.currentTimeMillis()
            val dayStart = Time.dayStart(now)
            val nextHour = dayStart + ((now + 3600_000L - dayStart) / 3600_000L) * 3600_000L
            startMs = nextHour
            endMs = nextHour + 3600_000L
            calendarId = fromIntent
            if (calendarId <= 0) calendarId = pickDefaultCalendar()
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor(Ui.BG))
        root.addView(buildTopBar())

        val scroll = ScrollView(this)
        scroll.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        )
        scroll.isFillViewport = true
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(Ui.dp(this, 16f), Ui.dp(this, 6f), Ui.dp(this, 16f), Ui.dp(this, 24f))
        scroll.addView(body, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        body.addView(buildTextCard())
        body.addView(buildTimeCard())

        val tipText = if (recurring) {
            "这是系统日历里的重复日程：修改会写回整个系列，改时间可能被系统日历拒绝。"
        } else {
            "保存后直接写入系统日历，其他 App（如系统日历、Google 日历）能同步看到。"
        }
        val tip = Ui.muted(this, tipText, 11f)
        val tlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        tlp.topMargin = Ui.dp(this, 14f)
        tlp.leftMargin = Ui.dp(this, 4f)
        tip.layoutParams = tlp
        body.addView(tip)

        deleteBtn = TextView(this)
        deleteBtn.text = "从系统日历中删除这条日程"
        deleteBtn.gravity = Gravity.CENTER
        deleteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        deleteBtn.setTextColor(Color.parseColor(Ui.BAD))
        deleteBtn.background = Ui.rounded(Ui.CARD, 12f, this)
        deleteBtn.isClickable = true
        deleteBtn.visibility = if (editId > 0) View.VISIBLE else View.GONE
        deleteBtn.setOnClickListener { confirmDelete() }
        val dlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46f)
        )
        dlp.topMargin = Ui.dp(this, 20f)
        deleteBtn.layoutParams = dlp
        body.addView(deleteBtn)

        root.addView(scroll)
        setContentView(root)

        Ui.onSystemBarInsets(root) { top, bottom ->
            root.setPadding(0, top, 0, bottom)
        }

        if (existing != null) {
            titleInput.setText(existing.title)
            noteInput.setText(existing.note)
        }
        refreshCalBtn()
        refresh()
    }

    private fun buildTopBar(): View {
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(Ui.dp(this, 14f), Ui.dp(this, 14f), Ui.dp(this, 14f), Ui.dp(this, 10f))

        val back = Ui.circle(this, "←", 36f, Ui.SURFACE2, Ui.TEXT, 16f)
        back.setOnClickListener { finish() }
        top.addView(back)

        headTitle = Ui.label(this, if (editId > 0) "编辑日程" else "新建日程", 17f, Ui.TEXT, true)
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lp.leftMargin = Ui.dp(this, 12f)
        headTitle.layoutParams = lp
        top.addView(headTitle)

        val save = Ui.button(this, "保存", true)
        save.setOnClickListener { save() }
        top.addView(save)

        return top
    }

    private fun buildTextCard(): View {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(Ui.dp(this, 14f), Ui.dp(this, 6f), Ui.dp(this, 14f), Ui.dp(this, 6f))
        card.background = Ui.rounded(Ui.CARD, 14f, this)
        card.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )

        titleInput = EditText(this)
        titleInput.setHint("标题")
        titleInput.setTextColor(Color.parseColor(Ui.TEXT))
        titleInput.setHintTextColor(Color.parseColor(Ui.MUTED))
        titleInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        titleInput.setBackgroundColor(Color.TRANSPARENT)
        titleInput.inputType = InputType.TYPE_CLASS_TEXT
        titleInput.setPadding(0, Ui.dp(this, 12f), 0, Ui.dp(this, 12f))
        titleInput.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        card.addView(titleInput)

        card.addView(Ui.divider(this))

        noteInput = EditText(this)
        noteInput.setHint("备注（可留空）")
        noteInput.setTextColor(Color.parseColor(Ui.TEXT))
        noteInput.setHintTextColor(Color.parseColor(Ui.MUTED))
        noteInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        noteInput.setBackgroundColor(Color.TRANSPARENT)
        noteInput.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        noteInput.gravity = Gravity.TOP
        noteInput.minLines = 2
        noteInput.setPadding(0, Ui.dp(this, 12f), 0, Ui.dp(this, 12f))
        noteInput.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        card.addView(noteInput)

        card.addView(Ui.divider(this))

        val calRow = LinearLayout(this)
        calRow.orientation = LinearLayout.HORIZONTAL
        calRow.gravity = Gravity.CENTER_VERTICAL
        calRow.setPadding(0, Ui.dp(this, 12f), 0, Ui.dp(this, 12f))
        calRow.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val calTag = Ui.label(this, "日历", 12.5f, Ui.MUTED, false)
        calTag.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 44f), ViewGroup.LayoutParams.WRAP_CONTENT)
        calRow.addView(calTag)

        calBtn = Ui.label(this, "", 13.5f, Ui.ACCENT, false)
        calBtn.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        calBtn.isClickable = true
        calBtn.setOnClickListener { chooseCalendar() }
        calRow.addView(calBtn)

        val arrow = Ui.muted(this, "›", 15f)
        calRow.addView(arrow)
        card.addView(calRow)

        return card
    }

    private fun buildTimeCard(): View {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(Ui.dp(this, 14f), Ui.dp(this, 12f), Ui.dp(this, 14f), Ui.dp(this, 14f))
        card.background = Ui.rounded(Ui.CARD, 14f, this)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = Ui.dp(this, 8f)
        card.layoutParams = lp

        allDayBox = CheckBox(this)
        allDayBox.text = "全天"
        allDayBox.setTextColor(Color.parseColor(Ui.TEXT))
        allDayBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        allDayBox.buttonTintList = ColorStateList.valueOf(Color.parseColor(Ui.ACCENT))
        allDayBox.isChecked = allDay
        allDayBox.setPadding(0, 0, 0, Ui.dp(this, 6f))
        allDayBox.setOnCheckedChangeListener { _, checked ->
            allDay = checked
            if (checked) {
                startMs = Time.dayStart(startMs)
                val endDay = if (Time.dayDiff(Time.dayStart(endMs), Time.dayStart(startMs)) < 0) startMs else endMs
                endMs = Time.dayEnd(endDay)
            }
            refresh()
        }
        card.addView(allDayBox)

        card.addView(timeRow("开始", true))
        card.addView(Ui.space(this, 8))
        card.addView(timeRow("结束", false))

        return card
    }

    private fun timeRow(label: String, isStart: Boolean): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val tag = Ui.label(this, label, 12.5f, Ui.MUTED, false)
        tag.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 44f), ViewGroup.LayoutParams.WRAP_CONTENT)
        row.addView(tag)

        val dateBtn = TextView(this)
        dateBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        dateBtn.setTextColor(Color.parseColor(Ui.TEXT))
        dateBtn.gravity = Gravity.CENTER_VERTICAL
        dateBtn.background = Ui.rounded(Ui.SURFACE2, 10f, this)
        dateBtn.setPadding(Ui.dp(this, 12f), Ui.dp(this, 10f), Ui.dp(this, 12f), Ui.dp(this, 10f))
        dateBtn.isClickable = true
        dateBtn.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        dateBtn.setOnClickListener { pickDate(isStart) }
        row.addView(dateBtn)

        val timeBtn = TextView(this)
        timeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        timeBtn.setTextColor(Color.parseColor(Ui.TEXT))
        timeBtn.gravity = Gravity.CENTER
        timeBtn.background = Ui.rounded(Ui.SURFACE2, 10f, this)
        timeBtn.setPadding(Ui.dp(this, 12f), Ui.dp(this, 10f), Ui.dp(this, 12f), Ui.dp(this, 10f))
        timeBtn.isClickable = true
        val tlp = LinearLayout.LayoutParams(Ui.dp(this, 86f), ViewGroup.LayoutParams.WRAP_CONTENT)
        tlp.leftMargin = Ui.dp(this, 8f)
        timeBtn.layoutParams = tlp
        timeBtn.setOnClickListener { pickTime(isStart) }
        row.addView(timeBtn)

        if (isStart) {
            startDateBtn = dateBtn
            startTimeBtn = timeBtn
        } else {
            endDateBtn = dateBtn
            endTimeBtn = timeBtn
        }
        return row
    }

    private fun pickDefaultCalendar(): Long {
        val sp = getSharedPreferences(SP, MODE_PRIVATE)
        val last = sp.getLong(KEY_LAST_CAL, 0)
        if (last > 0) return last
        val cals = CalendarStore.writableCalendars(this)
        if (cals.isNotEmpty()) return cals[0].id
        val all = CalendarStore.calendars(this)
        return if (all.isNotEmpty()) all[0].id else 0
    }

    private fun refreshCalBtn() {
        val cals = CalendarStore.calendars(this)
        val c = cals.firstOrNull { it.id == calendarId }
        calBtn.text = when {
            c == null -> "未选择（点这里选一个）"
            else -> c.name + (if (c.account.isNotBlank()) " · ${c.account}" else "") +
                (if (!c.writable) "（只读）" else "")
        }
    }

    private fun chooseCalendar() {
        val cals = CalendarStore.calendars(this)
        if (cals.isEmpty()) {
            Toast.makeText(this, "系统里没有日历账户，先在系统日历 App 里加一个", Toast.LENGTH_LONG).show()
            return
        }
        val labels = cals.map {
            (if (it.writable) "" else "只读 · ") + it.name +
                (if (it.account.isNotBlank()) "（${it.account}）" else "")
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("选择写入的日历")
            .setItems(labels) { _, which ->
                val c = cals[which]
                if (!c.writable) {
                    Toast.makeText(this, "这是只读日历，写不进去", Toast.LENGTH_SHORT).show()
                    return@setItems
                }
                calendarId = c.id
                getSharedPreferences(SP, MODE_PRIVATE).edit()
                    .putLong(KEY_LAST_CAL, c.id)
                    .putString(KEY_LAST_CAL_NAME, c.name)
                    .apply()
                refreshCalBtn()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun pickDate(isStart: Boolean) {
        val base = if (isStart) startMs else endMs
        val c = java.util.Calendar.getInstance().apply { timeInMillis = base }
        DatePickerDialog(
            this,
            android.R.style.Theme_Material_Dialog_Alert,
            { _, y, m, d ->
                if (isStart) {
                    startMs = Time.withDate(startMs, y, m + 1, d)
                    if (allDay) startMs = Time.dayStart(startMs)
                    if (endMs < startMs) endMs = if (allDay) Time.dayEnd(startMs) else startMs + 3600_000L
                } else {
                    endMs = Time.withDate(endMs, y, m + 1, d)
                    if (allDay) endMs = Time.dayEnd(endMs)
                    if (endMs < startMs) {
                        startMs = if (allDay) Time.dayStart(endMs) else endMs
                    }
                }
                refresh()
            },
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH),
            c.get(java.util.Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun pickTime(isStart: Boolean) {
        val base = if (isStart) startMs else endMs
        val c = java.util.Calendar.getInstance().apply { timeInMillis = base }
        TimePickerDialog(
            this,
            android.R.style.Theme_Material_Dialog_Alert,
            { _, h, m ->
                if (isStart) {
                    startMs = Time.withTime(startMs, h, m)
                    if (endMs - startMs < 60_000L) endMs = startMs + 3600_000L
                } else {
                    endMs = Time.withTime(endMs, h, m)
                    if (endMs < startMs) startMs = endMs
                }
                refresh()
            },
            c.get(java.util.Calendar.HOUR_OF_DAY),
            c.get(java.util.Calendar.MINUTE),
            true
        ).show()
    }

    private fun refresh() {
        startDateBtn.text = Time.fmtDate(startMs) + "  " + Time.weekday(startMs)
        endDateBtn.text = Time.fmtDate(endMs) + "  " + Time.weekday(endMs)
        startTimeBtn.text = Time.fmtTime(startMs)
        endTimeBtn.text = Time.fmtTime(endMs)
        startTimeBtn.visibility = if (allDay) View.GONE else View.VISIBLE
        endTimeBtn.visibility = if (allDay) View.GONE else View.VISIBLE
        if (allDayBox.isChecked != allDay) allDayBox.isChecked = allDay
    }

    private fun save() {
        val title = titleInput.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, "先给日程起个名字", Toast.LENGTH_SHORT).show()
            return
        }
        if (calendarId <= 0) {
            Toast.makeText(this, "先选一个要写入的日历", Toast.LENGTH_LONG).show()
            chooseCalendar()
            return
        }
        var s = startMs
        var e = endMs
        if (allDay) {
            s = Time.dayStart(s)
            e = Time.dayEnd(e)
        }
        if (e < s) {
            Toast.makeText(this, "结束时间早于开始时间", Toast.LENGTH_SHORT).show()
            return
        }
        val event = Event(
            id = if (editId > 0) editId else 0,
            title = title,
            note = noteInput.text.toString(),
            start = s,
            end = e,
            allDay = allDay,
            calendarId = calendarId,
            recurring = recurring,
            location = location
        )
        try {
            if (editId > 0) CalendarStore.update(this, event) else CalendarStore.insert(this, event)
            Toast.makeText(this, "已写入系统日历", Toast.LENGTH_SHORT).show()
            finish()
        } catch (t: Throwable) {
            Toast.makeText(this, t.message ?: "写入系统日历失败", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmDelete() {
        val extra = if (recurring) "\n\n这是重复日程，会删掉整个系列。" else ""
        AlertDialog.Builder(this)
            .setTitle("从系统日历删除")
            .setMessage("删除后其他 App 里也看不到这条日程了。$extra")
            .setPositiveButton("删除") { _, _ ->
                try {
                    CalendarStore.delete(this, editId)
                    Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
                    finish()
                } catch (t: Throwable) {
                    Toast.makeText(this, t.message ?: "删除失败", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
