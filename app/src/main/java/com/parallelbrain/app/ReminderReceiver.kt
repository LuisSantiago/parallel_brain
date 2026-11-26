package com.parallelbrain.app
import android.app.*
import android.content.*
import android.os.Build
import java.text.DateFormat
import java.util.Date

object Alerts {
 fun date(d:Long?)= d?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(it)) } ?: "Sin fecha"
 private fun manager(c:Context)=c.getSystemService(NotificationManager::class.java)
 private fun open(c:Context)=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun alarm(c:Context,id:Int)=PendingIntent.getBroadcast(c,id,Intent(c,ReminderReceiver::class.java).setAction("com.parallelbrain.DUE").putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 fun cancel(c:Context,id:Int) { c.getSystemService(AlarmManager::class.java).cancel(alarm(c,id));manager(c).cancel(id) }
 fun schedule(c:Context,r:Reminder) {
  cancel(c,r.id)
  val due=r.due ?: return
  if(r.archived || due<=System.currentTimeMillis()) return
  val a=c.getSystemService(AlarmManager::class.java)
  if(Build.VERSION.SDK_INT<31 || a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,alarm(c,r.id))
  else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,alarm(c,r.id))
 }
 fun channels(c:Context) {
  val n=manager(c)
  n.createNotificationChannel(NotificationChannel("active","Recordatorios activos",NotificationManager.IMPORTANCE_LOW).apply { lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
  n.createNotificationChannel(NotificationChannel("due","Avisos",NotificationManager.IMPORTANCE_HIGH).apply { lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
 }
 fun refresh(c:Context) {
  channels(c)
  val items=Store(c).use { it.list(false) }
  val n=manager(c)
  if(items.isEmpty()) { n.cancel(0);return }
  val style=Notification.InboxStyle()
  items.take(6).forEach { style.addLine(it.title+" · "+date(it.due)) }
  if(items.size>6)style.setSummaryText("+ "+(items.size-6)+" más")
  val notification=Notification.Builder(c,"active").setSmallIcon(R.drawable.ic_reminder).setContentTitle("Parallel Brain · "+items.size+" activos").setContentText(items.first().title+" · "+date(items.first().due)).setStyle(style).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open(c)).build()
  n.notify(0,notification)
 }
 fun due(c:Context,id:Int) {
  channels(c)
  val r=Store(c).use { it.list(false).firstOrNull { it.id==id } } ?: return
  manager(c).notify(id,Notification.Builder(c,"due").setSmallIcon(R.drawable.ic_reminder).setContentTitle(r.title).setContentText(r.description.ifBlank { date(r.due) }).setContentIntent(open(c)).setVisibility(Notification.VISIBILITY_PUBLIC).setAutoCancel(true).build())
  refresh(c)
 }
}
class ReminderReceiver:BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent) {
  if(intent.action=="com.parallelbrain.DUE") Alerts.due(context,intent.getIntExtra("id",-1))
  else { Store(context).use { s -> s.list(false).forEach { Alerts.schedule(context,it) } };Alerts.refresh(context) }
 }
}
