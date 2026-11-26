package com.parallelbrain.app
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Reminder(val id:Int=0,val title:String,val description:String="",val due:Long?=null,val archived:Boolean=false)
class Store(context:Context):SQLiteOpenHelper(context,"brain.db",null,1) {
 override fun onCreate(db:SQLiteDatabase) { db.execSQL("CREATE TABLE reminders (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, description TEXT NOT NULL, due INTEGER, archived INTEGER NOT NULL DEFAULT 0)") }
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int) {}
 fun list(archived:Boolean):List<Reminder> = readableDatabase.query("reminders",null,"archived=?",arrayOf(if(archived)"1" else "0"),null,null,"due IS NULL, due, id DESC").use { c ->
  buildList { while(c.moveToNext()) add(Reminder(c.getInt(0),c.getString(1),c.getString(2),if(c.isNull(3))null else c.getLong(3),c.getInt(4)!=0)) }
 }
 fun save(r:Reminder):Int {
  val v=ContentValues().apply { put("title",r.title);put("description",r.description);if(r.due==null)putNull("due") else put("due",r.due);put("archived",if(r.archived)1 else 0) }
  return if(r.id==0) writableDatabase.insertOrThrow("reminders",null,v).toInt() else { writableDatabase.update("reminders",v,"id=?",arrayOf(r.id.toString()));r.id }
 }
 fun delete(id:Int) { writableDatabase.delete("reminders","id=?",arrayOf(id.toString())) }
}
