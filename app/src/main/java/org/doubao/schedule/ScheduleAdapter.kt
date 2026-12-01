package org.doubao.schedule

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.TextView

class ScheduleAdapter(
    private val ctx: Context,
    private val onToggle: (Event) -> Unit
) : BaseAdapter() {

    sealed class Row {
        data class Header(val dayStart: Long, val label: String, val count: Int) : Row()
        data class Item(val event: Event) : Row()
    }

    var rows: List<Row> = emptyList()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    override fun getCount(): Int = rows.size

    override fun getItem(position: Int): Any = rows[position]

    override fun getItemId(position: Int): Long = when (val r = rows[position]) {
        is Row.Item -> r.event.id
        else -> position.toLong()
    }

    override fun getViewTypeCount(): Int = 2

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is Row.Header) 0 else 1

    override fun isEnabled(position: Int): Boolean = rows[position] is Row.Item

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View =
        when (val row = rows[position]) {
            is Row.Header -> headerView(row)
            is Row.Item -> itemView(row.event)
        }

    private fun headerView(row: Row.Header): View {
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.setPadding(Ui.dp(ctx, 20f), Ui.dp(ctx, 18f), Ui.dp(ctx, 20f), Ui.dp(ctx, 6f))
        box.layoutParams = android.widget.AbsListView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val label = Ui.label(ctx, row.label, 13f, Ui.TEXT, true)
        label.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        box.addView(label)

        box.addView(Ui.muted(ctx, "${row.count} 项", 11f))
        return box
    }

    private fun itemView(e: Event): View {
        val outer = LinearLayout(ctx)
        outer.orientation = LinearLayout.VERTICAL
        outer.setPadding(Ui.dp(ctx, 16f), Ui.dp(ctx, 3f), Ui.dp(ctx, 16f), Ui.dp(ctx, 3f))
        outer.layoutParams = android.widget.AbsListView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 11f), Ui.dp(ctx, 10f), Ui.dp(ctx, 11f))
        card.background = Ui.rounded(Ui.CARD, 12f, ctx)
        outer.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val timeBox = LinearLayout(ctx)
        timeBox.orientation = LinearLayout.VERTICAL
        timeBox.gravity = Gravity.CENTER_HORIZONTAL
        timeBox.layoutParams = LinearLayout.LayoutParams(Ui.dp(ctx, 56f), ViewGroup.LayoutParams.WRAP_CONTENT)

        val timeColor = when {
            e.done -> Ui.MUTED
            e.allDay -> Ui.ACCENT
            else -> Ui.TEXT
        }
        val timeStr = when {
            e.allDay -> "全天"
            !e.hasTime -> "无时间"
            else -> Time.fmtTime(e.start)
        }
        val timeText = Ui.label(
            ctx,
            timeStr,
            if (e.allDay || !e.hasTime) 12.5f else 15f,
            timeColor,
            true
        )
        timeText.gravity = Gravity.CENTER
        timeBox.addView(timeText)

        if (!e.allDay) {
            val suffix = if (!Time.isSameDay(e.start, e.end)) {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = e.end }
                "至 " + (c.get(java.util.Calendar.MONTH) + 1) + "/" + c.get(java.util.Calendar.DAY_OF_MONTH)
            } else ""
            if (suffix.isNotEmpty()) {
                val s = Ui.muted(ctx, suffix, 9.5f)
                s.gravity = Gravity.CENTER
                timeBox.addView(s, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
        }
        card.addView(timeBox)

        val textBox = LinearLayout(ctx)
        textBox.orientation = LinearLayout.VERTICAL
        val textLp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        textLp.leftMargin = Ui.dp(ctx, 6f)
        textLp.rightMargin = Ui.dp(ctx, 8f)
        textBox.layoutParams = textLp

        val titleRow = LinearLayout(ctx)
        titleRow.orientation = LinearLayout.HORIZONTAL
        titleRow.gravity = Gravity.CENTER_VERTICAL
        titleRow.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val title = Ui.label(
            ctx, e.title, 14.5f, if (e.done) Ui.MUTED else Ui.TEXT, false
        )
        title.maxLines = 2
        title.ellipsize = TextUtils.TruncateAt.END
        if (e.done) title.paintFlags = title.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        title.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        titleRow.addView(title)

        if (e.freqLabel.isNotEmpty()) {
            val chip = TextView(ctx)
            chip.text = e.freqLabel
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            chip.setTextColor(Color.parseColor(Ui.ACCENT))
            chip.background = Ui.rounded("#22304A", 6f, ctx)
            chip.setPadding(Ui.dp(ctx, 5f), Ui.dp(ctx, 2f), Ui.dp(ctx, 5f), Ui.dp(ctx, 2f))
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.leftMargin = Ui.dp(ctx, 6f)
            chip.layoutParams = lp
            titleRow.addView(chip)
        }
        textBox.addView(titleRow)

        if (e.note.isNotBlank()) {
            val note = Ui.muted(ctx, e.note, 11.5f)
            note.maxLines = 1
            note.ellipsize = TextUtils.TruncateAt.END
            val nl = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            nl.topMargin = Ui.dp(ctx, 3f)
            note.layoutParams = nl
            textBox.addView(note)
        }
        card.addView(textBox)

        val check = TextView(ctx)
        check.text = if (e.done) "✓" else "○"
        check.gravity = Gravity.CENTER
        check.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (e.done) 17f else 16f)
        check.setTextColor(Color.parseColor(if (e.done) Ui.OK else Ui.MUTED))
        check.layoutParams = LinearLayout.LayoutParams(Ui.dp(ctx, 32f), Ui.dp(ctx, 32f))
        check.isClickable = true
        check.setOnClickListener { onToggle(e) }
        card.addView(check)

        return outer
    }
}
