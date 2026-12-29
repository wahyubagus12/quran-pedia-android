package com.quranpedia.android

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class HistoryEntry(val id: Long, val surah: Int, val ayah: Int, val ts: Long, val surahName: String)
data class BookmarkEntry(val id: Long, val surah: Int, val ayah: Int, val note: String, val tag: String, val ts: Long)
data class DzikirItem(val id: Long, val title: String, val arab: String, val latin: String, val meaning: String, val target: Int, val count: Int)
data class TrackerItem(val date: String, val key: String, val done: Boolean)

class Db(context: Context) : SQLiteOpenHelper(context.applicationContext, "quranpedia.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS history(id INTEGER PRIMARY KEY AUTOINCREMENT, surah INTEGER, ayah INTEGER, ts INTEGER)")
        db.execSQL("CREATE TABLE IF NOT EXISTS bookmarks(id INTEGER PRIMARY KEY AUTOINCREMENT, surah INTEGER, ayah INTEGER, note TEXT, tag TEXT, ts INTEGER)")
        db.execSQL("CREATE TABLE IF NOT EXISTS dzikir(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, arab TEXT, latin TEXT, meaning TEXT, target INTEGER, count INTEGER)")
        db.execSQL("CREATE TABLE IF NOT EXISTS tracker(date TEXT, key TEXT, done INTEGER, PRIMARY KEY(date,key))")
        db.execSQL("CREATE TABLE IF NOT EXISTS khatam(id INTEGER PRIMARY KEY, targetDays INTEGER, startDate INTEGER)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hist_ts ON history(ts)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) { }

    fun addHistory(surah: Int, ayah: Int) {
        try { writableDatabase.insert("history", null, ContentValues().apply {
            put("surah", surah); put("ayah", ayah); put("ts", System.currentTimeMillis())
        }) } catch (e: Exception) { }
    }

    fun history(limit: Int = 100): List<HistoryEntry> {
        val out = ArrayList<HistoryEntry>()
        try {
            cursor("SELECT id,surah,ayah,ts FROM history ORDER BY ts DESC LIMIT ?", arrayOf(limit.toString())) {
                val s = getInt(1); val a = getInt(2)
                out.add(HistoryEntry(getLong(0), s, a, getLong(3), "Surah $s"))
            }
        } catch (e: Exception) { }
        return out
    }

    fun deleteHistory(id: Long) {
        try { writableDatabase.delete("history", "id=?", arrayOf(id.toString())) } catch (e: Exception) { }
    }

    fun restoreHistory(e: HistoryEntry) {
        try { writableDatabase.insert("history", null, ContentValues().apply {
            put("surah", e.surah); put("ayah", e.ayah); put("ts", e.ts)
        }) } catch (ex: Exception) { }
    }

    fun clearHistory() {
        try { writableDatabase.delete("history", null, null) } catch (e: Exception) { }
    }

    fun addBookmark(surah: Int, ayah: Int, note: String, tag: String) {
        try {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put("surah", surah); put("ayah", ayah); put("note", note); put("tag", tag); put("ts", System.currentTimeMillis())
            }
            val existing = db.query("bookmarks", arrayOf("id"), "surah=? AND ayah=?", arrayOf(surah.toString(), ayah.toString()), null, null, null)
            if (existing.moveToFirst()) {
                db.update("bookmarks", cv, "id=?", arrayOf(existing.getLong(0).toString()))
            } else db.insert("bookmarks", null, cv)
            existing.close()
        } catch (e: Exception) { }
    }

    fun removeBookmark(surah: Int, ayah: Int) {
        try { writableDatabase.delete("bookmarks", "surah=? AND ayah=?", arrayOf(surah.toString(), ayah.toString())) } catch (e: Exception) { }
    }

    fun bookmark(surah: Int, ayah: Int): BookmarkEntry? {
        var res: BookmarkEntry? = null
        try { cursor("SELECT id,surah,ayah,note,tag,ts FROM bookmarks WHERE surah=? AND ayah=?", arrayOf(surah.toString(), ayah.toString())) {
            res = BookmarkEntry(getLong(0), getInt(1), getInt(2), getString(3) ?: "", getString(4) ?: "", getLong(5))
        } } catch (e: Exception) { }
        return res
    }

    fun bookmarks(): List<BookmarkEntry> {
        val out = ArrayList<BookmarkEntry>()
        try { cursor("SELECT id,surah,ayah,note,tag,ts FROM bookmarks ORDER BY ts DESC", null) {
            out.add(BookmarkEntry(getLong(0), getInt(1), getInt(2), getString(3) ?: "", getString(4) ?: "", getLong(5)))
        } } catch (e: Exception) { }
        return out
    }

    fun deleteBookmark(id: Long) { try { writableDatabase.delete("bookmarks", "id=?", arrayOf(id.toString())) } catch (e: Exception) { } }
    fun restoreBookmark(b: BookmarkEntry) {
        try { writableDatabase.insert("bookmarks", null, ContentValues().apply {
            put("surah", b.surah); put("ayah", b.ayah); put("note", b.note); put("tag", b.tag); put("ts", b.ts)
        }) } catch (e: Exception) { }
    }

    fun dzikirs(): List<DzikirItem> {
        val out = ArrayList<DzikirItem>()
        try { cursor("SELECT id,title,arab,latin,meaning,target,count FROM dzikir ORDER BY id DESC", null) {
            out.add(DzikirItem(getLong(0), getString(1) ?: "", getString(2) ?: "", getString(3) ?: "", getString(4) ?: "", getInt(5), getInt(6)))
        } } catch (e: Exception) { }
        return out
    }

    fun saveDzikir(id: Long, title: String, arab: String, latin: String, meaning: String, target: Int): Long {
        return try {
            val cv = ContentValues().apply {
                put("title", title); put("arab", arab); put("latin", latin); put("meaning", meaning); put("target", target)
            }
            if (id > 0) { writableDatabase.update("dzikir", cv, "id=?", arrayOf(id.toString())); id }
            else writableDatabase.insert("dzikir", null, cv)
        } catch (e: Exception) { -1L }
    }

    fun updateDzikirCount(id: Long, count: Int) {
        try { writableDatabase.execSQL("UPDATE dzikir SET count=? WHERE id=?", arrayOf(count, id)) } catch (e: Exception) { }
    }

    fun deleteDzikir(id: Long) { try { writableDatabase.delete("dzikir", "id=?", arrayOf(id.toString())) } catch (e: Exception) { } }

    fun setTracker(date: String, key: String, done: Boolean) {
        try { writableDatabase.insertWithOnConflict("tracker", null, ContentValues().apply {
            put("date", date); put("key", key); put("done", if (done) 1 else 0)
        }, SQLiteDatabase.CONFLICT_REPLACE) } catch (e: Exception) { }
    }

    fun tracker(date: String, key: String): Boolean {
        var res = false
        try { cursor("SELECT done FROM tracker WHERE date=? AND key=?", arrayOf(date, key)) { res = getInt(0) == 1 } } catch (e: Exception) { }
        return res
    }

    fun khatam(): Pair<Int, Long> {
        var res: Pair<Int, Long> = 30 to System.currentTimeMillis()
        try { cursor("SELECT targetDays,startDate FROM khatam WHERE id=1", null) { res = getInt(0) to getLong(1) } } catch (e: Exception) { }
        return res
    }

    fun setKhatam(days: Int, start: Long) {
        try { writableDatabase.insertWithOnConflict("khatam", null, ContentValues().apply {
            put("id", 1); put("targetDays", days.coerceIn(1, 365)); put("startDate", start)
        }, SQLiteDatabase.CONFLICT_REPLACE) } catch (e: Exception) { }
    }

    private fun cursor(sql: String, args: Array<String>?, block: android.database.Cursor.() -> Unit) {
        val c = readableDatabase.rawQuery(sql, args)
        try { while (c.moveToNext()) { c.block() } } catch (e: Exception) { } finally { c.close() }
    }
}
