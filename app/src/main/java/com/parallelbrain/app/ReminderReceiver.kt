package com.parallelbrain.app

import android.app.*
import android.content.*
import android.os.Build
import java.text.DateFormat
import java.util.Date

object Alerts {
 private const val TICK = "com.parallelbrain.TICK"
 private const val SUMMARY = 0
 private const val BATCH = -100
 fun date(d: Long?, hasTime: Boolean = true): String = d?.let {
  (if(hasTime) DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT) else DateFormat.getDateInstance(DateFormat.MEDIUM)).format(Date(it))
 } ?: "Sin fecha"
 private fun manager(c: Context) = c.getSystemService(NotificationManager::class.java)
 private fun open(c: Context) = PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun alarm(c: Context) = PendingIntent.getBroadcast(c,0,Intent(c,ReminderReceiver::class.java).setAction(TICK),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 fun exact(c: Context) = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
 private fun deadline(r: Reminder): Long? = if(r.deadlineNotified || !r.dueHasTime) null else r.due?.takeIf { it >= r.start }
 fun channels(c: Context) {
  val n=manager(c)
  n.createNotificationChannel(NotificationChannel("active","Recordatorios activos",NotificationManager.IMPORTANCE_LOW).apply { lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
  n.createNotificationChannel(NotificationChannel("due","Avisos de recordatorios",NotificationManager.IMPORTANCE_HIGH).apply { lockscreenVisibility=Notification.VISIBILITY_PUBLIC;enableVibration(true) })
 }
 fun cancel(c: Context,id: Int) {
  val legacy=PendingIntent.getBroadcast(c,id,Intent(c,ReminderReceiver::class.java).setAction("com.parallelbrain.DUE"),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
  if(legacy!=null) { c.getSystemService(AlarmManager::class.java).cancel(legacy);legacy.cancel() }
  manager(c).cancel(id)
  manager(c).cancel(BATCH)
 }
 fun rebuild(c: Context) {
  channels(c)
  val rows=Store(c).use { it.list(false) }
  val a=c.getSystemService(AlarmManager::class.java)
  val pending=alarm(c)
  a.cancel(pending)
  val at=rows.minOfOrNull { maxOf(it.start,minOf(it.next,deadline(it) ?: Long.MAX_VALUE)) }
  if(at!=null) {
   val whenAt=maxOf(at,System.currentTimeMillis()+500L)
   try {
    if(exact(c)) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending)
    else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending)
   } catch(e: SecurityException) { a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending) }
  }
  refresh(c,rows)
 }
 fun refresh(c: Context, items: List<Reminder> = Store(c).use { it.list(false) }) {
  channels(c)
  val n=manager(c)
  if(items.isEmpty() || !Preferences.summary(c)) { n.cancel(SUMMARY);return }
  val style=Notification.InboxStyle()
  items.take(6).forEach { style.addLine(it.title+" · "+date(it.due,it.dueHasTime)) }
  if(items.size>6)style.setSummaryText("+ "+(items.size-6)+" más")
  n.notify(SUMMARY,Notification.Builder(c,"active").setSmallIcon(R.drawable.ic_reminder)
   .setContentTitle("Parallel Brain · "+items.size+" activos").setContentText(items.first().title+" · "+date(items.first().due,items.first().dueHasTime))
   .setStyle(style).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open(c)).build())
 }
 fun tick(c: Context) {
  channels(c)
  val now=System.currentTimeMillis()
  val interval=Preferences.minutes(c)*60_000L
  val ready=mutableListOf<Reminder>()
  val n=manager(c)
  Store(c).use { s ->
   for(r in s.list(false)) {
    val hitDeadline=deadline(r)?.let { it<=now } ?: false
    val hitRepeat=r.next<=now
    if(now<r.start || (!hitDeadline && !hitRepeat)) continue
    ready.add(r)
    if(n.areNotificationsEnabled()) {
     val next=if(hitRepeat) now+interval else r.next
     s.advance(r.id,next,r.deadlineNotified || hitDeadline)
    } else {
     // Evita un bucle de alarmas mientras no hay permiso.
     s.advance(r.id,now+interval,r.deadlineNotified || hitDeadline)
    }
   }
  }
  if(ready.isNotEmpty() && n.areNotificationsEnabled()) {
   val first=ready.first()
   val style=Notification.InboxStyle()
   ready.take(6).forEach { style.addLine(it.title+" · "+date(it.due,it.dueHasTime)) }
   if(ready.size>6)style.setSummaryText("+ "+(ready.size-6)+" más")
   n.notify(BATCH,Notification.Builder(c,"due").setSmallIcon(R.drawable.ic_reminder)
    .setContentTitle(if(ready.size==1)first.title else ready.size.toString()+" recordatorios")
    .setContentText(if(ready.size==1)first.description.ifBlank { date(first.due,first.dueHasTime) } else "Tienes recordatorios pendientes")
    .setStyle(if(ready.size==1) Notification.BigTextStyle().bigText(listOf(first.description,date(first.due,first.dueHasTime)).filter { it.isNotBlank() }.joinToString("\n")) else style)
    .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open(c)).setAutoCancel(true).setOnlyAlertOnce(false).setWhen(now).build())
  }
  rebuild(c)
 }
}
class ReminderReceiver: BroadcastReceiver() {
 override fun onReceive(context: Context,intent: Intent) {
  if(intent.action=="com.parallelbrain.TICK" || intent.action=="com.parallelbrain.DUE") Alerts.tick(context)
  else {
   Store(context).use { s -> s.list(false).forEach { Alerts.cancel(context,it.id) } }
   Alerts.rebuild(context)
  }
 }
}
