package org.doubao.schedule

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var db: Db
    private lateinit var adapter: ScheduleAdapter
    private lateinit var listView: ListView
    private lateinit var emptyBox: LinearLayout
    private lateinit var subtitle: TextView
    private lateinit var titleText: TextView

    private var query: String = ""
    private var showDone: Boolean = false
    private var firstLoad = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Db.get(this)

        window.statusBarColor = Color.parseColor(Ui.BG)
        window.navigationBarColor = Color.parseColor(Ui.BG)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor(Ui.BG))

        root.addView(buildTopBar())

        val content = FrameLayout(this)
        content.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        )

        adapter = ScheduleAdapter(this) { e -> toggleDone(e) }
        listView = ListView(this)
        listView.adapter = adapter
        listView.divider = null
        listView.dividerHeight = 0
        listView.setBackgroundColor(Color.TRANSPARENT)
        listView.selector = ColorDrawable(Color.parseColor("#1A6C9BFF"))
        listView.setOnItemClickListener { _, _, position, _ ->
            val row = adapter.rows[position]
            if (row is ScheduleAdapter.Row.Item) openEdit(row.event.id)
        }
        listView.setOnItemLongClickListener { _, _, position, _ ->
            val row = adapter.rows[position]
            if (row is ScheduleAdapter.Row.Item) {
                showRowMenu(row.event)
                true
            } else false
        }
        content.addView(listView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        emptyBox = buildEmpty()
        emptyBox.visibility = View.GONE
        content.addView(emptyBox, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        root.addView(content)
        root.addView(buildBottomBar())

        setContentView(root)

        Ui.onSystemBarInsets(root) { top, bottom ->
            root.setPadding(0, top, 0, bottom)
        }
    }

    private fun buildTopBar(): View {
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(Ui.dp(this, 20f), Ui.dp(this, 16f), Ui.dp(this, 14f), Ui.dp(this, 10f))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

        titleText = Ui.label(this, "日程", 23f, Ui.TEXT, true)
        col.addView(titleText)

        subtitle = Ui.muted(this, "", 11.5f)
        val slp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        slp.topMargin = Ui.dp(this, 2f)
        subtitle.layoutParams = slp
        col.addView(subtitle)
        top.addView(col)

        val searchBtn = Ui.circle(this, "🔍", 36f, Ui.SURFACE2, Ui.TEXT, 15f)
        searchBtn.setOnClickListener { showSearch() }
        top.addView(searchBtn)

        val moreBtn = Ui.circle(this, "⋮", 36f, Ui.SURFACE2, Ui.TEXT, 18f)
        (moreBtn.layoutParams as LinearLayout.LayoutParams).leftMargin = Ui.dp(this, 8f)
        moreBtn.setOnClickListener { showMore() }
        top.addView(moreBtn)

        return top
    }

    private fun buildEmpty(): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.setPadding(Ui.dp(this, 32f), 0, Ui.dp(this, 32f), Ui.dp(this, 60f))

        val icon = Ui.label(this, "🗓", 44f, Ui.MUTED, false)
        icon.gravity = Gravity.CENTER
        box.addView(icon)

        val t = Ui.label(this, "还没有日程", 15f, Ui.TEXT, true)
        t.gravity = Gravity.CENTER
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = Ui.dp(this, 10f)
        t.layoutParams = lp
        box.addView(t)

        val s = Ui.muted(this, "点下面的按钮，记下第一件事", 12f)
        s.gravity = Gravity.CENTER
        val slp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        slp.topMargin = Ui.dp(this, 6f)
        s.layoutParams = slp
        box.addView(s)

        return box
    }

    private fun buildBottomBar(): View {
        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.setPadding(Ui.dp(this, 16f), Ui.dp(this, 10f), Ui.dp(this, 16f), Ui.dp(this, 14f))
        bottom.setBackgroundColor(Color.parseColor(Ui.BG))

        val add = TextView(this)
        add.text = "＋  新建日程"
        add.gravity = Gravity.CENTER
        add.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
        add.setTextColor(Color.WHITE)
        add.background = Ui.rounded("#2F6FDC", 24f, this)
        add.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48f)
        )
        add.isClickable = true
        add.setOnClickListener { openEdit(-1L) }
        bottom.addView(add)

        return bottom
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        val events = db.list(query.ifBlank { null }, showDone)
        val rows = ArrayList<ScheduleAdapter.Row>()
        val groups = LinkedHashMap<String, MutableList<Event>>()
        for (e in events) {
            val key = Time.dateKey(Time.dayStart(e.start))
            groups.getOrPut(key) { ArrayList() }.add(e)
        }
        for ((_, items) in groups) {
            val dayStart = Time.dayStart(items[0].start)
            rows.add(ScheduleAdapter.Row.Header(dayStart, Time.fmtRelativeDay(dayStart), items.size))
            for (e in items) rows.add(ScheduleAdapter.Row.Item(e))
        }
        adapter.rows = rows

        emptyBox.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE

        val total = db.count()
        subtitle.text = if (query.isNotBlank()) {
            "搜索「$query」· ${events.size} 项"
        } else {
            val todayCount = events.count {
                !it.done && Time.isSameDay(it.start, System.currentTimeMillis())
            }
            "$todayCount 项今天 · 共 $total 项"
        }

        if (firstLoad && rows.isNotEmpty()) {
            firstLoad = false
            scrollToToday()
        }
    }

    private fun scrollToToday() {
        val today = Time.dayStart(System.currentTimeMillis())
        var idx = -1
        for ((i, r) in adapter.rows.withIndex()) {
            if (r is ScheduleAdapter.Row.Header && r.dayStart >= today) {
                idx = i
                break
            }
        }
        if (idx > 0) listView.setSelection(idx)
    }

    private fun toggleDone(e: Event) {
        db.setDone(e.id, !e.done)
        load()
    }

    private fun openEdit(id: Long) {
        val i = Intent(this, EditActivity::class.java)
        if (id > 0) i.putExtra("id", id)
        startActivity(i)
    }

    private fun showRowMenu(e: Event) {
        val labels = arrayOf(
            if (e.done) "标记为未完成" else "标记为已完成",
            "编辑",
            "删除"
        )
        AlertDialog.Builder(this)
            .setTitle(e.title)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> toggleDone(e)
                    1 -> openEdit(e.id)
                    2 -> confirmDelete(e)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun confirmDelete(e: Event) {
        AlertDialog.Builder(this)
            .setTitle("删除日程")
            .setMessage("确定删除「${e.title}」？")
            .setPositiveButton("删除") { _, _ ->
                db.delete(e.id)
                load()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showSearch() {
        val input = EditText(this)
        input.setText(query)
        input.setHint("搜索标题或备注")
        input.setTextColor(Color.parseColor(Ui.TEXT))
        input.setHintTextColor(Color.parseColor(Ui.MUTED))
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.setSingleLine()
        val pad = Ui.dp(this, 18f)
        input.setPadding(pad, pad, pad, pad)

        AlertDialog.Builder(this)
            .setTitle("搜索")
            .setView(input)
            .setPositiveButton("确定") { _, _ ->
                query = input.text.toString()
                load()
            }
            .setNeutralButton("清除") { _, _ ->
                query = ""
                load()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showMore() {
        val labels = arrayOf(
            if (showDone) "隐藏已完成的日程" else "显示已完成的日程",
            "清空已完成",
            "关于"
        )
        AlertDialog.Builder(this)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> {
                        showDone = !showDone
                        load()
                    }
                    1 -> clearDone()
                    2 -> showAbout()
                }
            }
            .show()
    }

    private fun clearDone() {
        AlertDialog.Builder(this)
            .setTitle("清空已完成")
            .setMessage("会删除所有标记为完成的日程，无法恢复。")
            .setPositiveButton("清空") { _, _ ->
                db.clearDone()
                load()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle("日程管家 1.0")
            .setMessage(
                "本地日程管理：新建、编辑、删除、完成标记、按日期分组、搜索。\n" +
                    "数据保存在手机本地 SQLite，不联网、不上传。\n\n" +
                    "包名 org.doubao.schedule"
            )
            .setPositiveButton("好", null)
            .show()
    }
}
