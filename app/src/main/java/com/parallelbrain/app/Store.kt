package com.parallelbrain.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Reminder(
 val id: Int = 0,
 val title: String,
 val description: String = "",
 val due: Long? = null,
 val archived: Boolean = false,
 val start: Long = System.currentTimeMillis(),
 val next: Long = start,
 val dueHasTime: Boolean = true,
 val deadlineNotified: Boolean = false
)

object Preferences {
 private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
 fun theme(c: Context) = prefs(c).getString("theme", "dark") ?: "dark"
 fun theme(c: Context, value: String) { prefs(c).edit().putString("theme", value).apply() }
 fun minutes(c: Context) = prefs(c).getInt("minutes", 30).coerceIn(1,1440)
 fun minutes(c: Context, value: Int) { prefs(c).edit().putInt("minutes", value).apply() }
 fun summary(c: Context) = prefs(c).getBoolean("summary", true)
 fun summary(c: Context, value: Boolean) { prefs(c).edit().putBoolean("summary", value).apply() }
}

class Store(context: Context): SQLiteOpenHelper(context,"brain.db",null,2) {
 override fun onCreate(db: SQLiteDatabase) {
  db.execSQL("CREATE TABLE reminders (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, description TEXT NOT NULL, due INTEGER, archived INTEGER NOT NULL DEFAULT 0, start_at INTEGER NOT NULL, next_at INTEGER NOT NULL, due_has_time INTEGER NOT NULL DEFAULT 1, deadline_notified INTEGER NOT NULL DEFAULT 0)")
 }
 override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
  if(oldVersion < 2) {
   db.execSQL("ALTER TABLE reminders ADD COLUMN start_at INTEGER NOT NULL DEFAULT 0")
   db.execSQL("ALTER TABLE reminders ADD COLUMN next_at INTEGER NOT NULL DEFAULT 0")
   db.execSQL("ALTER TABLE reminders ADD COLUMN due_has_time INTEGER NOT NULL DEFAULT 1")
   db.execSQL("ALTER TABLE reminders ADD COLUMN deadline_notified INTEGER NOT NULL DEFAULT 0")
   val now = System.currentTimeMillis()
   db.execSQL("UPDATE reminders SET start_at=?, next_at=?, deadline_notified=CASE WHEN due IS NOT NULL AND due < ? THEN 1 ELSE 0 END",arrayOf(now,now,now))
  }
 }
 fun list(archived: Boolean): List<Reminder> = readableDatabase.query("reminders",null,"archived=?",arrayOf(if(archived)"1" else "0"),null,null,"due IS NULL, due, id DESC").use { c ->
  buildList {
   while(c.moveToNext()) add(Reminder(c.getInt(0),c.getString(1),c.getString(2),if(c.isNull(3)) null else c.getLong(3),c.getInt(4)!=0,c.getLong(5),c.getLong(6),c.getInt(7)!=0,c.getInt(8)!=0))
  }
 }
 fun save(r: Reminder): Int {
  val v = ContentValues().apply {
   put("title",r.title); put("description",r.description)
   if(r.due==null) putNull("due") else put("due",r.due)
   put("archived",if(r.archived)1 else 0); put("start_at",r.start); put("next_at",r.next)
   put("due_has_time",if(r.dueHasTime)1 else 0); put("deadline_notified",if(r.deadlineNotified)1 else 0)
  }
  return if(r.id==0) writableDatabase.insertOrThrow("reminders",null,v).toInt() else {
   writableDatabase.update("reminders",v,"id=?",arrayOf(r.id.toString())); r.id
  }
 }
 fun updateDescription(id: Int, description: String) {
  writableDatabase.update("reminders",ContentValues().apply { put("description",description) },"id=?",arrayOf(id.toString()))
 }
 fun advance(id: Int, next: Long, deadlineNotified: Boolean) {
  writableDatabase.update("reminders",ContentValues().apply { put("next_at",next);put("deadline_notified",if(deadlineNotified)1 else 0) },"id=?",arrayOf(id.toString()))
 }
 fun changeInterval(minutes: Int) {
  val now=System.currentTimeMillis()
  writableDatabase.execSQL("UPDATE reminders SET next_at=CASE WHEN start_at > ? THEN start_at ELSE ? END WHERE archived=0",arrayOf(now,now+minutes*60_000L))
 }
 fun delete(id: Int) { writableDatabase.delete("reminders","id=?",arrayOf(id.toString())) }
}
