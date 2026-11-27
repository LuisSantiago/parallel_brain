package com.parallelbrain.app

import java.util.Calendar

data class ParsedDate(val title:String,val due:Long,val hasTime:Boolean,val repeat:Int=0)
object QuickDates {
 fun parse(text:String,now:Long=System.currentTimeMillis()):ParsedDate? {
  val c=Calendar.getInstance().apply{timeInMillis=now;set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}
  val relative=Regex("""(?i)\s+dentro de\s+(\d{1,3})\s+(minutos?|horas?)$""").find(text)
  if(relative!=null){val count=relative.groupValues[1].toInt();if(count==0)return null;c.add(if(relative.groupValues[2].startsWith("hora",true))Calendar.HOUR_OF_DAY else Calendar.MINUTE,count);return ParsedDate(text.substring(0,relative.range.first).trim(),c.timeInMillis,true)}
  val monthly=Regex("""(?i)\s+cada d[ií]a\s+(\d{1,2})$""").find(text)
  if(monthly!=null){val day=monthly.groupValues[1].toInt();if(day !in 1..28)return null;c.set(Calendar.DAY_OF_MONTH,day);c.set(Calendar.HOUR_OF_DAY,9);c.set(Calendar.MINUTE,0);if(c.timeInMillis<=now)c.add(Calendar.MONTH,1);return ParsedDate(text.substring(0,monthly.range.first).trim(),c.timeInMillis,true,3)}
  val match=Regex("""(?i)\s+(?:el\s+)?(hoy|mañana|lunes|martes|mi[eé]rcoles|jueves|viernes|s[aá]bado|domingo)(?:\s+a las?\s+(\d{1,2})(?::(\d{2}))?)?$""").find(text) ?: return null
  val day=match.groupValues[1].lowercase();val hour=match.groupValues[2].toIntOrNull();val minute=match.groupValues[3].toIntOrNull() ?: 0
  if(hour!=null && (hour !in 0..23 || minute !in 0..59))return null
  c.set(Calendar.HOUR_OF_DAY,hour ?: 9);c.set(Calendar.MINUTE,minute)
  if(day=="mañana")c.add(Calendar.DAY_OF_YEAR,1)
  else if(day!="hoy"){
   val target=when(day){ "lunes"->2;"martes"->3;"miércoles","miercoles"->4;"jueves"->5;"viernes"->6;"sábado","sabado"->7;else->1 }
   while(c.get(Calendar.DAY_OF_WEEK)!=target || c.timeInMillis<=now)c.add(Calendar.DAY_OF_YEAR,1)
  }
  return ParsedDate(text.substring(0,match.range.first).trim(),c.timeInMillis,hour!=null)
 }
}
