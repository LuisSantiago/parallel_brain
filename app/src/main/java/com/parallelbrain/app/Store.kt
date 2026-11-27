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
 val deadlineNotified: Boolean = false,
 val pinned: Boolean = false,
 val interval: Int = 0,
 val repeat: Int = 0,
 val days: Int = 0,
 val snoozedUntil: Long = 0,
 val deletedAt: Long = 0,
 val completedAt: Long = 0,
 val priority: Int = 1,
 val tags: String = "",
 val rank: Long = 0,
 val attachments: String = "[]"
)

object Preferences {
 private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
 fun theme(c: Context) = prefs(c).getString("theme", "dark") ?: "dark"
 fun theme(c: Context, value: String) { prefs(c).edit().putString("theme", value).apply() }
 fun minutes(c: Context) = prefs(c).getInt("minutes", 30).coerceIn(1,1440)
 fun minutes(c: Context, value: Int) { prefs(c).edit().putInt("minutes", value).apply() }
 fun quiet(c: Context) = prefs(c).getBoolean("quiet",false)
 fun quiet(c: Context,v:Boolean) { prefs(c).edit().putBoolean("quiet",v).apply() }
 fun quietStart(c: Context) = prefs(c).getInt("quietStart",1320)
 fun quietEnd(c: Context) = prefs(c).getInt("quietEnd",480)
 fun quietTimes(c: Context,start:Int,end:Int) { prefs(c).edit().putInt("quietStart",start).putInt("quietEnd",end).apply() }
 fun privateMode(c: Context) = prefs(c).getBoolean("privateMode",false)
 fun privateMode(c: Context,v:Boolean) { prefs(c).edit().putBoolean("privateMode",v).apply() }
 fun compact(c: Context) = prefs(c).getBoolean("compact",false)
 fun compact(c: Context,v:Boolean) { prefs(c).edit().putBoolean("compact",v).apply() }
 fun templates(c:Context)=prefs(c).getString("templates","[]") ?: "[]"
 fun templates(c:Context,v:String){prefs(c).edit().putString("templates",v).apply()}
 fun summary(c: Context) = prefs(c).getBoolean("summary", true)
 fun summary(c: Context, value: Boolean) { prefs(c).edit().putBoolean("summary", value).apply() }
}

class Store(context: Context): SQLiteOpenHelper(context,"brain.db",null,4) {
 override fun onCreate(db: SQLiteDatabase) {
  db.execSQL("CREATE TABLE reminders (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, description TEXT NOT NULL, due INTEGER, archived INTEGER NOT NULL DEFAULT 0, start_at INTEGER NOT NULL, next_at INTEGER NOT NULL, due_has_time INTEGER NOT NULL DEFAULT 1, deadline_notified INTEGER NOT NULL DEFAULT 0, pinned INTEGER NOT NULL DEFAULT 0, interval_min INTEGER NOT NULL DEFAULT 0, recurrence INTEGER NOT NULL DEFAULT 0, days INTEGER NOT NULL DEFAULT 0, snoozed_until INTEGER NOT NULL DEFAULT 0, deleted_at INTEGER NOT NULL DEFAULT 0, completed_at INTEGER NOT NULL DEFAULT 0, priority INTEGER NOT NULL DEFAULT 1, tags TEXT NOT NULL DEFAULT '', sort_rank INTEGER NOT NULL DEFAULT 0, attachments TEXT NOT NULL DEFAULT '[]')")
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
  if(oldVersion < 3) {
   listOf("pinned","interval_min","recurrence","days","snoozed_until").forEach { db.execSQL("ALTER TABLE reminders ADD COLUMN $it INTEGER NOT NULL DEFAULT 0") }
  }
  if(oldVersion<4) {
   val columns=listOf("deleted_at INTEGER NOT NULL DEFAULT 0","completed_at INTEGER NOT NULL DEFAULT 0","priority INTEGER NOT NULL DEFAULT 1","tags TEXT NOT NULL DEFAULT ''","sort_rank INTEGER NOT NULL DEFAULT 0","attachments TEXT NOT NULL DEFAULT '[]'")
   columns.forEach { db.execSQL("ALTER TABLE reminders ADD COLUMN $it") }
  }
 }
 fun list(archived: Boolean): List<Reminder> = rows("deleted_at=0 AND archived=?",arrayOf(if(archived)"1" else "0"))
 fun trash():List<Reminder> = rows("deleted_at>0",null)
 fun all():List<Reminder> = rows(null,null)
 private fun rows(where:String?,args:Array<String>?):List<Reminder> = readableDatabase.query("reminders",null,where,args,null,null,"pinned DESC, CASE WHEN sort_rank=0 THEN 1 ELSE 0 END, sort_rank, priority DESC, due IS NULL, due, id DESC").use { c ->
  buildList {
   while(c.moveToNext()) add(Reminder(c.getInt(0),c.getString(1),c.getString(2),if(c.isNull(3)) null else c.getLong(3),c.getInt(4)!=0,c.getLong(5),c.getLong(6),c.getInt(7)!=0,c.getInt(8)!=0,c.getInt(9)!=0,c.getInt(10),c.getInt(11),c.getInt(12),c.getLong(13),c.getLong(14),c.getLong(15),c.getInt(16),c.getString(17),c.getLong(18),c.getString(19)))
  }
 }
 fun save(r: Reminder): Int {
  val v = ContentValues().apply {
   put("title",r.title); put("description",r.description)
   if(r.due==null) putNull("due") else put("due",r.due)
   put("archived",if(r.archived)1 else 0); put("start_at",r.start); put("next_at",r.next)
   put("due_has_time",if(r.dueHasTime)1 else 0); put("deadline_notified",if(r.deadlineNotified)1 else 0);put("pinned",if(r.pinned)1 else 0);put("interval_min",r.interval);put("recurrence",r.repeat);put("days",r.days);put("snoozed_until",r.snoozedUntil);put("deleted_at",r.deletedAt);put("completed_at",r.completedAt);put("priority",r.priority);put("tags",r.tags);put("sort_rank",r.rank);put("attachments",r.attachments)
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
  writableDatabase.execSQL("UPDATE reminders SET next_at=CASE WHEN start_at > ? THEN start_at ELSE ? END WHERE archived=0 AND interval_min=0",arrayOf(now,now+minutes*60_000L))
 }
 fun find(id:Int):Reminder? = rows("id=?",arrayOf(id.toString())).firstOrNull()
 fun reorder(ids:List<Int>){val db=writableDatabase;db.beginTransaction();try{ids.forEachIndexed { index,id -> db.update("reminders",ContentValues().apply{put("sort_rank",index+1L)},"id=?",arrayOf(id.toString())) };db.setTransactionSuccessful()}finally{db.endTransaction()}}
 fun complete(id:Int):Boolean {
  val item=find(id) ?: return false
  if(item.archived || item.deletedAt>0)return false
  val now=System.currentTimeMillis()
  val next=Schedule.nextOccurrence(item,now)
  val db=writableDatabase
  db.beginTransaction()
  try {
   save(item.copy(archived=true,pinned=false,snoozedUntil=0,completedAt=now,repeat=if(next==null)item.repeat else 0,days=if(next==null)item.days else 0))
   if(next!=null)save(next.copy(id=0,completedAt=0))
   db.setTransactionSuccessful()
  } finally { db.endTransaction() }
  return true
 }
 fun importRows(rows:List<Reminder>):Int {
  val db=writableDatabase;db.beginTransaction()
  try {
   val known=all().map { it.copy(id=0) }.toMutableSet()
   var count=0
   rows.forEach { row -> val v=row.copy(id=0);if(known.add(v)){save(v);count++} }
   db.setTransactionSuccessful();return count
  } finally { db.endTransaction() }
 }
 fun delete(id: Int) { find(id)?.let {save(it.copy(deletedAt=System.currentTimeMillis()))} }
 fun purge(id:Int){writableDatabase.delete("reminders","id=? AND deleted_at>0",arrayOf(id.toString()))}
 fun restore(id:Int){find(id)?.let {save(it.copy(deletedAt=0,next=maxOf(System.currentTimeMillis(),it.start),snoozedUntil=0))}}
}
