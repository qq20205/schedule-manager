package org.doubao.schedule

import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * 只用 su 做一件事：以 uid 0 调 content 命令删除日历事件。
 * 走 provider 而不直接改 sqlite，是为了让 trigger / 视图同步正常。
 */
object RootShell {

    data class Out(val exit: Int, val out: String, val err: String)

    @Volatile
    var granted: Boolean = false
        private set

    @Volatile
    var status: String = "未检测"
        private set

    fun exec(cmd: String, timeoutMs: Long = 20000): Out {
        var p: Process? = null
        try {
            p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(false).start()
            var out = ""
            val t = Thread {
                try {
                    BufferedReader(InputStreamReader(p!!.inputStream)).use { out = it.readText() }
                } catch (e: Exception) {
                }
            }
            t.isDaemon = true
            t.start()

            val deadline = System.currentTimeMillis() + timeoutMs
            var exit: Int? = null
            while (System.currentTimeMillis() < deadline) {
                try {
                    exit = p.exitValue()
                    break
                } catch (e: IllegalThreadStateException) {
                    Thread.sleep(40)
                }
            }
            if (exit == null) {
                try { p.destroy() } catch (e: Exception) {}
                return Out(-1, out.trim(), "timeout")
            }
            var err = ""
            try {
                err = p.errorStream?.let {
                    BufferedReader(InputStreamReader(it)).use { b -> b.readText() }
                } ?: ""
            } catch (e: Exception) {
            }
            t.join(300)
            return Out(exit, out.trim(), err.trim())
        } catch (e: Exception) {
            try { p?.destroy() } catch (e2: Exception) {}
            return Out(-2, "", e.message ?: "exec failed")
        }
    }

    /** 探测 root（部分 ROM 会在这里弹授权框，给 15 秒） */
    fun check(): Boolean {
        val r = exec("id", 15000)
        val all = (r.out + "\n" + r.err)
        granted = all.contains("uid=0")
        status = when {
            granted -> "已获得 root"
            r.exit == -2 -> "没有 su（Shizuku 提供的是 shell 权限，不是 root）"
            all.contains("Permission denied") || all.contains("not allowed") -> "su 被拒绝"
            else -> "su 不可用"
        }
        return granted
    }

    /** 用 root 通过 content 命令删事件，返回是否成功 */
    fun deleteEvent(ctx: android.content.Context, eventId: Long, authority: String): Pair<Boolean, String> {
        if (!granted) check()
        if (!granted) return false to status

        val o = exec("content delete --uri content://$authority/events/$eventId")
        val ok = CalendarStore.loadOne(ctx, eventId) == null
        if (ok) return true to "root 删除成功"
        val reason = (o.err.ifBlank { o.out }).ifBlank { "exit=${o.exit}" }
        return false to "content 删除失败：$reason"
    }
}
