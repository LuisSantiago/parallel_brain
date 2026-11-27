package com.parallelbrain.app

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService

class QuickTile : TileService() {
 override fun onClick() {
  super.onClick()
  val intent = Intent(this, MainActivity::class.java)
   .setAction("com.parallelbrain.NEW")
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
   val pending = PendingIntent.getActivity(this, 0, intent,
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
   startActivityAndCollapse(pending)
  } else {
   launchLegacy(intent)
  }
 }

 // The PendingIntent overload does not exist before API 34.
 // Keep the lint exception scoped to the guarded legacy call.
 @SuppressLint("StartActivityAndCollapseDeprecated")
 @Suppress("DEPRECATION")
 private fun launchLegacy(intent: Intent) {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
   startActivityAndCollapse(intent)
  }
 }
}
