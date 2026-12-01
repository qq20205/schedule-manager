package org.doubao.schedule

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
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
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var adapter: ScheduleAdapter
    private lateinit var listView: ListView
    private lateinit var emptyBox: LinearLayout
    private lateinit var emptyTitle: TextView
    private lateinit var emptySub: TextView
    private lateinit var permBox: LinearLayout
    private lateinit var subtitle: TextView

    private var query: String = ""
    private var showDone: Boolean = false
    /** 0 = 按日程（与系统 Events 表 1:1）  1 = 按日期展开 */
    private var viewMode: Int = 0
    private var rootMode: Boolean = false
    private var firstLoad = true

    companion object {
        private const val REQ_CAL = 1001
        private const val SP = "schedule_prefs"
        private const val KEY_DONE = "done_ids"
        private const val KEY_ROOT_DELETE = "root_delete"
        private const val KEY_LAST_CAL = "last_calendar_id"
        private const val KEY_LAST_CAL_NAME = "last_calendar_name"

        fun doneIds(act: Activity): MutableSet<Long> {
            val sp = act.getSharedPreferences(SP, MODE_PRIVATE)
            val raw = sp.getString(KEY_DONE, "").orEmpty()
            val set = HashSet<Long>()
            for (s in raw.split(",")) {
                if (s.isNotBlank()) s.toLongOrNull()?.let { set.add(it) }
            }
            return set
        }

        fun saveDoneIds(act: Activity, ids: Set<Long>) {
            act.getSharedPreferences(SP, MODE_PRIVATE).edit()
                .putString(KEY_DONE, ids.joinToString(",")).apply()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            if (row is ScheduleAdapter.Row.Item) openEdit(row.event)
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

        permBox = buildPermissionBox()
        permBox.visibility = View.GONE
        content.addView(permBox, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        root.addView(content)
        root.addView(buildBottomBar())

        setContentView(root)

        Ui.onSystemBarInsets(root) { top, bottom ->
            root.setPadding(0, top, 0, bottom)
        }

        rootMode = getSharedPreferences(SP, MODE_PRIVATE).getBoolean(KEY_ROOT_DELETE, false)
        Thread {
            RootShell.check()
        }.start()

        if (CalendarStore.hasPermission(this)) load() else askPermission()
    }

    private fun buildTopBar(): View {
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(Ui.dp(this, 20f), Ui.dp(this, 16f), Ui.dp(this, 14f), Ui.dp(this, 10f))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

        col.addView(Ui.label(this, "日程", 23f, Ui.TEXT, true))

        subtitle = Ui.muted(this, "系统日历", 11.5f)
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

        emptyTitle = Ui.label(this, "这段时间没有日程", 15f, Ui.TEXT, true)
        emptyTitle.gravity = Gravity.CENTER
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = Ui.dp(this, 10f)
        emptyTitle.layoutParams = lp
        box.addView(emptyTitle)

        emptySub = Ui.muted(this, "系统日历里未来一年内都是空的，新建一条试试", 12f)
        emptySub.gravity = Gravity.CENTER
        val slp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        slp.topMargin = Ui.dp(this, 6f)
        emptySub.layoutParams = slp
        box.addView(emptySub)

        return box
    }

    private fun buildPermissionBox(): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.setPadding(Ui.dp(this, 34f), 0, Ui.dp(this, 34f), Ui.dp(this, 60f))

        val t = Ui.label(this, "需要读取系统日历", 16f, Ui.TEXT, true)
        t.gravity = Gravity.CENTER
        box.addView(t)

        val s = Ui.muted(
            this,
            "授予日历权限后，这里会显示你手机日历里已有的日程，" +
                "新建和删除也会直接写进系统日历，其他 App 能同步看到。",
            12.5f
        )
        s.gravity = Gravity.CENTER
        val slp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        slp.topMargin = Ui.dp(this, 10f)
        s.layoutParams = slp
        box.addView(s)

        val btn = Ui.button(this, "授予日历权限", true)
        btn.gravity = Gravity.CENTER
        val blp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        blp.topMargin = Ui.dp(this, 18f)
        btn.layoutParams = blp
        btn.setOnClickListener { askPermission() }
        box.addView(btn)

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
        add.setOnClickListener {
            if (!CalendarStore.hasPermission(this)) {
                askPermission()
                return@setOnClickListener
            }
            openEdit(null)
        }
        bottom.addView(add)

        return bottom
    }

    private fun askPermission() {
        permBox.visibility = View.VISIBLE
        listView.visibility = View.GONE
        emptyBox.visibility = View.GONE
        subtitle.text = "需要日历权限"
        requestPermissions(
            arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR),
            REQ_CAL
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CAL) {
            if (CalendarStore.hasPermission(this)) {
                permBox.visibility = View.GONE
                listView.visibility = View.VISIBLE
                load()
            } else {
                permBox.visibility = View.VISIBLE
                listView.visibility = View.GONE
                Toast.makeText(this, "没有日历权限就读不到系统日程", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (CalendarStore.hasPermission(this)) load()
    }

    private fun load() {
        if (!CalendarStore.hasPermission(this)) return
        val done = doneIds(this)
        val raw: List<Event> = if (viewMode == 0) {
            val nextMap = CalendarStore.nextOccurrences(this)
            CalendarStore.events(this).map { e ->
                val occ = nextMap[e.id]
                if (e.recurring && occ != null && occ > 0) {
                    val dur = if (e.allDay) 0L else (e.end - e.start).coerceAtLeast(60_000L)
                    e.copy(
                        start = occ,
                        end = if (e.allDay) Time.dayEnd(occ) else occ + dur
                    )
                } else e
            }
        } else {
            CalendarStore.instances(this, null)
        }

        var events = raw
            .filter { !it.canceled }
            .map { it.copy(done = done.contains(it.id)) }
            .filter { showDone || !it.done }
            .filter {
                if (query.isBlank()) true
                else it.title.contains(query, true) || it.note.contains(query, true)
            }

        val seriesCount = events.map { it.id }.distinct().size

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
        listView.visibility = View.VISIBLE
        permBox.visibility = View.GONE

        if (query.isNotBlank()) {
            subtitle.text = "搜索「$query」· ${events.size} 项"
            emptyTitle.text = "没搜到相关日程"
            emptySub.text = "换个关键词试试"
        } else {
            val todayCount = events.count {
                !it.done && Time.isSameDay(it.start, System.currentTimeMillis())
            }
            subtitle.text = if (viewMode == 0) {
                "$todayCount 项今天 · 共 $seriesCount 个日程"
            } else {
                "$todayCount 项今天 · ${events.size} 条 · $seriesCount 个日程"
            }
            emptyTitle.text = if (viewMode == 0) "系统日历里还没有日程" else "这段时间没有日程"
            emptySub.text = if (viewMode == 0) {
                "新建一条，会直接写进系统日历"
            } else {
                "日期视图只覆盖前后约一年，切到日程视图看全部"
            }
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
        val done = doneIds(this)
        if (done.contains(e.id)) done.remove(e.id) else done.add(e.id)
        saveDoneIds(this, done)
        load()
    }

    private fun openEdit(e: Event?) {
        val i = Intent(this, EditActivity::class.java)
        if (e != null) {
            i.putExtra("id", e.id)
            i.putExtra("calendar_id", e.calendarId)
        }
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
                    1 -> openEdit(e)
                    2 -> confirmDelete(e)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun confirmDelete(e: Event) {
        val clones = try {
            CalendarStore.clonesOf(this, e)
        } catch (t: Throwable) {
            emptyList()
        }
        val recExtra = if (e.recurring) "\n\n这是重复日程，删除会清掉整个系列。" else ""

        if (clones.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("删除日程")
                .setMessage("确定从系统日历中删除「${e.title}」？$recExtra")
                .setPositiveButton("删除") { _, _ -> deleteAll(listOf(e)) }
                .setNegativeButton("取消", null)
                .show()
            return
        }

        val names = clones.map { CalendarStore.calendarName(this, it.calendarId) }
            .distinct().joinToString("、")
        AlertDialog.Builder(this)
            .setTitle("系统里有 ${clones.size + 1} 份「${e.title}」")
            .setMessage(
                "这条日程在系统日历里存了 ${clones.size + 1} 份，分别在：${names}。" +
                    "只删一份的话，其他日历里那份还会显示。\n\n要一起删掉吗？$recExtra"
            )
            .setPositiveButton("全部删除") { _, _ -> deleteAll(listOf(e) + clones) }
            .setNeutralButton("只删这条") { _, _ -> deleteAll(listOf(e)) }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun deleteAll(list: List<Event>) {
        var ok = 0
        val failed = ArrayList<String>()

        for (x in list) {
            var deleted = false
            var reason = ""

            if (rootMode) {
                val r = RootShell.deleteEvent(this, x.id, CalendarStore.authority())
                deleted = r.first
                reason = r.second
                if (!deleted && r.second.contains("没有 su")) {
                    // root 不可用时退回普通删除
                    val normal = tryDeleteNormally(x)
                    deleted = normal.first
                    reason = normal.second
                }
            } else {
                val normal = tryDeleteNormally(x)
                deleted = normal.first
                reason = normal.second
            }

            if (deleted) ok++ else failed.add(CalendarStore.calendarName(this, x.calendarId) + "：" + reason)
        }

        val done = doneIds(this)
        for (x in list) done.remove(x.id)
        saveDoneIds(this, done)
        load()

        if (failed.isEmpty()) {
            Toast.makeText(this, "已删除 $ok 条", Toast.LENGTH_SHORT).show()
            return
        }

        val hint = if (rootMode) {
            "\n\nRoot 删除也失败了，说明是系统日历 provider 层面拒绝（同步账户的事件）。"
        } else if (RootShell.granted) {
            "\n\n这台机器有 root，可以到右上角菜单打开「Root 删除」再试一次。"
        } else {
            "\n\n这台机器没有 root（Shizuku 提供的是 shell 权限，不是 root），打不开 Root 删除。"
        }

        AlertDialog.Builder(this)
            .setTitle("有 ${failed.size} 条没删掉")
            .setMessage(failed.joinToString("\n") + hint)
            .setPositiveButton("好", null)
            .setNeutralButton("去系统日历删") { _, _ ->
                try {
                    val first = list[0]
                    val i = android.content.Intent(android.content.Intent.ACTION_VIEW)
                    i.data = android.content.ContentUris.withAppendedId(
                        android.provider.CalendarContract.Events.CONTENT_URI, first.id
                    )
                    startActivity(i)
                } catch (t: Throwable) {
                    Toast.makeText(this, "跳不过去，手动打开系统日历 App 删吧", Toast.LENGTH_LONG).show()
                }
            }
            .show()
    }

    private fun tryDeleteNormally(x: Event): Pair<Boolean, String> {
        return try {
            CalendarStore.delete(this, x.id)
            if (CalendarStore.loadOne(this, x.id) == null) {
                true to ""
            } else {
                val sync = CalendarStore.syncIdOf(this, x.id)
                false to if (!sync.isNullOrBlank()) {
                    "这是同步事件（_sync_id=$sync），系统禁止第三方删除"
                } else if (!CalendarStore.calendarWritable(this, x.calendarId)) {
                    "该日历是只读的"
                } else {
                    "provider 拒绝了删除，但没给原因"
                }
            }
        } catch (t: Throwable) {
            false to (t.javaClass.simpleName + "：" + (t.message ?: "删除失败"))
        }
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
            .setTitle("搜索系统日程")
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
            if (showDone) "隐藏已完成" else "显示已完成",
            if (viewMode == 0) "切换为：按日期展开" else "切换为：按日程列表",
            if (rootMode) "Root 删除：已开启" else "Root 删除：关闭",
            "查看系统日历列表",
            "关于 / 数据诊断"
        )
        AlertDialog.Builder(this)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> {
                        showDone = !showDone
                        load()
                    }
                    1 -> {
                        viewMode = if (viewMode == 0) 1 else 0
                        firstLoad = true
                        load()
                        Toast.makeText(
                            this,
                            if (viewMode == 0) "每个日程一条，数量和系统日历一致"
                            else "按日期展开，重复日程每次都会列出",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    2 -> toggleRoot()
                    3 -> showCalendars()
                    4 -> showAbout()
                }
            }
            .show()
    }

    private fun toggleRoot() {
        if (rootMode) {
            rootMode = false
            getSharedPreferences(SP, MODE_PRIVATE).edit().putBoolean(KEY_ROOT_DELETE, false).apply()
            Toast.makeText(this, "已关闭 Root 删除", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "正在申请 root，请在弹窗里允许…", Toast.LENGTH_LONG).show()
        Thread {
            val ok = RootShell.check()
            runOnUiThread {
                if (ok) {
                    rootMode = true
                    getSharedPreferences(SP, MODE_PRIVATE).edit().putBoolean(KEY_ROOT_DELETE, true).apply()
                    Toast.makeText(this, "已开启 Root 删除（uid=0）", Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("拿不到 root")
                        .setMessage(
                            RootShell.status +
                                "\n\nShizuku 只是把 shell 权限借给 App，不等于是 root；" +
                                "要用 root 删除，需要设备本身有 su（Magisk / KernelSU 之类）。" +
                                "\n\n没有 root 的话，多数同步日历事件只能到系统日历 App 里删。"
                        )
                        .setPositiveButton("好", null)
                        .show()
                }
            }
        }.start()
    }

    private fun showCalendars() {
        if (!CalendarStore.hasPermission(this)) {
            askPermission()
            return
        }
        val cals = CalendarStore.calendars(this)
        if (cals.isEmpty()) {
            Toast.makeText(this, "系统里没有找到任何日历账户", Toast.LENGTH_LONG).show()
            return
        }
        val lines = StringBuilder()
        for (c in cals) {
            lines.append(if (c.writable) "可写 · " else "只读 · ")
                .append(c.name)
                .append(if (c.account.isNotBlank()) "（${c.account}）" else "")
                .append("\n")
        }
        AlertDialog.Builder(this)
            .setTitle("系统日历（${cals.size} 个）")
            .setMessage(lines.toString())
            .setPositiveButton("好", null)
            .show()
    }

    private fun showAbout() {
        val diag = if (CalendarStore.hasPermission(this)) CalendarStore.diagnose(this) else "缺少日历权限"
        val shown = adapter.rows.count { it is ScheduleAdapter.Row.Item }
        AlertDialog.Builder(this)
            .setTitle("日程管家 1.6")
            .setMessage(
                "直接管理系统日历：读取手机里所有日历（含 Google、本地、厂商账户）已有的日程，" +
                    "新建、修改、删除都会写回系统日历，其他 App 同步可见。\n\n" +
                    "“完成标记”只存在于本 App（系统日历没有完成状态），不会改动系统数据。\n\n" +
                    "—— 诊断 ——\n$diag\n当前列表显示 $shown 条" +
                    (if (!showDone) "（已隐藏完成项）" else "") +
                    "\n\n包名 org.doubao.schedule"
            )
            .setPositiveButton("好", null)
            .setNeutralButton("重新扫描") { _, _ ->
                firstLoad = true
                load()
                Toast.makeText(this, "已重新读取", Toast.LENGTH_SHORT).show()
            }
            .show()
    }
}
