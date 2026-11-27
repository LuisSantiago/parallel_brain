package com.parallelbrain.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class Attachment(val key:String,val name:String,val mime:String)
object Attachments {
 private const val LIMIT=10_000_000
 private fun folder(c:Context)=File(c.filesDir,"attachments").apply{mkdirs()}
 fun file(c:Context,key:String):File {require(key.matches(Regex("[0-9a-f]{64}")));return File(folder(c),key)}
 fun list(value:String):List<Attachment> = try {
  val a=JSONArray(value);(0 until a.length()).mapNotNull { i->
   val o=a.getJSONObject(i);val key=o.getString("key");val mime=o.getString("mime")
   if(key.matches(Regex("[0-9a-f]{64}")) && (mime.startsWith("image/") || mime.startsWith("audio/"))) Attachment(key,o.getString("name"),mime) else null
  }
 }catch(e:Exception){emptyList()}
 fun json(items:List<Attachment>)=JSONArray().apply{items.forEach{put(JSONObject().put("key",it.key).put("name",it.name).put("mime",it.mime))}}.toString()
 fun copy(c:Context,uri:Uri):Attachment {
  val mime=c.contentResolver.getType(uri) ?: error("Unknown type")
  require(mime.startsWith("image/") || mime.startsWith("audio/"))
  val name=c.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null} ?: "Adjunto"
  val data=(c.contentResolver.openInputStream(uri) ?: error("No input")).use{stream->
   val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192)
   while(true){val n=stream.read(buf);if(n<0)break;require(out.size()+n<=LIMIT);out.write(buf,0,n)}
   out.toByteArray()
  }
  return Attachment(put(c,data),name.take(200),mime)
 }
 fun put(c:Context,data:ByteArray):String {
  require(data.size<=LIMIT)
  val key=MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it.toInt() and 255)}
  val dest=file(c,key);if(!dest.exists()){val tmp=File.createTempFile("attach-",".tmp",folder(c));try{tmp.writeBytes(data);if(!tmp.renameTo(dest)&&!dest.exists())error("Write failed")}finally{tmp.delete()}}
  return key
 }
}
