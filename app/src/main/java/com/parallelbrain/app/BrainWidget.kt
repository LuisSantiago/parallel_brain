package com.parallelbrain.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class BrainWidget:AppWidgetProvider() {
 override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){refresh(context)}
 companion object {
  fun refresh(c:Context){
   val manager=AppWidgetManager.getInstance(c)
   val ids=manager.getAppWidgetIds(ComponentName(c,BrainWidget::class.java))
   if(ids.isEmpty())return
   val rows=if(Preferences.privateMode(c))emptyList() else Store(c).use {it.list(false).take(3)}
   val views=RemoteViews(c.packageName,R.layout.brain_widget)
   val plus=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).setAction("com.parallelbrain.NEW").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   views.setOnClickPendingIntent(R.id.widget_add,plus)
   val cards=intArrayOf(R.id.widget_row1,R.id.widget_row2,R.id.widget_row3)
   val labels=intArrayOf(R.id.widget_title1,R.id.widget_title2,R.id.widget_title3)
   val checks=intArrayOf(R.id.widget_done1,R.id.widget_done2,R.id.widget_done3)
   views.setTextViewText(R.id.widget_empty,if(Preferences.privateMode(c))"Modo privado" else "Todo al día")
   views.setViewVisibility(R.id.widget_empty,if(rows.isEmpty())View.VISIBLE else View.GONE)
   cards.indices.forEach { i->
    val item=rows.getOrNull(i)
    views.setViewVisibility(cards[i],if(item==null)View.GONE else View.VISIBLE)
    if(item!=null){
     views.setTextViewText(labels[i],item.title+"\n"+Alerts.date(item.due,item.dueHasTime))
     views.setOnClickPendingIntent(labels[i],Alerts.openReminder(c,item.id))
     val done=PendingIntent.getBroadcast(c,item.id,Intent(c,ReminderReceiver::class.java).setAction("com.parallelbrain.DONE").putExtra("id",item.id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
     views.setOnClickPendingIntent(checks[i],done)
    }
   }
   manager.updateAppWidget(ids,views)
  }
 }
}
