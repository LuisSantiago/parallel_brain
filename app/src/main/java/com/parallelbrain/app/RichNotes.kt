package com.parallelbrain.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Paint
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.TextPaint
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Stores readable plain text, not HTML or serialized UI state. */
object RichNotes {
 private val task = Regex("""^(\s*(?:[-*]\s+)?\[)([ xX])(\]\s*)(.*)$""")
 private val bullet = Regex("""^\s*[-*]\s+""")
 private val links = Regex("""\[([^\]\n]+)\]\((https?://[^\s)]+)\)|(https?://[^\s<>\[\]]+|www\.[^\s<>\[\]]+)""",RegexOption.IGNORE_CASE)

 fun hasFormatting(value: String) = value.lineSequence().any { task.matches(it) || bullet.containsMatchIn(it) || links.containsMatchIn(it) }

 fun safeUrl(raw: String): String? {
  val value=if(raw.startsWith("www.",true)) "https://"+raw else raw
  if(value.any { it.isWhitespace() || it.isISOControl() }) return null
  val uri=Uri.parse(value)
  if(!uri.scheme.equals("https",true) && !uri.scheme.equals("http",true)) return null
  return value.takeIf { !uri.host.isNullOrBlank() }
 }

 fun insert(field: EditText, value: String) {
  val a=field.selectionStart.coerceIn(0,field.length())
  val b=field.selectionEnd.coerceIn(0,field.length())
  val start=minOf(a,b);val end=maxOf(a,b)
  field.text.replace(start,end,value)
  field.requestFocus();field.setSelection(start+value.length)
 }

 fun insertLine(field: EditText, prefix: String) {
  val start=minOf(field.selectionStart,field.selectionEnd).coerceIn(0,field.length())
  val newline=if(start>0 && field.text[start-1]!='\n') "\n" else ""
  insert(field,newline+prefix)
 }

 private fun format(value:String,color:Int):CharSequence {
  val out=SpannableStringBuilder()
  var offset=0
  for(m in links.findAll(value)) {
   out.append(value.substring(offset,m.range.first))
   val markdown=m.groups[1]!=null
   val raw=if(markdown)m.groupValues[2] else m.groupValues[3]
   val trimmed=if(markdown)raw else raw.trimEnd('.',',',';',':','!', '?',')')
   val url=safeUrl(trimmed)
   if(url==null)out.append(m.value)
   else {
    val begin=out.length
    out.append(if(markdown)m.groupValues[1] else trimmed)
    out.setSpan(object:ClickableSpan() {
     override fun onClick(widget:View) {
      try { widget.context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }
      catch(e:ActivityNotFoundException) { Toast.makeText(widget.context,"No hay navegador disponible",Toast.LENGTH_SHORT).show() }
      catch(e:SecurityException) { Toast.makeText(widget.context,"No se pudo abrir el enlace",Toast.LENGTH_SHORT).show() }
     }
     override fun updateDrawState(ds:TextPaint) { ds.color=color;ds.isUnderlineText=true }
    },begin,out.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    if(!markdown)out.append(raw.substring(trimmed.length))
   }
   offset=m.range.last+1
  }
  out.append(value.substring(offset))
  return out
 }

 fun render(container: LinearLayout, value: String, ink: Int, accent: Int, onChange:(String)->Unit) {
  container.removeAllViews()
  val lines=value.split('\n').toMutableList()
  val c=container.context
  fun dp(n:Int)=(n*c.resources.displayMetrics.density+0.5f).toInt()
  fun label(content:String):TextView = TextView(c).apply {
   text=format(content,accent);textSize=14f;setTextColor(ink)
   if(links.containsMatchIn(content)) {
    movementMethod=LinkMovementMethod.getInstance();linksClickable=true
   }
   setPadding(0,dp(4),0,dp(4))
  }
  lines.forEachIndexed { index,line ->
   val match=task.matchEntire(line)
   if(match!=null) {
    val checked=match.groupValues[2].equals("x",true)
    val row=LinearLayout(c).apply { orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL }
    val box=CheckBox(c).apply {
     buttonTintList=ColorStateList.valueOf(accent);isChecked=checked
     contentDescription=(if(checked)"Desmarcar " else "Completar ")+match.groupValues[4]
     minHeight=dp(48)
     setOnCheckedChangeListener { _,yes ->
      val current=task.matchEntire(lines[index]) ?: return@setOnCheckedChangeListener
      lines[index]=current.groupValues[1]+(if(yes)"x" else " ")+current.groupValues[3]+current.groupValues[4]
      onChange(lines.joinToString("\n"))
     }
    }
    val title=label(match.groupValues[4]).apply {
     if(checked)paintFlags=paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
    }
    row.addView(box,LinearLayout.LayoutParams(dp(48),dp(48)))
    row.addView(title,LinearLayout.LayoutParams(0,-2,1f))
    container.addView(row)
   } else {
    val content=if(bullet.containsMatchIn(line)) "•  "+bullet.replaceFirst(line,"") else line
    container.addView(label(content))
   }
  }
 }
}
