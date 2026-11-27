package com.parallelbrain.app

import android.Manifest
import android.app.*
import android.content.Intent
import android.text.TextWatcher
import android.text.Editable
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import kotlin.math.abs

class MainActivity: Activity() {
 private lateinit var store: Store
 private var archived=false
 private var screen="home"
 private var editing: Reminder?=null
 private var due: Long?=null
 private var hasTime=false
 private var start=0L
 private var fromNow=true
 private var dark=false
 private var query=""
 private var editInterval=0
 private var editRepeat=0
 private var editDays=0
 private var editPinned=false
 private var editorAdvanced=false
 private var editorPreview=false
 private var editorBaseline=""
 private var editPriority=1
 private var editTags=""
 private var editAttachments="[]"
 private var trashMode=false
 private var filter="Todo"
 private var tagFilter=""
 private val selected=mutableSetOf<Int>()
 private var undoNote:Reminder?=null
 private var player:android.media.MediaPlayer?=null
 private var draftPassword:CharArray?=null
 private val bg get()=color(if(dark)"#000000" else "#F5F5F5")
 private val surface get()=color(if(dark)"#141414" else "#FFFFFF")
 private val muted get()=color(if(dark)"#B4B4B4" else "#626262")
 private val ink get()=color(if(dark)"#F7F7F7" else "#151515")
 private val accent get()=color(if(dark)"#FF6974" else "#B91C2D")
 private val onAccent get()=Color.WHITE
 private val primaryFill get()=color("#B91C2D")
 private val line get()=color(if(dark)"#323232" else "#DDDDDD")
 private val mint get()=color(if(dark)"#FF9BA2" else "#A71929")
 private fun color(s:String)=Color.parseColor(s)
 private fun dp(n:Int)=(n*resources.displayMetrics.density+0.5f).toInt()
 private fun text(id:Int)=findViewById<TextView>(id)
 private fun shape(fill:Int,radius:Int=16,stroke:Int?=null)=GradientDrawable().apply {
  setColor(fill);cornerRadius=dp(radius).toFloat();if(stroke!=null)setStroke(dp(1),stroke)
 }
 private fun click(view:View,fill:Int,radius:Int=16,stroke:Int?=null,action:()->Unit) {
  view.background=RippleDrawable(ColorStateList.valueOf(if(dark)0x22FFFFFF else 0x16000000),shape(fill,radius,stroke),null)
  view.isClickable=true;view.isFocusable=true;view.setOnClickListener { action() }
 }
 override fun onCreate(state:Bundle?) {
  dark=when(Preferences.theme(this)) {
   "dark"->true; "light"->false
   else->resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
  }
  setTheme(if(dark)R.style.ParallelDark else R.style.ParallelLight)
  super.onCreate(state)
  store=Store(this)
  archived=state?.getBoolean("archived") ?: false;query=state?.getString("query").orEmpty();trashMode=state?.getBoolean("trashMode") ?: false;filter=state?.getString("filter") ?: "Todo";tagFilter=state?.getString("tagFilter").orEmpty()
  if(state?.getString("screen")=="settings") showSettings(false)
  else if(state?.getString("screen")=="editor") {
   val id=state.getInt("editId")
   val r=(store.list(false)+store.list(true)).firstOrNull { it.id==id }
   showEditor(r,false,state)
  } else showHome(false)
  if(state==null) handleIntent(intent)
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED && !getPreferences(MODE_PRIVATE).getBoolean("asked",false)) {
   getPreferences(MODE_PRIVATE).edit().putBoolean("asked",true).apply()
   requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),1)
  }
 }
 override fun onResume() { super.onResume();if(::store.isInitialized){ Alerts.rebuild(this);if(screen=="home")renderList(false) } }
 override fun onNewIntent(intent:Intent) {super.onNewIntent(intent);setIntent(intent);handleIntent(intent)}
 private fun handleIntent(intent:Intent) {
  when(intent.action) {
   Intent.ACTION_SEND -> { val shared=intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty();if(shared.isNotBlank()){showEditor(null);text(R.id.title_input).text=intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() } ?: "Contenido compartido";text(R.id.description_input).text=shared} }
   "com.parallelbrain.NEW"->showEditor(null)
   "com.parallelbrain.OPEN","com.parallelbrain.CHOOSE_SNOOZE" -> { val item=store.find(intent.getIntExtra("reminderId",-1))?.takeIf{it.deletedAt==0L} ?: return;showEditor(item);if(intent.action=="com.parallelbrain.CHOOSE_SNOOZE" && !item.archived)chooseSnooze(item) }
  }
 }
 private fun chooseSnooze(r:Reminder) {
  AlertDialog.Builder(this).setTitle("Posponer aviso").setItems(arrayOf("10 minutos","1 hora","Mañana a las 09:00")) { _,i ->
   val current=store.find(r.id) ?: return@setItems
   if(current.archived)return@setItems
   val at=when(i){0->System.currentTimeMillis()+600_000L;1->System.currentTimeMillis()+3_600_000L;else->Schedule.tomorrow()}
   store.save(current.copy(next=at,snoozedUntil=at));Alerts.cancel(this,r.id);Alerts.rebuild(this);if(screen=="home")renderList(false);Toast.makeText(this,"Pospuesto hasta "+Alerts.date(at),Toast.LENGTH_SHORT).show()
  }.show()
 }
 override fun onRequestPermissionsResult(code:Int,permissions:Array<String>,results:IntArray) {
  super.onRequestPermissionsResult(code,permissions,results);Alerts.rebuild(this)
 }
 override fun onDestroy() { player?.release();draftPassword?.fill('\u0000');store.close();super.onDestroy() }
 override fun onSaveInstanceState(out:Bundle) {
  super.onSaveInstanceState(out)
  out.putString("screen",screen);out.putBoolean("archived",archived);out.putString("query",query);out.putBoolean("trashMode",trashMode);out.putString("filter",filter);out.putString("tagFilter",tagFilter)
  if(screen=="editor") {
   out.putInt("editId",editing?.id ?: 0);out.putString("title",text(R.id.title_input).text.toString())
   out.putString("desc",text(R.id.description_input).text.toString());out.putLong("due",due ?: -1)
   out.putInt("editInterval",editInterval);out.putInt("editRepeat",editRepeat);out.putInt("editDays",editDays);out.putBoolean("editorAdvanced",editorAdvanced);out.putBoolean("editorPreview",editorPreview);out.putString("editorBaseline",editorBaseline);out.putBoolean("editPinned",editPinned);out.putInt("editPriority",editPriority);out.putString("editTags",editTags);out.putString("editAttachments",editAttachments)
   out.putBoolean("hasTime",hasTime);out.putLong("start",start);out.putBoolean("fromNow",fromNow)
  }
 }
 @Suppress("DEPRECATION")
 override fun onBackPressed() {
  if(screen=="home" && (trashMode || selected.isNotEmpty())){trashMode=false;selected.clear();renderList(false)}else if(screen=="home") super.onBackPressed() else if(screen=="editor") closeEditor() else leaveScreen()
 }
 private fun editorSnapshot():String=org.json.JSONArray().apply{put(text(R.id.title_input).text.toString());put(text(R.id.description_input).text.toString());put(due ?: org.json.JSONObject.NULL);put(hasTime);put(if(fromNow)0L else start);put(fromNow);put(editInterval);put(editRepeat);put(editDays);put(editPinned);put(editPriority);put(editTags);put(editAttachments)}.toString()
 private fun closeEditor(){
  if(editorSnapshot()==editorBaseline){leaveScreen();return}
  AlertDialog.Builder(this).setTitle("¿Descartar cambios?").setMessage("Los cambios sin guardar se perderán.").setNegativeButton("Seguir editando",null).setPositiveButton("Descartar"){_,_->leaveScreen()}.show()
 }
 private fun leaveScreen() {
  (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(currentFocus?.windowToken,0)
  showHome(true)
 }
 @Suppress("DEPRECATION")
 private fun layout(id:Int,animate:Boolean,forward:Boolean=true) {
  setContentView(id)
  window.statusBarColor=bg;window.navigationBarColor=bg
  window.decorView.systemUiVisibility=if(dark)0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  val root=findViewById<View>(R.id.root)
  root.setBackgroundColor(bg)
  root.setPadding(dp(20),dp(12),dp(20),dp(12))
  if(Build.VERSION.SDK_INT>=35) root.setOnApplyWindowInsetsListener { v,i ->
   val b=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
   val keyboard=i.getInsets(WindowInsets.Type.ime())
   v.setPadding(dp(20)+b.left,dp(12)+b.top,dp(20)+b.right,dp(12)+maxOf(b.bottom,keyboard.bottom));i
  }
  root.requestApplyInsets()
  if(animate) {
   root.alpha=0f;root.translationX=dp(if(forward)24 else -24).toFloat()
   root.animate().alpha(1f).translationX(0f).setDuration(210).start()
  }
 }
 private fun title(id:Int) { text(id).setTextColor(ink) }
 private fun secondary(id:Int) { text(id).setTextColor(muted) }
 private fun action(id:Int,primary:Boolean=false,callback:()->Unit) {
  val v=text(id);v.setTextColor(if(primary)onAccent else accent)
  click(v,if(primary)primaryFill else surface,16,if(primary)null else line,callback)
 }
 private fun editorIcon(id:Int,drawable:Int,callback:()->Unit){
  val v=text(id)
  val icon=getDrawable(drawable)?.mutate()
  icon?.setTint(ink)
  icon?.setBounds(0,0,dp(22),dp(22))
  v.setCompoundDrawables(null,icon,null,null);v.compoundDrawablePadding=0
  v.setPadding(0,dp(13),0,0)
  click(v,Color.TRANSPARENT,24,null,callback)
  if(Build.VERSION.SDK_INT>=26)v.tooltipText=v.contentDescription
 }
 private fun editorRow(id:Int,callback:()->Unit){
  val v=text(id);v.setTextColor(ink)
  click(v,Color.TRANSPARENT,12,null,callback)
 }
 private fun showHome(animate:Boolean=true) {
  screen="home";editing=null;layout(R.layout.activity_main,animate,false)
  title(R.id.heading);secondary(R.id.subheading);secondary(R.id.hint)
  action(R.id.settings) { showSettings() }
  action(R.id.add,true) { showEditor(null) }
  click(text(R.id.add),primaryFill,40) { showEditor(null) }
  action(R.id.filters){chooseFilter()}
  action(R.id.calendar_view){showCalendar()}
  action(R.id.trash_view){trashMode=!trashMode;selected.clear();renderList(true)}
  action(R.id.undo){undoNote?.let {previous->store.find(previous.id)?.let{store.save(it.copy(deletedAt=previous.deletedAt,archived=previous.archived,completedAt=previous.completedAt,pinned=previous.pinned,next=previous.next,snoozedUntil=previous.snoozedUntil))};undoNote=null;Alerts.rebuild(this);renderList(false)}}
  action(R.id.bulk){bulkActions()}
  val tabs=findViewById<View>(R.id.tabs);tabs.background=shape(line,18)
  val search=findViewById<EditText>(R.id.search_input)
  search.setTextColor(ink);search.setHintTextColor(muted);search.background=shape(surface,14);search.setPadding(dp(14),0,dp(14),0);search.setText(query)
  search.addTextChangedListener(object:TextWatcher {override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){query=s.toString();renderList(false)};override fun afterTextChanged(s:Editable?){} })
  findViewById<View>(R.id.root).isFocusableInTouchMode=true;findViewById<View>(R.id.root).requestFocus()
  renderList(false)
 }
 private fun renderList(animate:Boolean) {
  val list=findViewById<LinearLayout>(R.id.list)
  val active=store.list(false);val done=store.list(true)
  text(R.id.subheading).text=if(active.isEmpty())"Todo al día" else "${active.size} pendientes"
  text(R.id.undo).visibility=if(undoNote==null)View.GONE else View.VISIBLE
  text(R.id.bulk).visibility=if(selected.isEmpty())View.GONE else View.VISIBLE
  text(R.id.bulk).text="Acciones · "+selected.size
  text(R.id.filters).text=filter+(if(tagFilter.isBlank())"" else " · "+tagFilter)
  text(R.id.trash_view).text=if(trashMode)"Salir" else "Papelera"
  val a=text(R.id.active);val b=text(R.id.archived)
  a.text="Actuales · ${active.size}";b.text="Hechos · ${done.size}"
  listOf(a,b).forEachIndexed { index,v ->
   val selected=!trashMode && archived==(index==1)
   v.setTextColor(if(selected)ink else muted);v.setTypeface(null,if(selected)Typeface.BOLD else Typeface.NORMAL)
   click(v,if(selected)surface else line,14) { if(trashMode || archived!=(index==1)){trashMode=false;this.selected.clear();archived=index==1;renderList(true)} }
  }
  text(R.id.hint).text=if(trashMode)"Papelera · desliza para restaurar o borrar" else "Desliza para ver acciones · mantén pulsado para seleccionar"
  list.removeAllViews()
  val base=if(trashMode)store.trash() else if(query.isBlank()) {if(archived)done else active} else active+done
  val today=Calendar.getInstance()
  val items=base.filter { r->
   val date=r.due?.let{Calendar.getInstance().apply{timeInMillis=it}}
   val isToday=date!=null && date.get(Calendar.YEAR)==today.get(Calendar.YEAR) && date.get(Calendar.DAY_OF_YEAR)==today.get(Calendar.DAY_OF_YEAR)
   val dateMatches=trashMode || when(filter){"Hoy"->isToday;"Próximos"->r.due!=null && r.due>System.currentTimeMillis() && !isToday;"Sin fecha"->r.due==null;"Urgentes"->r.priority==3;else->true}
   dateMatches && (trashMode || tagFilter.isBlank() || r.tags.split(",").any{it.trim().equals(tagFilter,true)}) && (query.isBlank() || r.title.contains(query,true) || r.description.contains(query,true) || r.tags.contains(query,true))
  }
  if(items.isEmpty()) {
   val empty=TextView(this).apply {
    text=if(trashMode)"La papelera está vacía" else if(archived)"Aquí aparecerán tus recordatorios hechos." else "Nada pendiente.\nPulsa + para añadir un recordatorio."
    gravity=Gravity.CENTER;textSize=16f;setTextColor(muted);setPadding(dp(12),dp(64),dp(12),dp(40))
   }
   list.addView(empty)
  }
  var previous=""
  items.forEach { r ->
   val section=when {trashMode->"PAPELERA";query.isNotBlank()->if(r.archived)"HECHOS" else "ACTUALES";r.archived->"HECHOS";r.pinned->"FIJADOS";r.due!=null->"CON FECHA";else->"SIN FECHA"}
   if(section!=previous){list.addView(TextView(this).apply {text=section;textSize=12f;setTextColor(muted);setPadding(dp(4),dp(10),0,dp(8))});previous=section}
   addCard(list,r)
  }
  if(animate) { list.alpha=0f;list.translationY=dp(8).toFloat();list.animate().alpha(1f).translationY(0f).setDuration(180).start() }
 }
 private fun addCard(list:LinearLayout,r:Reminder) {
  val frame=SwipeFrame(this).apply { background=shape(if(dark)color("#541923") else color("#F9DDE0"),20);clipToOutline=true }
  val left=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
  val right=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
  fun smallAction(parent:LinearLayout,label:String,callback:()->Unit){
   val v=TextView(this).apply{text=label;gravity=Gravity.CENTER;setTextColor(Color.WHITE);textSize=12f}
   click(v,primaryFill,10){callback()};parent.addView(v,LinearLayout.LayoutParams(dp(78),dp(56)).apply{marginEnd=dp(3)})
  }
  smallAction(left,if(r.archived || r.deletedAt>0)"Restaurar" else "Hecho"){if(r.deletedAt>0){store.restore(r.id);Alerts.rebuild(this);renderList(false)}else toggle(r)}
  smallAction(left,"Borrar"){removeNote(r)}
  if(!r.archived && r.deletedAt==0L)smallAction(right,"Posponer"){chooseSnooze(r);renderList(false)}
  smallAction(right,"Borrar"){removeNote(r)}
  frame.addView(left,FrameLayout.LayoutParams(-2,-1,Gravity.START))
  frame.addView(right,FrameLayout.LayoutParams(-2,-1,Gravity.END))
  left.visibility=View.INVISIBLE;right.visibility=View.INVISIBLE
  val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;background=shape(surface,20,line);setPadding(dp(16),dp(12),dp(16),dp(12));minimumHeight=dp(76) }
  val heading=TextView(this).apply { text=(if(r.pinned)"◆  " else "")+r.title;textSize=18f;setTextColor(ink);setTypeface(null,Typeface.BOLD) }
  card.addView(heading)
  if(Attachments.list(r.attachments).isNotEmpty())card.addView(TextView(this).apply{text="Adjuntos: "+Attachments.list(r.attachments).size;setTextColor(muted);textSize=12f})
  if(r.priority!=1 || r.tags.isNotBlank())card.addView(TextView(this).apply{text=listOf(if(r.priority!=1)priorityName(r.priority) else "",r.tags).filter{it.isNotBlank()}.joinToString(" · ");setTextColor(accent);textSize=12f})
  if(r.completedAt>0 && r.archived)card.addView(TextView(this).apply{text="Hecho: "+Alerts.date(r.completedAt);setTextColor(muted);textSize=12f})
  if(r.description.isNotBlank() && !Preferences.compact(this)) {
   val notes=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(0,dp(6),0,0) }
   val lines=r.description.split('\n');val previewLines=lines.take(8);val tail=lines.drop(8)
   val preview=previewLines.joinToString("\n")
   if(preview.length>1400)notes.addView(TextView(this).apply{text=preview.take(500)+"…";setTextColor(muted);textSize=14f}) else RichNotes.render(notes,preview,muted,accent) { updated ->
    store.updateDescription(r.id,(listOf(updated)+tail).joinToString("\n"))
    Alerts.refresh(this)
    renderList(false)
   }
   card.addView(notes)
   if(tail.isNotEmpty() || preview.length>1400)card.addView(TextView(this).apply{text="Ver descripción completa";setTextColor(accent);minHeight=dp(40);gravity=Gravity.CENTER_VERTICAL;setOnClickListener{showEditor(r)}})
  }
  val overdue=r.due?.let { it<System.currentTimeMillis() && r.dueHasTime } ?: false
  card.addView(TextView(this).apply { text=Alerts.date(r.due,r.dueHasTime);textSize=13f;setTextColor(if(!r.archived && overdue)color(if(dark)"#FFAB9C" else "#B84232") else accent);setPadding(0,dp(10),0,0) })
  if(!r.archived && r.start>System.currentTimeMillis())card.addView(TextView(this).apply { text="Avisar desde "+Alerts.date(r.start);textSize=12f;setTextColor(muted);setPadding(0,dp(4),0,0) })
  if(r.snoozedUntil>System.currentTimeMillis() && !r.archived)card.addView(TextView(this).apply {text="Pospuesto hasta "+Alerts.date(r.snoozedUntil);setTextColor(muted);textSize=12f})
  if(r.repeat>0 && !r.archived)card.addView(TextView(this).apply {text="Recurrente · "+repeatName(r.repeat);setTextColor(muted);textSize=12f})
  if(r.due!=null && r.dueHasTime && r.deletedAt==0L && !Preferences.compact(this)) {
   val calendar=TextView(this).apply {
    text="Importar a Google Calendar";textSize=13f;setTextColor(accent);gravity=Gravity.CENTER_VERTICAL;minHeight=dp(48);setPadding(dp(12),0,dp(12),0)
   }
   click(calendar,bg,12,line) { CalendarExport.open(this,r.title,r.description,r.due) }
   card.addView(calendar,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(12) })
  }
  card.isClickable=true;card.isFocusable=true
  card.setOnClickListener {
   if(card.translationX!=0f){card.animate().translationX(0f).setDuration(150).start();left.visibility=View.INVISIBLE;right.visibility=View.INVISIBLE}
   else if(selected.isNotEmpty())select(r.id)
   else if(r.deletedAt>0)noteMenu(r)
   else showEditor(r)
  }
  card.setOnLongClickListener {card.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);select(r.id);true}
  if(selected.contains(r.id) || r.priority>=2)card.background=shape(surface,20,accent)
  val menu=TextView(this).apply{text="⋯  Más acciones";setTextColor(accent);textSize=12f;minHeight=dp(40);gravity=Gravity.CENTER_VERTICAL}
  menu.setOnClickListener{noteMenu(r)}
  card.addView(menu)
  if(r.deletedAt==0L && !r.archived && filter=="Todo" && query.isBlank() && tagFilter.isBlank()){
   val drag=TextView(this).apply{text="≡  Reordenar";setTextColor(muted);textSize=12f;minHeight=dp(40);gravity=Gravity.CENTER_VERTICAL}
   drag.setOnLongClickListener{it.startDragAndDrop(android.content.ClipData.newPlainText("reminder",r.id.toString()),View.DragShadowBuilder(card),r.id,0)}
   card.addView(drag)
   frame.setOnDragListener{_,event->
    when(event.action){
     DragEvent.ACTION_DRAG_STARTED->event.localState is Int
     DragEvent.ACTION_DROP->{val id=event.localState as? Int;if(id!=null && id!=r.id){val ids=store.list(false).map{it.id}.toMutableList();if(ids.remove(id)){val pos=ids.indexOf(r.id);if(pos>=0){ids.add(pos,id);store.reorder(ids);renderList(false);Alerts.rebuild(this)}}};true}
     else->true
    }
   }
  }
  frame.addView(card,FrameLayout.LayoutParams(-1,-2))
  frame.bind(card,left,right,dp(162),dp(if(!r.archived && r.deletedAt==0L)162 else 81))
  list.addView(frame,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(10) })
 }
 private fun toggle(r:Reminder) {
  val now=System.currentTimeMillis()
  val latest=store.list(r.archived).firstOrNull { it.id==r.id } ?: return
  if(latest.archived)store.save(latest.copy(archived=false,next=maxOf(now,latest.start),snoozedUntil=0,completedAt=0)) else store.complete(latest.id)
  if(latest.repeat==0)offerUndo(latest)
  Alerts.cancel(this,r.id);Alerts.rebuild(this);renderList(false)
  Toast.makeText(this,if(r.archived)"Recordatorio recuperado" else "Recordatorio archivado",Toast.LENGTH_SHORT).show()
 }
 private fun showEditor(r:Reminder?,animate:Boolean=true,state:Bundle?=null) {
  screen="editor";editing=r;due=r?.due;hasTime=r?.dueHasTime ?: false
  editorAdvanced=state?.getBoolean("editorAdvanced") ?: false;editorPreview=state?.getBoolean("editorPreview") ?: false
  start=r?.start ?: System.currentTimeMillis();fromNow=r==null
  editInterval=r?.interval ?: 0;editRepeat=r?.repeat ?: 0;editDays=r?.days ?: 0;editPinned=r?.pinned ?: false
  editPriority=r?.priority ?: 1;editTags=r?.tags.orEmpty();editAttachments=r?.attachments ?: "[]"
  if(state!=null){editInterval=state.getInt("editInterval");editRepeat=state.getInt("editRepeat");editDays=state.getInt("editDays");editPinned=state.getBoolean("editPinned");editPriority=state.getInt("editPriority",1);editTags=state.getString("editTags").orEmpty();editAttachments=state.getString("editAttachments") ?: "[]"}
  if(state!=null){due=state.getLong("due",-1).takeIf { it!=-1L };hasTime=state.getBoolean("hasTime");start=state.getLong("start");fromNow=state.getBoolean("fromNow")}
  layout(R.layout.activity_editor,animate)
  text(R.id.heading).text=if(r==null)"Nuevo recordatorio" else "Editar recordatorio";title(R.id.heading)
  editorIcon(R.id.back,R.drawable.pb_back){closeEditor()}
  val t=findViewById<EditText>(R.id.title_input);val d=findViewById<EditText>(R.id.description_input)
  findViewById<View>(R.id.composer).background=shape(surface,24,line)
  findViewById<View>(R.id.advanced_panel).background=shape(surface,20)
  findViewById<View>(R.id.notes_preview).background=shape(surface,16)
  listOf(t,d).forEach { it.background=null;it.setTextColor(ink);it.setHintTextColor(muted);it.setPadding(dp(8),dp(10),dp(8),dp(10)) }
  t.setText(state?.getString("title") ?: r?.title.orEmpty());d.setText(state?.getString("desc") ?: r?.description.orEmpty())
  editorRow(R.id.priority){AlertDialog.Builder(this).setItems(arrayOf("Baja","Normal","Alta","Urgente")){_,which->editPriority=which;text(R.id.priority).text="Prioridad: "+priorityName(which);text(R.id.repeat_hint).text="Cada "+(if(editInterval>0)editInterval else if(editPriority==3)5 else Preferences.minutes(this))+" min hasta completar.";refreshAdvancedSummary()}.show()}
  text(R.id.priority).text="Prioridad: "+priorityName(editPriority)
  editorRow(R.id.tags){val input=EditText(this).apply{setText(editTags);hint="Trabajo, personal…"};AlertDialog.Builder(this).setTitle("Etiquetas separadas por comas").setView(input).setPositiveButton("Guardar"){_,_->editTags=input.text.toString().take(1000);text(R.id.tags).text=editTags.ifBlank{"Etiquetas"};refreshAdvancedSummary()}.setNegativeButton("Cancelar",null).show()}
  text(R.id.tags).text=editTags.ifBlank{"Etiquetas"}
  action(R.id.attach_photo){pickAttachment("image/*",107)}
  action(R.id.attach_audio){AlertDialog.Builder(this).setItems(arrayOf("Seleccionar audio","Grabar nota de voz")){_,which->if(which==0)pickAttachment("audio/*",108)else try{startActivityForResult(Intent(android.provider.MediaStore.Audio.Media.RECORD_SOUND_ACTION),108)}catch(e:android.content.ActivityNotFoundException){Toast.makeText(this,"No hay grabadora instalada",Toast.LENGTH_SHORT).show()}}.show()}
  renderAttachments()
  editorIcon(R.id.editor_attach,R.drawable.pb_plus){
   PopupMenu(this,text(R.id.editor_attach)).apply{menu.add("Añadir foto").setOnMenuItemClickListener{text(R.id.attach_photo).performClick();true};menu.add("Añadir audio").setOnMenuItemClickListener{text(R.id.attach_audio).performClick();true};show()}
  }
  editorIcon(R.id.editor_format,R.drawable.pb_format){
   PopupMenu(this,text(R.id.editor_format)).apply{listOf("Lista de tareas" to R.id.insert_task,"Lista con viñetas" to R.id.insert_bullet,"Enlace" to R.id.insert_link).forEach{(label,id)->menu.add(label).setOnMenuItemClickListener{d.requestFocus();text(id).performClick();true}};show()}
  }
  val preview=findViewById<LinearLayout>(R.id.notes_preview)
  fun refreshPreview() {
   val value=d.text.toString()
   val visible=editorPreview && value.isNotBlank()
   preview.visibility=if(visible)View.VISIBLE else View.GONE
   text(R.id.preview_label).visibility=preview.visibility
   if(visible) RichNotes.render(preview,value,ink,accent) { updated ->
    val pos=d.selectionStart.coerceAtLeast(0)
    d.setText(updated);d.setSelection(pos.coerceAtMost(updated.length))
   } else preview.removeAllViews()
  }
  d.addTextChangedListener(object:TextWatcher {
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { refreshPreview() }
   override fun afterTextChanged(s:Editable?) {}
  })
  action(R.id.insert_task) { RichNotes.insertLine(d,"[ ] ") }
  action(R.id.insert_bullet) { RichNotes.insertLine(d,"- ") }
  action(R.id.insert_link) {
   val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),dp(8)) }
   val label=EditText(this).apply { hint="Texto del enlace (opcional)" }
   val url=EditText(this).apply { hint="https://…";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI }
   form.addView(label);form.addView(url)
   val dialog=AlertDialog.Builder(this).setTitle("Añadir enlace").setView(form).setPositiveButton("Añadir",null).setNegativeButton("Cancelar",null).create()
   dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
    val safe=RichNotes.safeUrl(url.text.toString().trim())
    if(safe==null) url.error="Introduce una dirección http o https"
    else {
     val caption=label.text.toString().trim().replace("[","").replace("]","").replace("\n"," ")
     RichNotes.insert(d,if(caption.isBlank())safe else "[$caption]($safe)")
     dialog.dismiss()
    }
   }
  }
  secondary(R.id.preview_label);refreshPreview()
  editorIcon(R.id.editor_preview,R.drawable.pb_eye){editorPreview=!editorPreview;refreshPreview()}
  val detected=text(R.id.detected_date)
  fun refreshDetected(){
   val parsed=if(r==null && due==null)QuickDates.parse(t.text.toString().trim()) else null
   detected.visibility=if(parsed!=null && parsed.title.isNotBlank())View.VISIBLE else View.GONE
   if(parsed!=null){detected.text="Usar fecha: "+Alerts.date(parsed.due,parsed.hasTime);click(detected,surface,16,line){due=parsed.due;hasTime=parsed.hasTime;editRepeat=parsed.repeat;t.setText(parsed.title);t.setSelection(t.length());updateDates();refreshDetected();text(R.id.recurrence).text="Repetir: "+repeatName(editRepeat);refreshAdvancedSummary()};detected.setTextColor(accent)}
  }
  t.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){refreshDetected()};override fun afterTextChanged(s:Editable?){} })
  refreshDetected()
  editorRow(R.id.calendar_export) {
   val name=t.text.toString().trim()
   val whenAt=due
   if(name.isBlank()){t.error="Escribe un título";t.requestFocus()}
   else if(whenAt!=null && hasTime) CalendarExport.open(this,name,d.text.toString(),whenAt)
  }
  secondary(R.id.due_label);secondary(R.id.start_label);secondary(R.id.repeat_hint);secondary(R.id.advanced_summary)
  editorRow(R.id.advanced_toggle){editorAdvanced=!editorAdvanced;renderAdvanced()}
  renderAdvanced()
  fun updateOptions() {
   text(R.id.repeat_hint).text="Cada ${if(editInterval>0)editInterval else if(editPriority==3)5 else Preferences.minutes(this)} min hasta completar."
   text(R.id.personal_interval).text=if(editInterval==0)"Frecuencia: general" else "Frecuencia: $editInterval min"
   text(R.id.recurrence).text="Repetir: "+repeatName(editRepeat)
   text(R.id.pin_note).text=if(editPinned)"◆ Fijado" else "Fijar recordatorio"
   refreshAdvancedSummary()
  }
  editorRow(R.id.personal_interval) {
   val input=EditText(this).apply {inputType=android.text.InputType.TYPE_CLASS_NUMBER;setText(editInterval.toString())}
   val dialog=AlertDialog.Builder(this).setTitle("Minutos (0 = configuración general)").setView(input).setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null).create()
   dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
    val value=input.text.toString().toIntOrNull()
    if(value==null || value !in 0..1440)input.error="Entre 0 y 1440" else {editInterval=value;updateOptions();dialog.dismiss()}
   }
  }
  editorRow(R.id.recurrence) {
   AlertDialog.Builder(this).setItems(arrayOf("Nunca","Cada día","Cada semana","Cada mes","Días de la semana")) { _,which ->
    if(which!=4){editRepeat=which;editDays=0;updateOptions()} else {
     val selected=BooleanArray(7){editDays and (1 shl it)!=0}
     AlertDialog.Builder(this).setTitle("Días de la semana").setMultiChoiceItems(arrayOf("Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo"),selected){_,i,v->selected[i]=v}.setPositiveButton("Guardar"){_,_->val mask=selected.indices.fold(0){acc,i->if(selected[i])acc or (1 shl i) else acc};if(mask!=0){editRepeat=4;editDays=mask;updateOptions()}else Toast.makeText(this,"Elige al menos un día",Toast.LENGTH_SHORT).show()}.setNegativeButton("Cancelar",null).show()
    }
   }.show()
  }
  editorRow(R.id.pin_note) {editPinned=!editPinned;updateOptions()}
  editorIcon(R.id.voice,R.drawable.pb_mic) {
   try {startActivityForResult(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true),101)}
   catch(e:android.content.ActivityNotFoundException){Toast.makeText(this,"No hay servicio de dictado disponible",Toast.LENGTH_LONG).show()}
  }
  updateOptions()
  action(R.id.due_date) {
   val choices=arrayOf("Hoy","Mañana","Elegir fecha","Sin fecha")
   AlertDialog.Builder(this).setTitle("Fecha límite").setItems(choices){_,i->
    when(i){
     0,1->{val c=Calendar.getInstance();val old=due?.let{Calendar.getInstance().apply{timeInMillis=it}};c.add(Calendar.DAY_OF_YEAR,i);if(hasTime && old!=null){c.set(Calendar.HOUR_OF_DAY,old.get(Calendar.HOUR_OF_DAY));c.set(Calendar.MINUTE,old.get(Calendar.MINUTE))}else{c.set(Calendar.HOUR_OF_DAY,9);c.set(Calendar.MINUTE,0)};c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);due=c.timeInMillis;updateDates();refreshDetected()}
     2->pickDate(due ?: System.currentTimeMillis()){due=it;updateDates();refreshDetected()}
     else->{due=null;hasTime=false;updateDates();refreshDetected()}
    }
   }.show()
  }
  action(R.id.due_time) {
   if(hasTime)AlertDialog.Builder(this).setItems(arrayOf("Cambiar hora","Sin hora")){_,i->if(i==1){hasTime=false;updateDates()}else pickTime(due ?: System.currentTimeMillis()){due=it;hasTime=true;updateDates();refreshDetected()}}.show()
   else pickTime(due ?: System.currentTimeMillis()){due=it;hasTime=true;updateDates();refreshDetected()}
  }
  text(R.id.clear_due).setTextColor(accent);text(R.id.clear_due).setOnClickListener { due=null;hasTime=false;updateDates() }
  text(R.id.due_time).setOnLongClickListener { hasTime=false;updateDates();true }
  action(R.id.start_date) { pickDate(start) { start=it;fromNow=false;updateDates() } }
  action(R.id.start_time) { pickTime(start) { start=it;fromNow=false;updateDates() } }
  editorRow(R.id.now){start=System.currentTimeMillis();fromNow=true;updateDates()}
  updateDates()
  text(R.id.delete).visibility=if(r==null)View.GONE else View.VISIBLE
  text(R.id.delete).setTextColor(color(if(dark)"#FFAB9C" else "#B84232"))
  text(R.id.delete).setOnClickListener { if(r!=null)AlertDialog.Builder(this).setMessage("¿Mover a la papelera?").setNegativeButton("Cancelar",null).setPositiveButton("Mover"){_,_->removeNote(r);leaveScreen()}.show() }
  action(R.id.save,true) {
   val name=t.text.toString().trim()
   if(name.isBlank()){ t.error="Escribe un título";t.requestFocus();return@action }
   val now=System.currentTimeMillis();val startAt=if(fromNow)now else start
   val end=due
   if(end!=null && hasTime && startAt>end && end>now){ Toast.makeText(this,"El aviso debe comenzar antes de la fecha límite",Toast.LENGTH_LONG).show();return@action }
   val next=if(r==null || startAt!=r.start)maxOf(now,startAt) else r.next
   val sameDeadline=r!=null && r.due==end && r.dueHasTime==hasTime
   val latest=r?.let { store.find(it.id) }
   val id=store.save(Reminder(r?.id ?: 0,name,d.text.toString().trim(),end,r?.archived ?: false,startAt,if(latest!=null && startAt==latest.start && editInterval==latest.interval)latest.next else next,hasTime,if(sameDeadline)latest?.deadlineNotified ?: false else false,editPinned,editInterval,editRepeat,editDays,if(latest!=null && startAt==latest.start)latest.snoozedUntil else 0,latest?.deletedAt ?: 0,latest?.completedAt ?: 0,editPriority,editTags,latest?.rank ?: 0,editAttachments))
   Alerts.cancel(this,id);Alerts.rebuild(this);leaveScreen()
  }
  editorBaseline=state?.getString("editorBaseline") ?: editorSnapshot()
  if(r==null && state==null){t.requestFocus();t.postDelayed({if(screen=="editor" && editing==null && t.hasFocus())(getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(t,InputMethodManager.SHOW_IMPLICIT)},180)}
  else{findViewById<View>(R.id.root).isFocusableInTouchMode=true;findViewById<View>(R.id.root).requestFocus()}
 }
 private fun renderAdvanced(){
  findViewById<View>(R.id.advanced_panel).visibility=if(editorAdvanced)View.VISIBLE else View.GONE
  text(R.id.advanced_toggle).text=if(editorAdvanced)"Menos opciones  ▴" else "Más opciones  ▾"
  refreshAdvancedSummary()
 }
 private fun refreshAdvancedSummary(){
  val details=mutableListOf<String>()
  if(!fromNow && start>System.currentTimeMillis())details.add("Desde "+Alerts.date(start))
  if(editRepeat>0)details.add(repeatName(editRepeat))
  if(editInterval>0)details.add("Cada $editInterval min")
  if(editPriority!=1)details.add(priorityName(editPriority))
  if(editPinned)details.add("Fijado")
  if(editTags.isNotBlank())details.add(editTags)
  val v=text(R.id.advanced_summary)
  v.text=details.joinToString(" · ")
  v.visibility=if(!editorAdvanced && details.isNotEmpty())View.VISIBLE else View.GONE
 }
 private fun repeatName(value:Int)=when(value){1->"Diaria";2->"Semanal";3->"Mensual";4->"Días seleccionados";else->"Nunca"}
 private fun updateDates() {
  val df=DateFormat.getDateInstance(DateFormat.MEDIUM);val tf=DateFormat.getTimeInstance(DateFormat.SHORT)
  text(R.id.due_date).text=due?.let { df.format(Date(it)) } ?: "Sin fecha"
  text(R.id.due_time).text=if(hasTime)due?.let { tf.format(Date(it)) } ?: "Sin hora" else "Sin hora"
  text(R.id.calendar_export).visibility=if(due!=null && hasTime)View.VISIBLE else View.GONE
  text(R.id.start_date).text=if(fromNow)"Hoy" else df.format(Date(start))
  text(R.id.start_time).text=if(fromNow)"Ahora" else tf.format(Date(start))
  refreshAdvancedSummary()
 }
 private fun pickDate(value:Long,done:(Long)->Unit) {
  val c=Calendar.getInstance().apply { timeInMillis=value }
  DatePickerDialog(this,{_,y,m,d->c.set(Calendar.YEAR,y);c.set(Calendar.MONTH,m);c.set(Calendar.DAY_OF_MONTH,d);done(c.timeInMillis)},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show()
 }
 private fun pickTime(value:Long,done:(Long)->Unit) {
  val c=Calendar.getInstance().apply { timeInMillis=value }
  TimePickerDialog(this,{_,h,m->c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,m);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);done(c.timeInMillis)},c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),android.text.format.DateFormat.is24HourFormat(this)).show()
 }
 @Suppress("DEPRECATION")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(resultCode!=RESULT_OK){if(requestCode==104 || requestCode==105){draftPassword?.fill('\u0000');draftPassword=null};return}
  if(requestCode==101 && screen=="editor"){
   val spoken=data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
   val title=findViewById<EditText>(R.id.title_input)
   if(title.text.isBlank())title.setText(spoken) else RichNotes.insertLine(findViewById(R.id.description_input),spoken)
   return
  }
  val uri=data?.data ?: return
  if(requestCode==107 || requestCode==108){if(screen=="editor")try{val item=Attachments.copy(this,uri);val list=Attachments.list(editAttachments);editAttachments=Attachments.json((list+item).distinctBy{it.key});renderAttachments()}catch(e:Exception){Toast.makeText(this,"Adjunto no válido o mayor de 10 MB",Toast.LENGTH_LONG).show()};return}
  if(requestCode==104 || requestCode==105){val pw=draftPassword;draftPassword=null;if(pw!=null)encryptedOperation(uri,pw,requestCode==104) else Toast.makeText(this,"Vuelve a iniciar la operación",Toast.LENGTH_SHORT).show();return}
  if(requestCode==106){try{(contentResolver.openOutputStream(uri,"wt") ?: error("No output")).bufferedWriter().use{out->store.all().filter{it.deletedAt==0L}.forEach{out.write("## "+it.title+"\n\n"+it.description+"\n\n"+Alerts.date(it.due,it.dueHasTime)+"\n\n")}};Toast.makeText(this,"Markdown exportado",Toast.LENGTH_SHORT).show()}catch(e:Exception){Toast.makeText(this,"No se pudo exportar",Toast.LENGTH_SHORT).show()};return}
  try {
   when(requestCode){
    102->{Backup.write(this,uri,store);Toast.makeText(this,"Copia guardada",Toast.LENGTH_SHORT).show()}
    103->{val rows=Backup.read(this,uri);AlertDialog.Builder(this).setTitle("Importar copia").setMessage("Añadir ${rows.size} recordatorios sin borrar los actuales.").setPositiveButton("Importar"){_,_->try{val count=store.importRows(rows);Alerts.rebuild(this);Toast.makeText(this,"$count recordatorios importados",Toast.LENGTH_LONG).show()}catch(e:Exception){Toast.makeText(this,"No se pudo importar",Toast.LENGTH_LONG).show()}}.setNegativeButton("Cancelar",null).show()}
   }
  }catch(e:Exception){Toast.makeText(this,"No se pudo procesar la copia",Toast.LENGTH_LONG).show()}
 }
 private fun showSettings(animate:Boolean=true) {
  screen="settings";layout(R.layout.activity_settings,animate)
  title(R.id.heading);title(R.id.theme_label);title(R.id.interval_label);title(R.id.interval_value);secondary(R.id.interval_hint);secondary(R.id.version)
  action(R.id.back) { leaveScreen() }
  val group=findViewById<RadioGroup>(R.id.theme_options)
  listOf(R.id.system_theme,R.id.light_theme,R.id.dark_theme).forEach { id->findViewById<RadioButton>(id).apply {setTextColor(ink);buttonTintList=ColorStateList.valueOf(accent)} }
  group.check(when(Preferences.theme(this)){"light"->R.id.light_theme;"dark"->R.id.dark_theme;else->R.id.system_theme})
  group.setOnCheckedChangeListener { _,id->Preferences.theme(this,when(id){R.id.light_theme->"light";R.id.dark_theme->"dark";else->"system"});recreate() }
  val intervals=intArrayOf(5,10,15,30,60,120,240)
  val slider=findViewById<SeekBar>(R.id.interval);slider.progressTintList=ColorStateList.valueOf(accent);slider.thumbTintList=ColorStateList.valueOf(accent)
  slider.progress=intervals.indexOf(Preferences.minutes(this)).coerceAtLeast(0)
  val value=text(R.id.interval_value)
  value.text="Cada ${Preferences.minutes(this)} minutos · tocar para personalizar"
  fun setMinutes(m:Int) {
   if(m==Preferences.minutes(this))return
   Preferences.minutes(this,m);store.changeInterval(m);Alerts.rebuild(this)
   value.text="Cada $m minutos · tocar para personalizar"
  }
  slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
   override fun onProgressChanged(s:SeekBar,p:Int,fromUser:Boolean){if(fromUser)value.text="Cada ${intervals[p]} minutos"}
   override fun onStartTrackingTouch(s:SeekBar){}
   override fun onStopTrackingTouch(s:SeekBar){setMinutes(intervals[s.progress])}
  })
  value.setOnClickListener {
   val input=EditText(this).apply { inputType=android.text.InputType.TYPE_CLASS_NUMBER;setText(Preferences.minutes(this@MainActivity).toString()) }
   val dialog=AlertDialog.Builder(this).setTitle("Intervalo en minutos").setView(input).setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null).create()
   dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
    val n=input.text.toString().toIntOrNull()
    if(n==null || n !in 1..1440)input.error="Entre 1 y 1440" else {setMinutes(n);intervals.indexOf(n).takeIf { it>=0 }?.let { slider.progress=it };dialog.dismiss()}
   }
  }
  findViewById<Switch>(R.id.lockscreen).apply {setTextColor(ink);isChecked=Preferences.summary(this@MainActivity);setOnCheckedChangeListener { _,checked->Preferences.summary(this@MainActivity,checked);Alerts.refresh(this@MainActivity)} }
  val quiet=findViewById<Switch>(R.id.quiet_enabled);quiet.setTextColor(ink);quiet.isChecked=Preferences.quiet(this)
  quiet.setOnCheckedChangeListener { _,v->Preferences.quiet(this,v);Alerts.rebuild(this) }
  fun formatMinute(m:Int)=String.format(java.util.Locale.getDefault(),"%02d:%02d",m/60,m%60)
  fun updateQuiet(){text(R.id.quiet_start).text="Desde "+formatMinute(Preferences.quietStart(this));text(R.id.quiet_end).text="Hasta "+formatMinute(Preferences.quietEnd(this))}
  fun chooseQuiet(isStart:Boolean){
   val m=if(isStart)Preferences.quietStart(this) else Preferences.quietEnd(this)
   TimePickerDialog(this,{_,h,min->val v=h*60+min;Preferences.quietTimes(this,if(isStart)v else Preferences.quietStart(this),if(isStart)Preferences.quietEnd(this) else v);updateQuiet();Alerts.rebuild(this)},m/60,m%60,true).show()
  }
  action(R.id.quiet_start){chooseQuiet(true)};action(R.id.quiet_end){chooseQuiet(false)};updateQuiet()
  action(R.id.backup_export){startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"parallel-brain.json"),102)}
  action(R.id.backup_import){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),103)}
  val privateMode=findViewById<Switch>(R.id.private_mode);privateMode.setTextColor(ink);privateMode.isChecked=Preferences.privateMode(this)
  privateMode.setOnCheckedChangeListener{_,v->Preferences.privateMode(this,v);getSystemService(NotificationManager::class.java).cancelAll();Alerts.rebuild(this)}
  val compact=findViewById<Switch>(R.id.compact_mode);compact.setTextColor(ink);compact.isChecked=Preferences.compact(this);compact.setOnCheckedChangeListener{_,v->Preferences.compact(this,v)}
  action(R.id.drive_export){passwordDialog(true)}
  action(R.id.drive_import){passwordDialog(false)}
  action(R.id.markdown_export){startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/markdown").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"parallel-brain.md"),106)}
  action(R.id.sounds){startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))}
  action(R.id.permissions) {
   if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),1)
   else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
  }
  text(R.id.exact).visibility=if(Build.VERSION.SDK_INT>=31)View.VISIBLE else View.GONE
  action(R.id.exact) { if(Build.VERSION.SDK_INT>=31)startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName"))) }
 }

 private fun offerUndo(r:Reminder){
  undoNote=r
  window.decorView.postDelayed({if(undoNote===r){undoNote=null;if(screen=="home" && !isDestroyed)text(R.id.undo).visibility=View.GONE}},10000)
 }
 private fun priorityName(p:Int)=arrayOf("Baja","Normal","Alta","Urgente")[p.coerceIn(0,3)]
 private fun select(id:Int){if(!selected.add(id))selected.remove(id);renderList(false)}
 private fun bulkActions(){
  val rows=selected.mapNotNull{store.find(it)};AlertDialog.Builder(this).setItems(arrayOf("Completar o restaurar","Mover a papelera")){_,which->
   rows.forEach{r->if(which==1){if(r.deletedAt==0L)store.delete(r.id)}else if(r.deletedAt>0)store.restore(r.id)else if(r.archived)store.save(r.copy(archived=false,completedAt=0,next=maxOf(r.start,System.currentTimeMillis())))else store.complete(r.id);Alerts.cancel(this,r.id)}
   selected.clear();Alerts.rebuild(this);renderList(false)
  }.show()
 }
 private fun removeNote(r:Reminder){
  if(r.deletedAt>0){AlertDialog.Builder(this).setMessage("¿Borrar definitivamente?").setPositiveButton("Borrar"){_,_->store.purge(r.id);Alerts.rebuild(this);if(screen=="home")renderList(false)}.setNegativeButton("Cancelar",null).show();return}
  store.find(r.id)?.let{offerUndo(it)};store.delete(r.id);Alerts.cancel(this,r.id);Alerts.rebuild(this);if(screen=="home")renderList(false)
  Toast.makeText(this,"Movido a papelera",Toast.LENGTH_SHORT).show()
 }
 private fun noteMenu(r:Reminder){
  val options=if(r.deletedAt>0)arrayOf("Restaurar","Borrar definitivamente")else if(r.archived)arrayOf("Restaurar","Duplicar","Borrar")else arrayOf("Hecho","Posponer",if(r.pinned)"Desfijar" else "Fijar","Duplicar","Borrar")
  AlertDialog.Builder(this).setItems(options){_,which->when(options[which]){
   "Restaurar"->if(r.deletedAt>0){store.restore(r.id);Alerts.rebuild(this);renderList(false)}else toggle(r)
   "Hecho"->toggle(r)
   "Posponer"->chooseSnooze(r)
   "Fijar","Desfijar"->{store.find(r.id)?.let{store.save(it.copy(pinned=!it.pinned))};Alerts.rebuild(this);renderList(false)}
   "Duplicar"->{val now=System.currentTimeMillis();val id=store.save(r.copy(id=0,archived=false,deletedAt=0,completedAt=0,rank=0,next=maxOf(now,r.start),deadlineNotified=false,snoozedUntil=0));Alerts.rebuild(this);store.find(id)?.let{showEditor(it)}}
   else->removeNote(r)
  }}.show()
 }
 private fun chooseFilter(){
  val choices=arrayOf("Todo","Hoy","Próximos","Sin fecha","Urgentes","Por etiqueta")
  AlertDialog.Builder(this).setItems(choices){_,i->
   if(i==5){val tags=store.all().flatMap{it.tags.split(",")}.map{it.trim()}.filter{it.isNotBlank()}.distinct().sorted();if(tags.isEmpty())Toast.makeText(this,"No hay etiquetas",Toast.LENGTH_SHORT).show()else AlertDialog.Builder(this).setItems(tags.toTypedArray()){_,j->tagFilter=tags[j];filter="Todo";renderList(false)}.show()}
   else{tagFilter="";filter=choices[i];renderList(false)}
  }.show()
 }
 private fun showCalendar(){
  val month=Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1)}
  val dialog=Dialog(this)
  val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(16),dp(16),dp(16));background=shape(bg,20)}
  val header=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  val label=TextView(this).apply{setTextColor(ink);textSize=20f;gravity=Gravity.CENTER}
  fun nav(caption:String):TextView=TextView(this).apply{text=caption;setTextColor(accent);gravity=Gravity.CENTER;textSize=24f}
  val prev=nav("‹");val next=nav("›")
  header.addView(prev,LinearLayout.LayoutParams(dp(48),dp(48)));header.addView(label,LinearLayout.LayoutParams(0,dp(48),1f));header.addView(next,LinearLayout.LayoutParams(dp(48),dp(48)))
  panel.addView(header)
  val grid=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};panel.addView(grid)
  fun draw(){
   grid.removeAllViews()
   label.text=java.text.SimpleDateFormat("MMMM yyyy",java.util.Locale.getDefault()).format(month.time)
   val byDay=store.list(false).filter{it.due!=null}.groupBy{r->Calendar.getInstance().apply{timeInMillis=r.due!!}.let{c->if(c.get(Calendar.YEAR)==month.get(Calendar.YEAR)&&c.get(Calendar.MONTH)==month.get(Calendar.MONTH))c.get(Calendar.DAY_OF_MONTH) else -1}}
   fun row():LinearLayout=LinearLayout(this).also{grid.addView(it)}
   fun cell(row:LinearLayout,value:String,highlight:Boolean):TextView=TextView(this).apply{text=value;setTextColor(if(highlight)accent else ink);gravity=Gravity.CENTER;textSize=13f;row.addView(this,LinearLayout.LayoutParams(0,dp(44),1f))}
   val weekdays=row();listOf("L","M","X","J","V","S","D").forEach{cell(weekdays,it,false)}
   val offset=(month.get(Calendar.DAY_OF_WEEK)+5)%7;val last=month.getActualMaximum(Calendar.DAY_OF_MONTH)
   for(w in 0..5){
    val week=row()
    for(d in 0..6){
     val day=w*7+d-offset+1
     if(day !in 1..last){cell(week,"",false);continue}
     val items=byDay[day].orEmpty()
     val v=cell(week,day.toString()+(if(items.isEmpty())"" else "\n•"),items.isNotEmpty())
     v.contentDescription=day.toString()+", "+items.size+" recordatorios"
     v.setOnClickListener{
      if(items.isEmpty())Toast.makeText(this,"No hay recordatorios para este día",Toast.LENGTH_SHORT).show()
      else AlertDialog.Builder(this).setTitle(day.toString()+" · "+label.text).setItems(items.map{it.title+" · "+Alerts.date(it.due,it.dueHasTime)}.toTypedArray()){_,i->dialog.dismiss();showEditor(items[i])}.show()
     }
    }
   }
  }
  prev.setOnClickListener{month.add(Calendar.MONTH,-1);draw()};next.setOnClickListener{month.add(Calendar.MONTH,1);draw()}
  panel.addView(Button(this).apply{text="Cerrar";setOnClickListener{dialog.dismiss()}})
  draw();dialog.setContentView(panel);dialog.window?.setBackgroundDrawableResource(android.R.color.transparent);dialog.show();dialog.window?.setLayout(-1,-2)
 }
 private fun pickAttachment(type:String,code:Int){try{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE),code)}catch(e:android.content.ActivityNotFoundException){Toast.makeText(this,"No hay selector de archivos",Toast.LENGTH_SHORT).show()}}
 private fun renderAttachments(){
  val box=findViewById<LinearLayout>(R.id.attachments_list);box.removeAllViews()
  val items=Attachments.list(editAttachments);box.visibility=if(items.isEmpty())View.GONE else View.VISIBLE
  items.forEach{item->
   val label=TextView(this).apply{text=item.name+" · Ver / quitar";setTextColor(accent);textSize=14f;minHeight=dp(48);gravity=Gravity.CENTER_VERTICAL}
   label.setOnClickListener{AlertDialog.Builder(this).setItems(arrayOf(if(item.mime.startsWith("audio/"))"Reproducir / detener" else "Ver foto","Quitar")){_,i->
    if(i==1){editAttachments=Attachments.json(Attachments.list(editAttachments).filter{it.key!=item.key});renderAttachments()}
    else try{val file=Attachments.file(this,item.key)
     if(item.mime.startsWith("audio/")){if(player?.isPlaying==true){player?.release();player=null}else{player?.release();player=android.media.MediaPlayer().apply{setDataSource(file.absolutePath);prepare();start()}}}
     else {val options=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeFile(file.absolutePath,options);var sample=1;while(options.outWidth/sample>1600 || options.outHeight/sample>1600)sample*=2;options.inJustDecodeBounds=false;options.inSampleSize=sample;val image=ImageView(this).apply{adjustViewBounds=true;setImageBitmap(android.graphics.BitmapFactory.decodeFile(file.absolutePath,options))};AlertDialog.Builder(this).setView(image).setPositiveButton("Cerrar",null).show()}
    }catch(e:Exception){Toast.makeText(this,"No se pudo abrir el adjunto",Toast.LENGTH_SHORT).show()}
   }.show()};box.addView(label)
  }
 }
 private fun passwordDialog(export:Boolean){
  val input=EditText(this).apply{hint="Contraseña de recuperación";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
  val dialog=AlertDialog.Builder(this).setTitle(if(export)"Guardar copia cifrada" else "Abrir copia cifrada").setMessage(if(export)"Usa una contraseña larga (mínimo 12 caracteres). Elige Google Drive en el selector. No se puede recuperar una contraseña olvidada." else "Introduce la contraseña de la copia.").setView(input).setPositiveButton("Continuar",null).setNegativeButton("Cancelar",null).create()
  dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   if(input.text.isEmpty() || (export && input.text.length<12)){input.error="Mínimo 12 caracteres para crear una copia";return@setOnClickListener}
   draftPassword?.fill('\u0000');draftPassword=input.text.toString().toCharArray();input.text.clear();dialog.dismiss()
   val intent=Intent(if(export)Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).setType(if(export)"application/octet-stream" else "*/*").addCategory(Intent.CATEGORY_OPENABLE)
   if(export)intent.putExtra(Intent.EXTRA_TITLE,"parallel-brain.pbenc")
   startActivityForResult(intent,if(export)104 else 105)
  }
 }
 private fun encryptedOperation(uri:Uri,pw:CharArray,export:Boolean){
  Toast.makeText(this,if(export)"Cifrando copia…" else "Descifrando copia…",Toast.LENGTH_SHORT).show()
  Thread{
   try{
    if(export){Store(applicationContext).use{Backup.write(applicationContext,uri,it,pw)};runOnUiThread{if(!isFinishing && !isDestroyed)Toast.makeText(this,"Copia cifrada guardada",Toast.LENGTH_LONG).show()}}
    else{val rows=Backup.read(applicationContext,uri,pw);runOnUiThread{if(!isFinishing && !isDestroyed)AlertDialog.Builder(this).setMessage("Importar "+rows.size+" recordatorios sin borrar los actuales.").setPositiveButton("Importar"){_,_->val count=store.importRows(rows);Alerts.rebuild(this);Toast.makeText(this,""+count+" importados",Toast.LENGTH_LONG).show()}.setNegativeButton("Cancelar",null).show()}}
   }catch(e:Exception){runOnUiThread{if(!isFinishing && !isDestroyed)Toast.makeText(this,"No se pudo procesar la copia: comprueba la contraseña y el archivo",Toast.LENGTH_LONG).show()}}finally{pw.fill('\u0000')}
  }.start()
 }
}
