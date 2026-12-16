package com.alhatif.phone

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import java.util.Calendar

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val black = Color.BLACK
    private val card = Color.rgb(25,25,25)
    private val green = Color.rgb(0,190,125)
    private val white = Color.WHITE
    private val grey = Color.rgb(165,165,165)
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ring: android.media.Ringtone? = null
    private var connected = false
    private var tab = 0
    private var contacts: List<Pair<String,String>> = emptyList()
    private val history = mutableListOf<Triple<String,String,String>>()
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var nav: LinearLayout
    private lateinit var nameInput: EditText
    private lateinit var numberInput: EditText
    private lateinit var timer: TextView

    private val clock = object : Runnable {
        override fun run() {
            if (connected) {
                val sec = ((System.currentTimeMillis()-started)/1000).toInt()
                timer.text = String.format(Locale.US,"%02d:%02d",sec/60,sec%60)
                handler.postDelayed(this,1000)
            }
        }
    }
    private var started = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = black
        window.navigationBarColor = black
        window.decorView.systemUiVisibility = 0
        tts = TextToSpeech(this,this)
        buildShell()
        showTab(0)
        if(intent?.getBooleanExtra("scheduled_incoming",false)==true) showIncomingScreen(intent.getStringExtra("scheduled_name") ?: "جهة اتصال", intent.getStringExtra("scheduled_number") ?: "")
    }

    override fun onNewIntent(intent:Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent?.getBooleanExtra("scheduled_incoming",false)==true) showIncomingScreen(intent.getStringExtra("scheduled_name") ?: "جهة اتصال", intent.getStringExtra("scheduled_number") ?: "")
    }

    override fun onInit(result:Int) {
        if(result == TextToSpeech.SUCCESS) {
            tts?.language = Locale("ar")
            tts?.setSpeechRate(0.92f)
        }
    }

    private fun speak(s:String) { tts?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"phone_voice") }
    private fun bg(c:Int,r:Float=24f) = GradientDrawable().apply { setColor(c); cornerRadius=r }
    private fun label(s:String,size:Float,color:Int=white,bold:Boolean=false) = TextView(this).apply {
        text=s; textSize=size; setTextColor(color); gravity=Gravity.CENTER; includeFontPadding=false
        if(bold) setTypeface(typeface,Typeface.BOLD)
        setPadding(6,5,6,5)
    }
    private fun action(s:String,color:Int=card,run:()->Unit) = label(s,17f,white).apply {
        background=bg(color,28f); setOnClickListener { run() }
    }

    private fun buildShell() {
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(black); fitsSystemWindows=true }
        val top=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(16,6,18,6) }
        top.addView(label("⋮",27f),LinearLayout.LayoutParams(42,48))
        top.getChildAt(0).setOnClickListener {
            AlertDialog.Builder(this).setItems(arrayOf("تحديث جهات الاتصال","جدولة مكالمة واردة تجريبية","حول التطبيق")) { _,w ->
                if(w==0) importContacts()
                else if(w==1) scheduleIncoming()
                else AlertDialog.Builder(this).setMessage("الهاتف — تطبيق محاكاة للمكالمات").setPositiveButton("حسناً",null).show()
            }.show()
        }
        top.addView(label("⌕",30f),LinearLayout.LayoutParams(48,48).apply { leftMargin=8 })
        top.getChildAt(1).setOnClickListener { searchContacts() }
        top.addView(View(this),LinearLayout.LayoutParams(0,1,1f))
        top.addView(label("الهاتف",24f,white,true))
        root.addView(top,LinearLayout.LayoutParams(-1,54))
        body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(black) }
        root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        nav=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER; setPadding(7,7,7,7); setBackgroundColor(black) }
        root.addView(nav,LinearLayout.LayoutParams(-1,58))
        setContentView(root)
    }

    private fun updateNav() {
        nav.removeAllViews()
        val names=listOf("جهات الاتصال","سجل","لوحة المفاتيح")
        val indexes=listOf(2,0,1)
        for(i in names.indices) {
            val idx=indexes[i]
            val v=label(names[i],15f,if(tab==idx) green else grey,tab==idx)
            if(tab==idx) v.background=bg(Color.rgb(8,22,17),16f)
            v.setOnClickListener { showTab(idx) }
            nav.addView(v,LinearLayout.LayoutParams(0,-1,1f))
        }
    }

    private fun showTab(which:Int) {
        tab=which; body.removeAllViews(); updateNav()
        when(which) { 0->showHistory(); 1->showKeypad(); else->showContacts() }
    }

    private fun column():LinearLayout {
        val scroll=ScrollView(this)
        val col=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,8,18,18) }
        scroll.addView(col); body.addView(scroll,LinearLayout.LayoutParams(-1,-1))
        return col
    }

    private fun showHistory() {
        val col=column()
        col.gravity=Gravity.TOP
        col.addView(label("الهاتف",32f,white,true),LinearLayout.LayoutParams(-1,100))
        val tools=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(0,8,0,8) }
        tools.addView(label("⋮",26f),LinearLayout.LayoutParams(48,52))
        tools.addView(label("⌕",30f),LinearLayout.LayoutParams(52,52))
        tools.addView(label("☷",24f),LinearLayout.LayoutParams(52,52))
        col.addView(tools)
        val today=label("اليوم",15f,grey,true).apply { gravity=Gravity.RIGHT; setPadding(0,18,8,8) }
        col.addView(today)
        fun historyCard(items:List<Triple<String,String,String>>) {
            val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=bg(card,34f); setPadding(14,2,14,2) }
            items.forEachIndexed { i,e ->
                val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(8,8,8,8) }
                val iconColor=when { e.first.contains("مرفوض")->Color.rgb(245,80,45); e.first.contains("واردة")->green; else->grey }
                val arrow=if(e.first.contains("واردة")) "↙" else "↗"
                row.addView(label(arrow,24f,iconColor,true),LinearLayout.LayoutParams(42,62))
                val info=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_VERTICAL }
                info.addView(label(e.second,21f,white,true).apply { gravity=Gravity.RIGHT })
                info.addView(label(e.third+"  •  "+e.first,12f,grey).apply { gravity=Gravity.RIGHT })
                row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
                row.addView(label("مكالمة",11f,grey),LinearLayout.LayoutParams(54,-2))
                panel.addView(row)
                if(i<items.lastIndex) panel.addView(View(this).apply { setBackgroundColor(Color.rgb(65,65,65)) },LinearLayout.LayoutParams(-1,1))
            }
            col.addView(panel,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=12 })
        }
        if(history.isEmpty()) col.addView(label("لا توجد مكالمات بعد",16f,grey).apply { setPadding(8,30,8,30) })
        else {
            val newest=history.take(1)
            historyCard(newest)
            if(history.size>1) {
                col.addView(label("أمس",15f,grey,true).apply { gravity=Gravity.RIGHT; setPadding(0,12,8,8) })
                historyCard(history.drop(1))
            }
        }
    }

    private fun showKeypad() {
        val col=column()
        col.gravity=Gravity.CENTER_HORIZONTAL
        col.addView(label("الهاتف",25f,white,true).apply { gravity=Gravity.RIGHT },LinearLayout.LayoutParams(-1,54))
        nameInput=EditText(this).apply { hint="الاسم (اختياري)"; setHintTextColor(grey); setTextColor(white); textSize=16f; gravity=Gravity.CENTER; setSingleLine(); background=null }
        numberInput=EditText(this).apply { hint="أدخل رقم الهاتف"; setHintTextColor(grey); setTextColor(white); textSize=28f; gravity=Gravity.CENTER; inputType=3; setSingleLine(); background=null }
        col.addView(nameInput,LinearLayout.LayoutParams(-1,40))
        col.addView(numberInput,LinearLayout.LayoutParams(-1,54))
        val digits=arrayOf(arrayOf("1","2","3"),arrayOf("4","5","6"),arrayOf("7","8","9"),arrayOf("*","0","#"))
        val sub=arrayOf(arrayOf("","ABC\nأ ب ت","DEF\nث ج ح"),arrayOf("GHI\nس ش ص","JKL\nد ذ ر","MNO\nع غ ف"),arrayOf("PQRS\nن و ي","TUV\nق ك ل م","WXYZ\nط ظ"),arrayOf("","+", ""))
        for(r in digits.indices) {
            val line=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER }
            for(c in 0..2) {
                val cell=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER }
                cell.addView(label(digits[r][c],36f,white),LinearLayout.LayoutParams(-1,42))
                if(sub[r][c].isNotEmpty()) cell.addView(label(sub[r][c],9f,grey),LinearLayout.LayoutParams(-1,18))
                cell.setOnClickListener { numberInput.append(digits[r][c]) }
                line.addView(cell,LinearLayout.LayoutParams(0,74,1f))
            }
            col.addView(line,LinearLayout.LayoutParams(-1,62))
        }
        val call=label("☎",36f,white).apply { background=bg(green,100f); setOnClickListener { chooseResult() } }
        col.addView(call,LinearLayout.LayoutParams(76,76).apply { topMargin=8 })
    }

    private fun showContacts() {
        val col=column()
        col.addView(label("الهاتف",30f,white,true),LinearLayout.LayoutParams(-1,64))
        col.addView(label(contacts.size.toString()+" جهة اتصال",14f,grey),LinearLayout.LayoutParams(-1,30))
        val tools=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        tools.addView(label("⟳",27f),LinearLayout.LayoutParams(48,48))
        tools.addView(label("⌕",30f),LinearLayout.LayoutParams(52,48))
        tools.getChildAt(0).setOnClickListener { importContacts() }
        tools.getChildAt(1).setOnClickListener { searchContacts() }
        col.addView(tools)
        if(contacts.isEmpty()) {
            col.addView(label("لا توجد جهات اتصال معروضة. حدّث القائمة لقراءة جهات الاتصال الحقيقية من هاتفك.",15f,grey).apply { setPadding(12,28,12,28); gravity=Gravity.CENTER })
            return
        }
        contacts.forEach { person ->
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; background=bg(card,28f); setPadding(14,6,16,6) }
            row.addView(label(person.first.take(1).ifBlank { "؟" },21f,white,true).apply { background=bg(Color.rgb(90,110,190),100f) },LinearLayout.LayoutParams(46,46))
            val info=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_VERTICAL }
            info.addView(label(person.first,18f,white).apply { gravity=Gravity.RIGHT })
            info.addView(label(person.second,13f,grey).apply { gravity=Gravity.RIGHT })
            row.addView(info,LinearLayout.LayoutParams(0,-2,1f).apply { leftMargin=12 })
            row.setOnClickListener { showTab(1); nameInput.setText(person.first); numberInput.setText(person.second) }
            col.addView(row,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=8 })
        }
    }
    private fun importContacts() {
        if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS),410)
        else readContacts()
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==410) {
            if(results.isNotEmpty()&&results[0]==PackageManager.PERMISSION_GRANTED) readContacts()
            else Toast.makeText(this,"لم يتم منح إذن جهات الاتصال",Toast.LENGTH_LONG).show()
        }
    }
    private fun readContacts() {
        val found=mutableListOf<Pair<String,String>>()
        try {
            val cur:Cursor?=contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER),
                null,null,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" COLLATE LOCALIZED ASC")
            cur?.use {
                val n=it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val p=it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while(it.moveToNext()) {
                    val name=if(n>=0) it.getString(n).orEmpty() else ""
                    val num=if(p>=0) it.getString(p).orEmpty() else ""
                    if(num.isNotBlank()) found.add((name.ifBlank { "بدون اسم" }) to num)
                }
            }
        } catch(e:Exception) { Toast.makeText(this,"تعذرت قراءة جهات الاتصال",Toast.LENGTH_LONG).show(); return }
        contacts=found.distinct()
        Toast.makeText(this,"تم تحديث "+contacts.size+" جهة اتصال",Toast.LENGTH_SHORT).show()
        showTab(2)
    }
    private fun searchContacts() {
        val input=EditText(this).apply { hint="ابحث عن اسم أو رقم" }
        AlertDialog.Builder(this).setTitle("بحث").setView(input)
            .setPositiveButton("بحث") { _,_-> 
                val q=input.text.toString().trim()
                val hit=contacts.firstOrNull { it.first.contains(q,true)||it.second.contains(q) }
                if(hit!=null) { showTab(1); nameInput.setText(hit.first); numberInput.setText(hit.second) }
                else Toast.makeText(this,"لم يتم العثور على جهة اتصال",Toast.LENGTH_SHORT).show()
            }.setNegativeButton("إلغاء",null).show()
    }


    private fun scheduleIncoming() {
        if(contacts.isEmpty()) {
            AlertDialog.Builder(this).setMessage("حدّث جهات الاتصال أولاً حتى تختار شخصاً حقيقياً من هاتفك.")
                .setPositiveButton("تحديث") { _,_-> importContacts() }.setNegativeButton("إلغاء",null).show()
            return
        }
        val names=contacts.map { it.first+"  •  "+it.second }.toTypedArray()
        AlertDialog.Builder(this).setTitle("اختر جهة الاتصال").setItems(names) { _,which ->
            val person=contacts[which]
            val now=Calendar.getInstance()
            DatePickerDialog(this,{ _,year,month,day ->
                val cal=Calendar.getInstance().apply { set(Calendar.YEAR,year); set(Calendar.MONTH,month); set(Calendar.DAY_OF_MONTH,day) }
                TimePickerDialog(this,{ _,hour,minute ->
                    cal.set(Calendar.HOUR_OF_DAY,hour); cal.set(Calendar.MINUTE,minute); cal.set(Calendar.SECOND,0); cal.set(Calendar.MILLISECOND,0)
                    if(cal.timeInMillis<=System.currentTimeMillis()) {
                        Toast.makeText(this,"اختر وقتاً قادماً",Toast.LENGTH_LONG).show()
                    } else {
                        val am= getSystemService(ALARM_SERVICE) as AlarmManager
                        val i=Intent(this,ScheduledCallReceiver::class.java).apply {
                            putExtra("person_name",person.first); putExtra("person_number",person.second)
                        }
                        val pi=PendingIntent.getBroadcast(this,person.second.hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                        try {
                            if(Build.VERSION.SDK_INT>=23) {
                                if(Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms())
                                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pi)
                                else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pi)
                            } else am.setExact(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pi)
                            Toast.makeText(this,"تمت جدولة مكالمة تجريبية مع "+person.first,Toast.LENGTH_LONG).show()
                        } catch(e:SecurityException) {
                            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pi)
                            Toast.makeText(this,"تمت الجدولة بتنبيه تقريبي حسب قيود النظام",Toast.LENGTH_LONG).show()
                        }
                    }
                },now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE),false).show()
            },now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show()
        }.setNegativeButton("إلغاء",null).show()
    }

    private fun showDialingScreen(name:String, number:String) {
        val page=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL
            setPadding(20,30,20,30)
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(174,91,52),Color.rgb(75,48,12)))
        }
        page.addView(label("جارٍ الاتصال...",20f,white),LinearLayout.LayoutParams(-1,64))
        page.addView(label(name,34f,white,true),LinearLayout.LayoutParams(-1,82))
        page.addView(label(number,20f,white),LinearLayout.LayoutParams(-1,48))
        page.addView(View(this),LinearLayout.LayoutParams(1,0,1f))
        page.addView(label("إلغاء الاتصال",18f,white,true).apply {
            background=bg(Color.rgb(235,55,61),100f)
            setOnClickListener { handler.removeCallbacksAndMessages(null); showTab(0) }
        },LinearLayout.LayoutParams(150,70))
        body.removeAllViews(); body.addView(page,LinearLayout.LayoutParams(-1,-1))
    }

    private fun showIncomingScreen(name:String, number:String) {
        try {
            val uri=android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
            ring=android.media.RingtoneManager.getRingtone(this,uri); ring?.play()
        } catch(e:Exception) {}
        val page=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL
            setPadding(20,30,20,30)
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(174,91,52),Color.rgb(75,48,12)))
        }
        page.addView(label("مكالمة واردة",20f,white),LinearLayout.LayoutParams(-1,64))
        page.addView(label(name,34f,white,true),LinearLayout.LayoutParams(-1,80))
        page.addView(label(number,20f,white),LinearLayout.LayoutParams(-1,48))
        page.addView(View(this),LinearLayout.LayoutParams(1,0,1f))
        val buttons=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER }
        val reject=label("رفض",19f,white,true).apply {
            background=bg(Color.rgb(235,55,61),100f)
            setOnClickListener { ring?.stop(); history.add(0,Triple("واردة • مرفوضة",name,number)); showTab(0) }
        }
        val answer=label("رد",19f,white,true).apply {
            background=bg(Color.rgb(0,190,125),100f)
            setOnClickListener {
                ring?.stop(); history.add(0,Triple("واردة • تم الرد",name,number))
                showCallScreenFor(name,number)
            }
        }
        buttons.addView(reject,LinearLayout.LayoutParams(104,104).apply { rightMargin=42 })
        buttons.addView(answer,LinearLayout.LayoutParams(104,104))
        page.addView(buttons,LinearLayout.LayoutParams(-1,130))
        body.removeAllViews(); body.addView(page,LinearLayout.LayoutParams(-1,-1))
    }

    private fun showCallScreenFor(name:String,number:String) {
        if(::nameInput.isInitialized) nameInput.setText(name)
        if(::numberInput.isInitialized) numberInput.setText(number)
        showCallScreen()
    }

    private fun chooseResult() {
        if(connected) return
        val choices=arrayOf("يرد بعد قليل","يرد فوراً بضغطة واحدة","المشترك مشغول بمكالمة أخرى","يرفض الاتصال ثم يعاود الاتصال بي")
        AlertDialog.Builder(this).setTitle("اختر نتيجة المكالمة يدوياً").setItems(choices) { _,w ->
            when(w) { 0->answer(false); 1->answer(true); 2->busy(); 3->rejectThenCallback() }
        }.setNegativeButton("إلغاء",null).show()
    }
    private fun personName()=if(::nameInput.isInitialized) nameInput.text.toString().trim().ifEmpty { "رقم غير معروف" } else "رقم غير معروف"
    private fun personNumber()=if(::numberInput.isInitialized) numberInput.text.toString().trim() else ""
    private fun addHistory(kind:String) {
        history.add(0,Triple(kind,personName(),personNumber()))
        if(tab==0) showTab(0)
    }
    private fun answer(instant:Boolean) {
        speak("جاري الاتصال")
        Toast.makeText(this,"جارٍ الاتصال بـ "+personName(),Toast.LENGTH_SHORT).show()
        showDialingScreen(personName(),personNumber())
        handler.postDelayed({
            addHistory("صادرة • تم الرد")
            showCallScreen()
            speak("مرحباً، هذه مكالمة تجريبية من تطبيق الهاتف")
        },if(instant)150L else 2200L)
    }
    private fun busy() {
        addHistory("صادرة • مشغول")
        AlertDialog.Builder(this).setTitle("الهاتف")
            .setMessage("عذراً، المشترك مشغول بمكالمة أخرى. يرجى المحاولة لاحقاً.")
            .setPositiveButton("حسناً",null).show()
        speak("عذراً، المشترك مشغول بمكالمة أخرى. يرجى المحاولة لاحقاً")
    }
    private fun rejectThenCallback() {
        addHistory("صادرة • مرفوضة")
        Toast.makeText(this,"تم رفض الاتصال",Toast.LENGTH_SHORT).show()
        speak("تم رفض الاتصال")
        handler.postDelayed({ if(!isFinishing&&!connected) incoming() },2200L)
    }
    private fun incoming() {
        try {
            val uri=android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
            ring=android.media.RingtoneManager.getRingtone(this,uri); ring?.play()
        } catch(e:Exception) {}
        AlertDialog.Builder(this).setTitle("اتصال وارد")
            .setMessage(personName()+"\n"+personNumber()+"\nمكالمة تجريبية")
            .setNegativeButton("رفض") { _,_-> ring?.stop(); addHistory("واردة • مرفوضة") }
            .setPositiveButton("رد") { _,_-> ring?.stop(); addHistory("واردة • تم الرد"); showCallScreen(); speak("مرحباً، لقد أجبت على المكالمة التجريبية") }
            .setOnCancelListener { ring?.stop() }.show()
    }
    private fun showCallScreen() {
        connected=true; started=System.currentTimeMillis()
        val page=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setPadding(18,18,18,16); background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(174,91,52),Color.rgb(75,48,12))).apply { cornerRadius=0f } }
        page.addView(label("جارٍ الاتصال...",18f,white),LinearLayout.LayoutParams(-1,56))
        page.addView(label(personName(),32f,white,true),LinearLayout.LayoutParams(-1,70))
        page.addView(label("الجوال  "+personNumber(),19f,white),LinearLayout.LayoutParams(-1,42))
        page.addView(View(this),LinearLayout.LayoutParams(1,0,1f))
        val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; background=bg(Color.rgb(48,29,12),42f); setPadding(18,20,18,20) }
        val grid=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val row1=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        row1.addView(action("ᛒ\nالبلوتوث") { speak("البلوتوث") },LinearLayout.LayoutParams(0,82,1f).apply { setMargins(4,4,4,4) })
        row1.addView(action("Ⅱ\nتعليق المكالمة") { speak("تم تعليق المكالمة التجريبية") },LinearLayout.LayoutParams(0,82,1f).apply { setMargins(4,4,4,4) })
        row1.addView(action("+\nإضافة مكالمة") { speak("إضافة مكالمة") },LinearLayout.LayoutParams(0,104,1f).apply { setMargins(5,5,5,5) })
        grid.addView(row1)
        val row2=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        row2.addView(action("⠿\nلوحة المفاتيح") { showTab(1) },LinearLayout.LayoutParams(0,104,1f).apply { setMargins(5,5,5,5) })
        row2.addView(action("♩\nكتم") { speak("تم تغيير إعداد الكتم") },LinearLayout.LayoutParams(0,104,1f).apply { setMargins(5,5,5,5) })
        row2.addView(action("◖))\nمكبر الصوت") { speak("مكبر الصوت") },LinearLayout.LayoutParams(0,104,1f).apply { setMargins(5,5,5,5) })
        grid.addView(row2)
        panel.addView(grid,LinearLayout.LayoutParams(-1,-2))
        timer=label("00:00",24f,white)
        panel.addView(timer,LinearLayout.LayoutParams(-1,34))
        val end=label("☎",38f,white).apply { background=bg(Color.rgb(235,55,61),100f); setOnClickListener {
            connected=false; handler.removeCallbacks(clock); showTab(0); speak("انتهت المكالمة")
        } }
        panel.addView(end,LinearLayout.LayoutParams(76,76).apply { topMargin=6 })
        page.addView(panel,LinearLayout.LayoutParams(-1,0,0.85f))
        page.addView(View(this),LinearLayout.LayoutParams(1,0,0.15f))
        body.removeAllViews(); body.addView(page,LinearLayout.LayoutParams(-1,-1))
        handler.removeCallbacks(clock); handler.post(clock)
    }

    override fun onDestroy() {
        try { ring?.stop() } catch(e:Exception) {}
        handler.removeCallbacksAndMessages(null)
        tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }
}
