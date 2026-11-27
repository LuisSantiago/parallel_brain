package com.parallelbrain.app

import android.content.Context
import java.util.Calendar

object Schedule {
 fun interval(c:Context,r:Reminder)= (if(r.interval>0)r.interval else if(r.priority==3)5 else Preferences.minutes(c))*60_000L
 fun allowed(c:Context,at:Long):Long {
  if(!Preferences.quiet(c))return at
  val start=Preferences.quietStart(c);val end=Preferences.quietEnd(c)
  if(start==end)return at
  val cal=Calendar.getInstance().apply {timeInMillis=at}
  val minute=cal.get(Calendar.HOUR_OF_DAY)*60+cal.get(Calendar.MINUTE)
  val inside=if(start<end)minute in start until end else minute>=start || minute<end
  if(!inside)return at
  if(start>end && minute>=start)cal.add(Calendar.DAY_OF_YEAR,1)
  cal.set(Calendar.HOUR_OF_DAY,end/60);cal.set(Calendar.MINUTE,end%60);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0)
  return maxOf(at,cal.timeInMillis)
 }
 fun nextOccurrence(r:Reminder,now:Long):Reminder? {
  if(r.repeat==0)return null
  val anchor=r.due ?: r.start
  val c=Calendar.getInstance().apply {timeInMillis=anchor}
  val originalDay=c.get(Calendar.DAY_OF_MONTH)
  // Advance at least one occurrence, skipping missed periods.
  do {
   when(r.repeat) {
    1->c.add(Calendar.DAY_OF_YEAR,1)
    2->c.add(Calendar.WEEK_OF_YEAR,1)
    3->{c.set(Calendar.DAY_OF_MONTH,1);c.add(Calendar.MONTH,1);c.set(Calendar.DAY_OF_MONTH,minOf(originalDay,c.getActualMaximum(Calendar.DAY_OF_MONTH)))}
    4->{
     if(r.days==0)return null
     do {c.add(Calendar.DAY_OF_YEAR,1)} while(r.days and (1 shl ((c.get(Calendar.DAY_OF_WEEK)+5)%7))==0)
    }
    else->return null
   }
  }while(c.timeInMillis<=now)
  val nextAnchor=c.timeInMillis
  val shift=if(r.due!=null)(anchor-r.start).coerceAtLeast(0) else 0
  val start=maxOf(now,nextAnchor-shift)
  return r.copy(description=r.description.replace(Regex("""(?m)^(\s*(?:[-*]\s+)?\[)[xX](\])""")) { it.groupValues[1]+" "+it.groupValues[2] },due=if(r.due==null)null else nextAnchor,start=start,next=start,deadlineNotified=false,snoozedUntil=0)
 }
 fun tomorrow():Long=Calendar.getInstance().apply {add(Calendar.DAY_OF_YEAR,1);set(Calendar.HOUR_OF_DAY,9);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
}
