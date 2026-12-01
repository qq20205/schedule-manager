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

    private lateinit var db: Db
    private lateinit var titleInput: EditText
    private lateinit var noteInput: EditText
    private lateinit var startDateBtn: TextView
    private lateinit var startTimeBtn: TextView
    private lateinit var endDateBtn: TextView
    private lateinit var endTimeBtn: TextView
    private lateinit var allDayBox: CheckBox
    private lateinit var headTitle: TextView
    private lateinit var deleteBtn: TextView

    private var editId: Long = -1
    private var startMs: Long = 0
    private var endMs: Long = 0
    private var allDay: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Db.get(this)
        window.statusBarColor = Color.parseColor(Ui.BG)
        window.navigationBarColor = Color.parseColor(Ui.BG)

        editId = intent.getLongExtra("id", -1L)
        val existing = if (editId > 0) db.get(editId) else null

        if (existing != null) {
            startMs = existing.start
            endMs = existing.end
            allDay = existing.allDay
        } else {
            val now = System.currentTimeMillis()
            val dayStart = Time.dayStart(now)
            val nextHour = dayStart + ((now + 3600_000L - dayStart) / 3600_000L) * 3600_000L
            startMs = nextHour
            endMs = nextHour + 3600_000L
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

        body.addView(buildTextCard(existing))
        body.addView(Ui.space(this, 8))
        body.addView(buildTimeCard())

        val tip = Ui.muted(this, "数据只保存在本机，不联网、不上传。", 11f)
        val tlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        tlp.topMargin = Ui.dp(this, 14f)
        tlp.leftMargin = Ui.dp(this, 4f)
        tip.layoutParams = tlp
        body.addView(tip)

        deleteBtn = TextView(this)
        deleteBtn.text = "删除这个日程"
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

    private fun buildTextCard(existing: Event?): View {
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

    private fun pickDate(isStart: Boolean) {
        val base = if (isStart) startMs else endMs
        val c = java.util.Calendar.getInstance().apply { timeInMillis = base }
        val dlg = DatePickerDialog(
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
                        startMs = endMs
                        if (allDay) startMs = Time.dayStart(startMs)
                    }
                }
                refresh()
            },
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH),
            c.get(java.util.Calendar.DAY_OF_MONTH)
        )
        dlg.show()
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
                    if (endMs < startMs) endMs = startMs + 3600_000L
                    else if (endMs - startMs < 60_000L) endMs = startMs + 3600_000L
                } else {
                    endMs = Time.withTime(endMs, h, m)
                    if (endMs < startMs) { startMs = endMs; }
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
            toast("先给日程起个名字")
            return
        }
        var s = startMs
        var e = endMs
        if (allDay) {
            s = Time.dayStart(s)
            e = Time.dayEnd(e)
        }
        if (e < s) {
            toast("结束时间早于开始时间")
            return
        }
        val note = noteInput.text.toString()
        val done = if (editId > 0) (db.get(editId)?.done ?: false) else false
        val event = Event(
            id = if (editId > 0) editId else 0,
            title = title,
            note = note,
            start = s,
            end = e,
            allDay = allDay,
            done = done
        )
        if (editId > 0) db.update(event) else db.insert(event)
        toast("已保存")
        finish()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle("删除日程")
            .setMessage("删除后无法恢复。")
            .setPositiveButton("删除") { _, _ ->
                db.delete(editId)
                toast("已删除")
                finish()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }
}
