package com.alhatif.phone

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val green = Color.rgb(22, 167, 101)
    private val dark = Color.rgb(31, 39, 35)
    private val pale = Color.rgb(241, 247, 243)
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ringtone: Ringtone? = null
    private var callStartedAt = 0L
    private var connected = false
    private var muted = false
    private var speaker = false
    private var incomingDialog: AlertDialog? = null
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var timer: TextView
    private lateinit var nameInput: EditText
    private lateinit var numberInput: EditText
    private lateinit var history: LinearLayout

    private val clock = object : Runnable {
        override fun run() {
            if (connected) {
                val seconds = ((System.currentTimeMillis() - callStartedAt) / 1000).toInt()
                timer.text = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
                handler.postDelayed(this, 1000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        tts = TextToSpeech(this, this)
        buildHome()
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts?.language = Locale("ar")
            tts?.setSpeechRate(0.92f)
        }
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "alhatif_voice")
    }

    private fun rounded(color: Int, radius: Float = 22f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun label(text: String, size: Float, color: Int = dark, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(8, 8, 8, 8)
        }

    private fun button(text: String, color: Int, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 15f
            isAllCaps = false
            background = rounded(color, 28f)
            setPadding(16, 8, 16, 8)
            setOnClickListener { action() }
        }

    private fun buildHome() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(22, 12, 22, 18)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        content.addView(label("الهاتف", 30f, green, true))
        content.addView(label("تطبيق الاتصال", 14f, Color.GRAY))
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 16)
        }
        tabs.addView(button("لوحة الاتصال", green) { nameInput.requestFocus() }, LinearLayout.LayoutParams(0, 52, 1f))
        tabs.addView(button("اتصال وارد تجريبي", Color.DKGRAY) { showIncoming() }, LinearLayout.LayoutParams(0, 52, 1f).apply { leftMargin = 8 })
        content.addView(tabs)

        content.addView(label("إجراء مكالمة", 21f, dark, true))
        nameInput = EditText(this).apply {
            hint = "اسم الشخص"
            textSize = 17f
            setSingleLine()
            background = rounded(pale, 16f)
            setPadding(18, 12, 18, 12)
        }
        numberInput = EditText(this).apply {
            hint = "أدخل رقم الهاتف (للمحاكاة)"
            textSize = 17f
            inputType = 3
            setSingleLine()
            background = rounded(pale, 16f)
            setPadding(18, 12, 18, 12)
        }
        content.addView(nameInput, LinearLayout.LayoutParams(-1, 58).apply { topMargin = 12 })
        content.addView(numberInput, LinearLayout.LayoutParams(-1, 58).apply { topMargin = 10 })
        content.addView(button("اتصال", green) { startOutgoing() }, LinearLayout.LayoutParams(-1, 58).apply { topMargin = 14 })

        content.addView(label("مكالمة واردة", 21f, dark, true).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 22, 0, 8) })
        content.addView(label("اضغط على «اتصال وارد تجريبي» لتظهر لك شاشة اتصال كاملة مع الرنين والرد أو الرفض.", 14f, Color.GRAY))
        content.addView(label("سجل المكالمات", 21f, dark, true).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 22, 0, 8) })
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(history)
        history.addView(label("لا توجد مكالمات بعد", 14f, Color.GRAY))

        status = label("جاهز لإجراء مكالمة تجريبية", 14f, green, true)
        timer = label("00:00", 25f, dark, true)
        root.addView(status)
        root.addView(timer)
        setContentView(root)
    }

    private fun callerName(): String = nameInput.text.toString().trim().ifEmpty { "شخص غير معروف" }
    private fun callerNumber(): String = numberInput.text.toString().trim().ifEmpty { "0770 000 0000" }

    private fun startOutgoing() {
        if (connected) return
        status.text = "جارٍ الاتصال بـ ${callerName()}..."
        timer.text = "يرن..."
        speak("جاري الاتصال. يرجى الانتظار")
        handler.postDelayed({
            status.text = "تم الرد — مكالمة تجريبية"
            connectCall()
            speak("مرحباً، هذه مكالمة تجريبية من تطبيق الهاتف")
            addHistory("صادرة", callerName(), callerNumber())
        }, 2600)
    }

    private fun playRing() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)
            ringtone?.play()
        } catch (_: Exception) { }
    }

    private fun stopRing() {
        try { ringtone?.stop() } catch (_: Exception) { }
        ringtone = null
    }

    private fun showIncoming() {
        if (connected || incomingDialog?.isShowing == true) return
        val incomingName = callerName()
        val incomingNumber = callerNumber()
        playRing()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.WHITE)
        }
        panel.addView(label("اتصال وارد", 17f, green, true))
        panel.addView(label(incomingName, 30f, dark, true))
        panel.addView(label(incomingNumber, 17f, Color.GRAY))
        panel.addView(label("مكالمة تجريبية • الهاتف", 13f, Color.GRAY))
        val actions = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, 28, 0, 0) }
        actions.addView(button("رفض", Color.rgb(210, 55, 55)) {
            stopRing()
            incomingDialog?.dismiss()
            status.text = "تم رفض المكالمة الواردة"
            addHistory("فائتة", incomingName, incomingNumber)
        }, LinearLayout.LayoutParams(0, 56, 1f))
        actions.addView(button("رد", green) {
            stopRing()
            incomingDialog?.dismiss()
            status.text = "مكالمة واردة — تم الرد"
            connectCall()
            speak("مرحباً، لقد أجبت على المكالمة التجريبية")
            addHistory("واردة", incomingName, incomingNumber)
        }, LinearLayout.LayoutParams(0, 56, 1f).apply { leftMargin = 12 })
        panel.addView(actions)
        incomingDialog = AlertDialog.Builder(this)
            .setView(panel)
            .setCancelable(false)
            .create()
        incomingDialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        incomingDialog?.show()
        incomingDialog?.window?.setLayout((resources.displayMetrics.widthPixels * 0.90).toInt(), -2)
    }

    private fun connectCall() {
        connected = true
        callStartedAt = System.currentTimeMillis()
        timer.text = "00:00"
        handler.removeCallbacks(clock)
        handler.post(clock)
        status.text = "متصل • مكالمة تجريبية"
        showCallControls()
    }

    private fun showCallControls() {
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 12)
        }
        controls.addView(button(if (muted) "إلغاء الكتم" else "كتم") {
            muted = !muted
            speak(if (muted) "تم كتم الصوت" else "تم تشغيل الصوت")
            (itOrNull()) 
        }, LinearLayout.LayoutParams(0, 52, 1f))
        controls.addView(button(if (speaker) "السماعة: تشغيل" else "السماعة") {
            speaker = !speaker
            speak(if (speaker) "تم تشغيل مكبر الصوت" else "تم إيقاف مكبر الصوت")
        }, LinearLayout.LayoutParams(0, 52, 1f).apply { leftMargin = 8 })
        controls.addView(button("إنهاء", Color.rgb(210, 55, 55)) {
            endCall()
        }, LinearLayout.LayoutParams(0, 52, 1f).apply { leftMargin = 8 })
        root.addView(controls, 0)
    }

    private fun itOrNull() { }

    private fun endCall() {
        if (!connected) return
        connected = false
        handler.removeCallbacks(clock)
        status.text = "انتهت المكالمة التجريبية"
        timer.text = "انتهت"
        speak("انتهت المكالمة. شكراً لاستخدام تطبيق الهاتف")
        root.removeViewAt(0)
    }

    private fun addHistory(kind: String, name: String, number: String) {
        if (!::history.isInitialized) return
        if (history.childCount == 1 && (history.getChildAt(0) as? TextView)?.text == "لا توجد مكالمات بعد") history.removeAllViews()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 12)
            background = rounded(pale, 14f)
        }
        row.addView(label("$kind • $name", 16f, dark, true))
        row.addView(label(number, 13f, Color.GRAY))
        history.addView(row, 0, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    override fun onDestroy() {
        stopRing()
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}