package com.alhatif.phone

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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
        text=s; textSize=size; setTextColor(color); gravity=Gravity.CENTER
        if(bold) setTypeface(typeface,Typeface.BOLD)
        setPadding(6,5,6,5)
    }
    private fun action(s:String,color:Int=card,run:()->Unit) = label(s,17f,white).apply {
        background=bg(color,28f); setOnClickListener { run() }
    }

    private fun buildShell() {
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(black) }
        val top=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(16,6,18,6) }
        top.addView(label("⋮",27f),LinearLayout.LayoutParams(42,48))
        top.getChildAt(0).setOnClickListener {
            AlertDialog.Builder(this).setItems(arrayOf("تحديث جهات الاتصال","حول التطبيق")) { _,w ->
                if(w==0) importContacts()
                else AlertDialog.Builder(this).setMessage("الهاتف — تطبيق محاكاة للمكالمات").setPositiveButton("حسناً",null).show()
            }.show()
        }
        top.addView(label("⌕",30f),LinearLayout.LayoutParams(48,48).apply { leftMargin=8 })
        top.getChildAt(1).setOnClickListener { searchContacts() }
        top.addView(View(this),LinearLayout.LayoutParams(0,1,1f))
        top.addView(label("الهاتف",24f,white,true))
        root.addView(top,LinearLayout.LayoutParams(-1,60))
        body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(black) }
        root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        nav=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER; setPadding(7,7,7,7); setBackgroundColor(black) }
        root.addView(nav,LinearLayout.LayoutParams(-1,66))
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
        val tools=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        tools.addView(label("⋮",26f),LinearLayout.LayoutParams(42,48))
        tools.addView(label("⌕",30f),LinearLayout.LayoutParams(48,48))
        tools.addView(label("☷",24f),LinearLayout.LayoutParams(48,48))
        col.addView(tools)
        col.addView(label("اليوم",15f,grey,true).apply { gravity=Gravity.RIGHT; setPadding(0,20,8,8) })
        if(history.isEmpty()) col.addView(label("لا توجد مكالمات بعد",16f,grey).apply { setPadding(8,30,8,30) })
        else {
            val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=bg(card,30f); setPadding(12,4,12,4) }
            history.forEachIndexed { i,e ->
                val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(8,12,8,12) }
                row.addView(label(if(e.first.contains("مرفوض")||e.first.contains("مشغول")) "↙" else "↗",23f,if(e.first.contains("مرفوض")) Color.rgb(255,80,40) else grey),LinearLayout.LayoutParams(42,58))
                val info=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
                info.addView(label(e.second,21f,white).apply { gravity=Gravity.RIGHT })
                info.addView(label(e.third+"  •  "+e.first,12f,grey).apply { gravity=Gravity.RIGHT })
                row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
                row.setOnClickListener { showTab(1); nameInput.setText(e.second); numberInput.setText(e.third) }
                panel.addView(row)
                if(i<history.lastIndex) panel.addView(View(this).apply { setBackgroundColor(Color.DKGRAY) },LinearLayout.LayoutParams(-1,1))
            }
            col.addView(panel)
        }
    }

    private fun showKeypad() {
        val col=column()
        col.gravity=Gravity.CENTER_HORIZONTAL
        nameInput=EditText(this).apply { hint="الاسم (اختياري)"; setHintTextColor(grey); setTextColor(white); textSize=16f; gravity=Gravity.CENTER; setSingleLine(); background=null }
        numberInput=EditText(this).apply { hint="أدخل رقم الهاتف"; setHintTextColor(grey); setTextColor(white); textSize=26f; gravity=Gravity.CENTER; inputType=3; setSingleLine(); background=null }
        col.addView(nameInput,LinearLayout.LayoutParams(-1,42))
        col.addView(numberInput,LinearLayout.LayoutParams(-1,52))
        val digits=arrayOf(arrayOf("1","2","3"),arrayOf("4","5","6"),arrayOf("7","8","9"),arrayOf("*","0","#"))
        val sub=arrayOf(arrayOf("","ABC\nأ ب ت","DEF\nث ج ح"),arrayOf("GHI\nس ش ص","JKL\nد ذ ر","MNO\nع غ ف"),arrayOf("PQRS\nن و ي","TUV\nق ك ل م","WXYZ\nط ظ"),arrayOf("","+",""))
        for(r in digits.indices) {
            val line=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER }
            for(c in 0..2) {
                val cell=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER }
                cell.addView(label(digits[r][c],34f),LinearLayout.LayoutParams(-1,48))
                if(sub[r][c].isNotEmpty()) cell.addView(label(sub[r][c],10f,grey),LinearLayout.LayoutParams(-1,25))
                cell.setOnClickListener { numberInput.append(digits[r][c]) }
                line.addView(cell,LinearLayout.LayoutParams(0,74,1f))
            }
            col.addView(line,LinearLayout.LayoutParams(-1,74))
        }
        val call=label("☎",35f,white).apply { background=bg(green,100f); setOnClickListener { chooseResult() } }
        col.addView(call,LinearLayout.LayoutParams(88,88).apply { topMargin=12 })
        col.addView(label("مكالمة تجريبية فقط",12f,grey))
    }

    private fun showContacts() {
        val col=column()
        col.addView(action("＋  تحديث / استيراد جهات الاتصال") { importContacts() },LinearLayout.LayoutParams(-1,54).apply { bottomMargin=12 })
        if(contacts.isEmpty()) {
            col.addView(label("جهات الاتصال",20f,white,true).apply { gravity=Gravity.RIGHT })
            col.addView(label("اضغط تحديث جهات الاتصال لقراءة الأسماء والأرقام من هاتفك بعد منح الإذن.",14f,grey))
        } else contacts.forEach { person ->
            val row=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=bg(card,22f); setPadding(16,12,16,12) }
            row.addView(label(person.first,19f).apply { gravity=Gravity.RIGHT })
            row.addView(label(person.second,14f,grey).apply { gravity=Gravity.RIGHT })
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

    private fun chooseResult() {
        if(connected) return
        val choices=arrayOf("يرد بعد قليل","يرد فوراً بضغطة واحدة","المشترك مشغول بمكالمة أخرى","يرفض الاتصال ثم يعاود الاتصال بي")
        AlertDialog.Builder(this).setTitle("اختر نتيجة المكالمة يدوياً").setItems(choices) { _,w ->
            when(w) { 0->answer(false); 1->answer(true); 2->busy(); 3->rejectThenCallback() }
        }.setNegativeButton("إلغاء",null).show()
    }
    private fun personName()=if(::nameInput.isInitialized) nameInput.text.toString().trim().ifEmpty { "رقم غير معروف" } else "رقم غير معروف"
    private fun personNumber()=if(::numberInput.isInitialized) numberInput.text.toString().trim().ifEmpty { "0770 000 0000" } else "0770 000 0000"
    private fun addHistory(kind:String) {
        history.add(0,Triple(kind,personName(),personNumber()))
        if(tab==0) showTab(0)
    }
    private fun answer(instant:Boolean) {
        speak("جاري الاتصال")
        Toast.makeText(this,"جارٍ الاتصال بـ "+personName(),Toast.LENGTH_SHORT).show()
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
        val page=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setBackgroundColor(black); setPadding(24,30,24,30) }
        page.addView(label("الهاتف",20f,grey))
        page.addView(label(personName(),30f,white,true))
        page.addView(label(personNumber(),18f,grey))
        timer=label("00:00",25f)
        page.addView(timer)
        page.addView(label("مكالمة تجريبية • متصل",14f,green))
        page.addView(action("كتم الصوت",card) { speak("تم تغيير إعداد الكتم") },LinearLayout.LayoutParams(-1,54).apply { topMargin=28 })
        page.addView(action("السماعة",card) { speak("مكبر الصوت") },LinearLayout.LayoutParams(-1,54).apply { topMargin=8 })
        page.addView(action("إنهاء المكالمة",Color.rgb(210,55,55)) {
            connected=false; handler.removeCallbacks(clock); showTab(0); speak("انتهت المكالمة")
        },LinearLayout.LayoutParams(-1,58).apply { topMargin=24 })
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
