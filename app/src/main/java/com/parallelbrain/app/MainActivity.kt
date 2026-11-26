package com.parallelbrain.app
import android.Manifest
import android.app.*
import android.content.pm.PackageManager
import android.os.*
import android.view.View
import android.widget.*
import java.util.Calendar

class MainActivity:Activity() {
 private lateinit var store:Store
 private var archived=false
 override fun onCreate(state:Bundle?) {
  super.onCreate(state)
  store=Store(this)
  setContentView(R.layout.activity_main)
  if(Build.VERSION.SDK_INT>=35) findViewById<View>(android.R.id.content).setOnApplyWindowInsetsListener { v,i -> val bars=i.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);i }
  findViewById<RadioGroup>(R.id.tabs).setOnCheckedChangeListener { _,id -> archived=id==R.id.archived;render() }
  findViewById<Button>(R.id.add).setOnClickListener { edit(null) }
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),1)
  render()
 }
 override fun onResume() { super.onResume(); if(::store.isInitialized) Alerts.refresh(this) }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<String>,grantResults:IntArray) { super.onRequestPermissionsResult(requestCode,permissions,grantResults);Alerts.refresh(this) }
 override fun onDestroy() { store.close();super.onDestroy() }
 private fun render() {
  val list=findViewById<LinearLayout>(R.id.list);list.removeAllViews()
  val items=store.list(archived)
  if(items.isEmpty()) list.addView(TextView(this).apply { text=if(archived)"No hay recordatorios archivados" else "No hay recordatorios activos";setPadding(0,32,0,32) })
  items.forEach { r ->
   val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL;setPadding(0,16,0,16) }
   val check=CheckBox(this).apply { isChecked=r.archived;contentDescription=if(r.archived)"Recuperar" else "Archivar";setOnCheckedChangeListener { _,checked -> save(r.copy(archived=checked)) } }
   val label=TextView(this).apply { text=r.title+"\n"+Alerts.date(r.due)+(if(r.description.isBlank())"" else "\n"+r.description);textSize=16f;setOnClickListener { edit(r) } }
   row.addView(check);row.addView(label,LinearLayout.LayoutParams(0,-2,1f));list.addView(row)
  }
  Alerts.refresh(this)
 }
 private fun save(r:Reminder) { val id=store.save(r);Alerts.schedule(this,r.copy(id=id));render() }
 private fun edit(r:Reminder?) {
  val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(32,8,32,8) }
  val title=EditText(this).apply { hint="Título";setSingleLine(true);setText(r?.title.orEmpty()) }
  val desc=EditText(this).apply { hint="Descripción (opcional)";setText(r?.description.orEmpty()) }
  var due=r?.due
  val date=Button(this).apply { text=Alerts.date(due);isAllCaps=false }
  date.setOnClickListener {
   val cal=Calendar.getInstance().apply { due?.let { timeInMillis=it } }
   DatePickerDialog(this,{_,y,m,d ->
    TimePickerDialog(this,{_,h,min -> cal.set(y,m,d,h,min,0);cal.set(Calendar.MILLISECOND,0);due=cal.timeInMillis;date.text=Alerts.date(due)},cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show()
   },cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()
  }
  val clear=Button(this).apply { text="Quitar fecha";isAllCaps=false;setOnClickListener { due=null;date.text=Alerts.date(null) } }
  panel.addView(title);panel.addView(desc);panel.addView(date);panel.addView(clear)
  val builder=AlertDialog.Builder(this).setTitle(if(r==null)"Nuevo recordatorio" else "Editar recordatorio").setView(panel).setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null)
  if(r!=null) builder.setNeutralButton("Eliminar") { _,_ -> AlertDialog.Builder(this).setMessage("¿Eliminar recordatorio?").setPositiveButton("Eliminar") { _,_ -> store.delete(r.id);Alerts.cancel(this,r.id);render() }.setNegativeButton("Cancelar",null).show() }
  val dialog=builder.create();dialog.show()
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
   val t=title.text.toString().trim()
   if(t.isBlank()) title.error="Introduce un título" else { save(Reminder(r?.id?:0,t,desc.text.toString(),due,r?.archived?:false));dialog.dismiss() }
  }
 }
}
