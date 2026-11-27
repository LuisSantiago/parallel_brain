package com.parallelbrain.app
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
class QuickTile:TileService(){
 @Suppress("DEPRECATION")
 override fun onClick(){
  super.onClick()
  val intent=Intent(this,MainActivity::class.java).setAction("com.parallelbrain.NEW").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
  else startActivityAndCollapse(intent)
 }
}
