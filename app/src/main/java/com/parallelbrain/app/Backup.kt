package com.parallelbrain.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object Backup {
 fun write(c:Context,uri:Uri,s:Store) {
  val list=JSONArray()
  s.all().forEach { r->list.put(JSONObject().apply {
   put("title",r.title);put("description",r.description);put("due",r.due ?: JSONObject.NULL);put("archived",r.archived);put("start",r.start);put("next",r.next);put("dueHasTime",r.dueHasTime);put("deadlineNotified",r.deadlineNotified);put("pinned",r.pinned);put("interval",r.interval);put("repeat",r.repeat);put("days",r.days);put("snoozedUntil",r.snoozedUntil);put("deletedAt",r.deletedAt);put("completedAt",r.completedAt);put("priority",r.priority);put("tags",r.tags);put("rank",r.rank)
  }) }
  val root=JSONObject().put("format","parallel-brain").put("version",1).put("reminders",list)
  (c.contentResolver.openOutputStream(uri,"wt") ?: error("No output")).bufferedWriter(Charsets.UTF_8).use {it.write(root.toString(2))}
 }
 fun read(c:Context,uri:Uri):List<Reminder> {
  val bytes=(c.contentResolver.openInputStream(uri) ?: error("No input")).use { stream ->
   val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192)
   while(true){val n=stream.read(buf);if(n<0)break;require(out.size()+n<=5_000_000);out.write(buf,0,n)}
   out.toByteArray()
  }
  val root=JSONObject(String(bytes,Charsets.UTF_8));require(root.getString("format")=="parallel-brain" && root.getInt("version")==1)
  val list=root.getJSONArray("reminders");require(list.length()<=10000)
  val now=System.currentTimeMillis()
  return (0 until list.length()).map { i->
   val o=list.getJSONObject(i);val title=o.getString("title");val desc=o.optString("description");require(title.isNotBlank() && title.length<=10000 && desc.length<=200000)
   val start=o.optLong("start",now).coerceIn(0,253402300799000L)
   val due=if(o.isNull("due"))null else o.getLong("due").coerceIn(0,253402300799000L)
   val days=o.optInt("days").coerceIn(0,127);val repeat=o.optInt("repeat").coerceIn(0,4)
   Reminder(title=title,description=desc,due=due,archived=o.optBoolean("archived"),start=start,next=o.optLong("next",start).coerceIn(0,253402300799000L),dueHasTime=o.optBoolean("dueHasTime",true),deadlineNotified=o.optBoolean("deadlineNotified"),pinned=o.optBoolean("pinned"),interval=o.optInt("interval").coerceIn(0,1440),repeat=if(repeat==4 && days==0)0 else repeat,days=days,snoozedUntil=o.optLong("snoozedUntil").coerceIn(0,253402300799000L),deletedAt=o.optLong("deletedAt").coerceAtLeast(0),completedAt=o.optLong("completedAt").coerceAtLeast(0),priority=o.optInt("priority",1).coerceIn(0,3),tags=o.optString("tags").take(1000),rank=o.optLong("rank").coerceAtLeast(0))
  }
 }
}
