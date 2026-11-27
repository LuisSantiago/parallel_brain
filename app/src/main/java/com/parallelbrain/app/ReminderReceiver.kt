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
 private const val DONE="com.parallelbrain.DONE"
 private const val SNOOZE="com.parallelbrain.SNOOZE"
 fun date(d: Long?, hasTime: Boolean = true): String = d?.let {
  (if(hasTime) DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT) else DateFormat.getDateInstance(DateFormat.MEDIUM)).format(Date(it))
 } ?: "Sin fecha"
 private fun manager(c: Context) = c.getSystemService(NotificationManager::class.java)
 private fun open(c: Context) = PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 fun openReminder(c:Context,id:Int,snooze:Boolean=false):PendingIntent = PendingIntent.getActivity(c,id,Intent(c,MainActivity::class.java).setAction(if(snooze)"com.parallelbrain.CHOOSE_SNOOZE" else "com.parallelbrain.OPEN").putExtra("reminderId",id).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun command(c:Context,id:Int,action:String)=PendingIntent.getBroadcast(c,id,Intent(c,ReminderReceiver::class.java).setAction(action).putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun alarm(c: Context) = PendingIntent.getBroadcast(c,0,Intent(c,ReminderReceiver::class.java).setAction(TICK),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 fun exact(c: Context) = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
 private fun deadline(r: Reminder): Long? = if(r.deadlineNotified || !r.dueHasTime) null else r.due?.takeIf { it >= r.start }
 fun channels(c: Context) {
  val n=manager(c)
  n.createNotificationChannel(NotificationChannel("active","Recordatorios activos",NotificationManager.IMPORTANCE_LOW).apply { lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
  n.createNotificationChannel(NotificationChannel("urgent","Avisos urgentes",NotificationManager.IMPORTANCE_HIGH).apply { lockscreenVisibility=Notification.VISIBILITY_PRIVATE;enableVibration(true);vibrationPattern=longArrayOf(0,250,150,500,150,250);setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI,android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build()) })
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
  val now=System.currentTimeMillis()
  val at=rows.minOfOrNull { Schedule.allowed(c,maxOf(now,it.start,it.snoozedUntil,minOf(it.next,deadline(it) ?: Long.MAX_VALUE))) }
  if(at!=null) {
   val whenAt=maxOf(at,System.currentTimeMillis()+500L)
   try {
    if(exact(c)) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending)
    else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending)
   } catch(e: SecurityException) { a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending) }
  }
  refresh(c,rows)
  BrainWidget.refresh(c)
 }
 fun refresh(c: Context, items: List<Reminder> = Store(c).use { it.list(false) }) {
  channels(c)
  val n=manager(c)
  if(items.isEmpty() || !Preferences.summary(c)) { n.cancel(SUMMARY);return }
  if(Preferences.privateMode(c)) {
   n.notify(SUMMARY,Notification.Builder(c,"active").setSmallIcon(R.drawable.ic_reminder).setContentTitle("Parallel Brain").setContentText("Tienes recordatorios pendientes").setVisibility(Notification.VISIBILITY_SECRET).setOngoing(true).setContentIntent(open(c)).build());return
  }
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
  if(Schedule.allowed(c,now)>now){rebuild(c);return}
  val ready=mutableListOf<Reminder>()
  val n=manager(c)
  Store(c).use { s ->
   for(r in s.list(false)) {
    val hitDeadline=deadline(r)?.let { it<=now } ?: false
    val hitRepeat=r.next<=now
    if(now<r.start || now<r.snoozedUntil || (!hitDeadline && !hitRepeat)) continue
    ready.add(r)
    if(n.areNotificationsEnabled()) {
     val next=if(hitRepeat) now+Schedule.interval(c,r) else r.next
     s.advance(r.id,next,r.deadlineNotified || hitDeadline)
    } else {
     // Evita un bucle de alarmas mientras no hay permiso.
     s.advance(r.id,now+Schedule.interval(c,r),r.deadlineNotified || hitDeadline)
    }
   }
  }
  if(n.areNotificationsEnabled()) for(r in ready) {
   val body=listOf(r.description,date(r.due,r.dueHasTime)).filter { it.isNotBlank() }.joinToString("\n")
   val privateMode=Preferences.privateMode(c)
   val builder=Notification.Builder(c,if(r.priority==3)"urgent" else "due").setSmallIcon(R.drawable.ic_reminder)
    .setContentTitle(if(privateMode)"Recordatorio pendiente" else r.title).setContentText(if(privateMode)"Abre Parallel Brain" else date(r.due,r.dueHasTime)).setStyle(Notification.BigTextStyle().bigText(if(privateMode)"Abre Parallel Brain" else body))
    .setVisibility(if(privateMode)Notification.VISIBILITY_SECRET else Notification.VISIBILITY_PUBLIC).setContentIntent(openReminder(c,r.id)).setAutoCancel(true).setOnlyAlertOnce(false).setWhen(now)
    .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c,R.drawable.ic_reminder),"Hecho",command(c,r.id,DONE)).build())
    .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c,R.drawable.ic_reminder),"Posponer",openReminder(c,r.id,true)).build())
    .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c,R.drawable.ic_reminder),"Abrir",openReminder(c,r.id)).build())
   n.notify(r.id,builder.build())
  }
  rebuild(c)
 }
}
class ReminderReceiver: BroadcastReceiver() {
 override fun onReceive(context: Context,intent: Intent) {
  if(intent.action=="com.parallelbrain.DONE") {
   val id=intent.getIntExtra("id",-1)
   Store(context).use { it.complete(id) };Alerts.cancel(context,id);Alerts.rebuild(context)
  } else if(intent.action=="com.parallelbrain.TICK" || intent.action=="com.parallelbrain.DUE") Alerts.tick(context)
  else {
   Store(context).use { s -> s.list(false).forEach { Alerts.cancel(context,it.id) } }
   Alerts.rebuild(context)
  }
 }
}
