package com.parallelbrain.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object Backup {
 fun write(c:Context,uri:Uri,s:Store,password:CharArray?=null) {
  val list=JSONArray()
  s.all().forEach { r->list.put(JSONObject().apply {
   put("title",r.title);put("description",r.description);put("due",r.due ?: JSONObject.NULL);put("archived",r.archived);put("start",r.start);put("next",r.next);put("dueHasTime",r.dueHasTime);put("deadlineNotified",r.deadlineNotified);put("pinned",r.pinned);put("interval",r.interval);put("repeat",r.repeat);put("days",r.days);put("snoozedUntil",r.snoozedUntil);put("deletedAt",r.deletedAt);put("completedAt",r.completedAt);put("priority",r.priority);put("tags",r.tags);put("rank",r.rank);put("attachments",r.attachments)
  }) }
  val media=JSONObject();var total=0L
  s.all().flatMap{Attachments.list(it.attachments)}.distinctBy{it.key}.forEach { item->
   val file=Attachments.file(c,item.key);require(file.exists());total+=file.length();require(total<=20_000_000)
   media.put(item.key,android.util.Base64.encodeToString(file.readBytes(),android.util.Base64.NO_WRAP))
  }
  val root=JSONObject().put("format","parallel-brain").put("version",2).put("reminders",list).put("media",media)
  val data=root.toString().toByteArray(Charsets.UTF_8);require(data.size<=30_000_000)
  val out=if(password==null)data else EncryptedBackup.seal(data,password)
  (c.contentResolver.openOutputStream(uri,"wt") ?: error("No output")).use{it.write(out)}
 }
 fun read(c:Context,uri:Uri,password:CharArray?=null):List<Reminder> {
  val bytes=(c.contentResolver.openInputStream(uri) ?: error("No input")).use { stream ->
   val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192)
   while(true){val n=stream.read(buf);if(n<0)break;require(out.size()+n<=31_000_000);out.write(buf,0,n)}
   out.toByteArray()
  }
  val root=JSONObject(String(if(password==null)bytes else EncryptedBackup.open(bytes,password),Charsets.UTF_8));require(root.getString("format")=="parallel-brain" && root.getInt("version") in 1..2)
  val media=root.optJSONObject("media") ?: JSONObject()
  val keys=media.keys();var total=0L
  while(keys.hasNext()){val key=keys.next();val data=android.util.Base64.decode(media.getString(key),android.util.Base64.DEFAULT);total+=data.size;require(total<=20_000_000);require(Attachments.put(c,data)==key)}
  val list=root.getJSONArray("reminders");require(list.length()<=10000)
  val now=System.currentTimeMillis()
  return (0 until list.length()).map { i->
   val o=list.getJSONObject(i);val title=o.getString("title");val desc=o.optString("description");require(title.isNotBlank() && title.length<=10000 && desc.length<=200000)
   val start=o.optLong("start",now).coerceIn(0,253402300799000L)
   val due=if(o.isNull("due"))null else o.getLong("due").coerceIn(0,253402300799000L)
   val days=o.optInt("days").coerceIn(0,127);val repeat=o.optInt("repeat").coerceIn(0,4)
   Reminder(title=title,description=desc,due=due,archived=o.optBoolean("archived"),start=start,next=o.optLong("next",start).coerceIn(0,253402300799000L),dueHasTime=o.optBoolean("dueHasTime",true),deadlineNotified=o.optBoolean("deadlineNotified"),pinned=o.optBoolean("pinned"),interval=o.optInt("interval").coerceIn(0,1440),repeat=if(repeat==4 && days==0)0 else repeat,days=days,snoozedUntil=o.optLong("snoozedUntil").coerceIn(0,253402300799000L),deletedAt=o.optLong("deletedAt").coerceAtLeast(0),completedAt=o.optLong("completedAt").coerceAtLeast(0),priority=o.optInt("priority",1).coerceIn(0,3),tags=o.optString("tags").take(1000),rank=o.optLong("rank").coerceAtLeast(0),attachments=Attachments.json(Attachments.list(o.optString("attachments","[]")).filter{Attachments.file(c,it.key).exists()}))
  }
 }
}
