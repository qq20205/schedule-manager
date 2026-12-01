package org.doubao.schedule

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Db private constructor(ctx: Context) : SQLiteOpenHelper(
    ctx.applicationContext, "schedule.db", null, 1
) {
    companion object {
        @Volatile
        private var inst: Db? = null

        fun get(ctx: Context): Db = inst ?: synchronized(this) {
            inst ?: Db(ctx).also { inst = it }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE events(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT NOT NULL, " +
                "note TEXT NOT NULL DEFAULT '', " +
                "start INTEGER NOT NULL, " +
                "end INTEGER NOT NULL, " +
                "all_day INTEGER NOT NULL DEFAULT 0, " +
                "done INTEGER NOT NULL DEFAULT 0, " +
                "created INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL("CREATE INDEX idx_start ON events(start)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    }

    fun list(query: String?, includeDone: Boolean): List<Event> {
        val where = StringBuilder("1=1")
        if (!query.isNullOrBlank()) where.append(" AND (title LIKE ? OR note LIKE ?)")
        if (!includeDone) where.append(" AND done=0")
        val args = if (!query.isNullOrBlank()) arrayOf("%${query.trim()}%", "%${query.trim()}%") else null
        val out = ArrayList<Event>()
        readableDatabase.query(
            "events", null, where.toString(), args, null, null, "start ASC"
        ).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }

    fun get(id: Long): Event? {
        readableDatabase.query("events", null, "id=?", arrayOf(id.toString()), null, null, null).use { c ->
            if (c.moveToFirst()) return read(c)
        }
        return null
    }

    fun insert(e: Event): Long {
        val cv = ContentValues().apply {
            put("title", e.title)
            put("note", e.note)
            put("start", e.start)
            put("end", e.end)
            put("all_day", if (e.allDay) 1 else 0)
            put("done", if (e.done) 1 else 0)
            put("created", System.currentTimeMillis())
        }
        return writableDatabase.insert("events", null, cv)
    }

    fun update(e: Event) {
        val cv = ContentValues().apply {
            put("title", e.title)
            put("note", e.note)
            put("start", e.start)
            put("end", e.end)
            put("all_day", if (e.allDay) 1 else 0)
            put("done", if (e.done) 1 else 0)
        }
        writableDatabase.update("events", cv, "id=?", arrayOf(e.id.toString()))
    }

    fun setDone(id: Long, done: Boolean) {
        val cv = ContentValues().apply { put("done", if (done) 1 else 0) }
        writableDatabase.update("events", cv, "id=?", arrayOf(id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("events", "id=?", arrayOf(id.toString()))
    }

    fun clearDone(): Int = writableDatabase.delete("events", "done=1", null)

    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM events", null).use { c ->
            if (c.moveToFirst()) return c.getInt(0)
        }
        return 0
    }

    private fun read(c: android.database.Cursor): Event = Event(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        title = c.getString(c.getColumnIndexOrThrow("title")) ?: "",
        note = c.getString(c.getColumnIndexOrThrow("note")) ?: "",
        start = c.getLong(c.getColumnIndexOrThrow("start")),
        end = c.getLong(c.getColumnIndexOrThrow("end")),
        allDay = c.getInt(c.getColumnIndexOrThrow("all_day")) == 1,
        done = c.getInt(c.getColumnIndexOrThrow("done")) == 1
    )
}
