package com.parallelbrain.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Opens a pre-filled event; only the user can confirm saving it. */
object CalendarExport {
 fun open(activity:Activity,title:String,description:String,start:Long) {
  val end=start+30*60_000L
  val intent=Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).apply {
   setPackage("com.google.android.calendar")
   putExtra(CalendarContract.Events.TITLE,title)
   putExtra(CalendarContract.Events.DESCRIPTION,description)
   putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start)
   putExtra(CalendarContract.EXTRA_EVENT_END_TIME,end)
   putExtra(CalendarContract.Events.ALL_DAY,false)
  }
  try { activity.startActivity(intent);return }
  catch(e:ActivityNotFoundException) { /* Use Google Calendar in the browser. */ }
  catch(e:SecurityException) { /* The external activity is unavailable. */ }
  val format=SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'",Locale.US).apply { timeZone=TimeZone.getTimeZone("UTC") }
  val url=Uri.parse("https://calendar.google.com/calendar/render").buildUpon()
   .appendQueryParameter("action","TEMPLATE")
   .appendQueryParameter("text",title)
   .appendQueryParameter("details",description)
   .appendQueryParameter("dates",format.format(Date(start))+"/"+format.format(Date(end)))
   .build()
  try { activity.startActivity(Intent(Intent.ACTION_VIEW,url)) }
  catch(e:ActivityNotFoundException) { Toast.makeText(activity,"Instala Google Calendar o un navegador",Toast.LENGTH_LONG).show() }
  catch(e:SecurityException) { Toast.makeText(activity,"No se pudo abrir Google Calendar",Toast.LENGTH_LONG).show() }
 }
}
