package com.parallelbrain.app

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/** Reveals explicit actions without completing or deleting on a swipe. */
class SwipeFrame(context:Context):FrameLayout(context) {
 private lateinit var card:View
 private lateinit var left:View
 private lateinit var right:View
 private var leftWidth=0f
 private var rightWidth=0f
 private var downX=0f
 private var downY=0f
 private var initial=0f
 private var dragging=false
 private val slop=ViewConfiguration.get(context).scaledTouchSlop
 fun bind(card:View,left:View,right:View,leftWidth:Int,rightWidth:Int){
  this.card=card;this.left=left;this.right=right;this.leftWidth=leftWidth.toFloat();this.rightWidth=rightWidth.toFloat()
 }
 private fun display(value:Float){
  card.translationX=value.coerceIn(-rightWidth,leftWidth)
  left.visibility=if(value>0)View.VISIBLE else View.INVISIBLE
  right.visibility=if(value<0)View.VISIBLE else View.INVISIBLE
 }
 private fun settle(value:Float){
  if(value>0)left.visibility=View.VISIBLE
  if(value<0)right.visibility=View.VISIBLE
  card.animate().translationX(value).setDuration(150).withEndAction{if(value==0f){left.visibility=View.INVISIBLE;right.visibility=View.INVISIBLE}}.start()
 }
 override fun onInterceptTouchEvent(e:MotionEvent):Boolean{
  if(!::card.isInitialized)return super.onInterceptTouchEvent(e)
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{card.animate().cancel();downX=e.rawX;downY=e.rawY;initial=card.translationX;dragging=false}
   MotionEvent.ACTION_MOVE->{
    val dx=e.rawX-downX;val dy=e.rawY-downY
    if(abs(dx)>slop && abs(dx)>abs(dy)*1.3f){
     dragging=true;parent.requestDisallowInterceptTouchEvent(true);display(initial+dx);return true
    }
   }
  }
  return false
 }
 override fun onTouchEvent(e:MotionEvent):Boolean{
  if(!dragging)return super.onTouchEvent(e)
  when(e.actionMasked){
   MotionEvent.ACTION_MOVE->display(initial+e.rawX-downX)
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
    val offset=card.translationX
    val target=if(e.actionMasked==MotionEvent.ACTION_CANCEL || abs(offset)<slop*2)0f else if(offset>0)leftWidth else -rightWidth
    dragging=false;parent.requestDisallowInterceptTouchEvent(false);settle(target)
    if(target!=0f)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
   }
  }
  return true
 }
}
