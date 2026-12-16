package com.alhatif.phone

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.*
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val bg = Color.rgb(0, 0, 0)
    private val surface = Color.rgb(28, 28, 30)
    private val surface2 = Color.rgb(43, 43, 46)
    private val green = Color.rgb(0, 190, 125)
    private val mint = Color.rgb(100, 220, 180)
    private val white = Color.WHITE
    private val muted = Color.rgb(165, 165, 170)
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ringtone: Ringtone? = null
    private var selectedTab = 0
    private var contacts: List<Pair<String, String>> = emptyList()
    private val history = mutableListOf<Triple<String, String, String>>()
    private var activeName = "رقم غير معروف"
    private var activeNumber = ""
    private var connected = false
    private var callStartedAt = 0L
    private lateinit var root: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var bottomNav: LinearLayout
    private var numberField: EditText? = null
    private var nameField: EditText? = null
    private var callTimer: TextView? = null

    private val timerTask = object : Runnable {
        override fun run() {
            if (!connected) return
            val seconds = ((System.currentTimeMillis() - callStartedAt) / 1000).toInt()
            callTimer?.text = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
            handler.postDelayed(this, 1000)
        }
    }

    private fun d(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun rounded(color: Int, radiusDp: Float = 24f): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = d(radiusDp.toInt()).toFloat()
        }

    private fun gradient(): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(18, 100, 113), Color.rgb(8, 65, 72), Color.rgb(7, 35, 39)))

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            includeFontPadding = false
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(d(5), d(4), d(5), d(4))
        }

    private fun lp(width: Int, height: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(if (width < 0) width else d(width), if (height < 0) height else d(height))

    private fun divider(): View = View(this).apply { setBackgroundColor(Color.rgb(58, 58, 60)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        tts = TextToSpeech(this, this)
        createShell()
        showTab(0)
        handleScheduledIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            handleScheduledIntent(intent)
        }
    }

    private fun handleScheduledIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("scheduled_incoming", false) == true) {
            showIncomingScreen(
                intent.getStringExtra("scheduled_name") ?: "جهة اتصال",
                intent.getStringExtra("scheduled_number") ?: ""
            )
            intent.removeExtra("scheduled_incoming")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("ar")
            tts?.setSpeechRate(0.94f)
        }
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "phone_demo")
    }

    private fun createShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            fitsSystemWindows = true
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(d(16), d(4), d(16), d(4))
        }
        val menu = text("⋮", 27f)
        menu.setOnClickListener { showMenu() }
        top.addView(menu, lp(42, 48))
        val search = text("⌕", 29f)
        search.setOnClickListener { searchContacts() }
        top.addView(search, lp(46, 48))
        top.addView(View(this), LinearLayout.LayoutParams(0, d(1), 1f))
        top.addView(text("الهاتف", 23f, white, true), lp(-2, 48))
        root.addView(top, lp(-1, 54))

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(d(8), d(5), d(8), d(5))
            setBackgroundColor(bg)
        }
        root.addView(bottomNav, lp(-1, 58))
        setContentView(root)
    }

    private fun showMenu() {
        AlertDialog.Builder(this)
            .setItems(arrayOf("تحديث جهات الاتصال", "جدولة مكالمة واردة تجريبية", "حول التطبيق")) { _, which ->
                when (which) {
                    0 -> importContacts()
                    1 -> scheduleIncoming()
                    else -> AlertDialog.Builder(this)
                        .setTitle("الهاتف")
                        .setMessage("تطبيق مستقل لمحاكاة واجهات المكالمات. لا يجري اتصالات هاتفية حقيقية.")
                        .setPositiveButton("حسناً", null).show()
                }
            }.show()
    }

    private fun updateNav() {
        bottomNav.removeAllViews()
        val labels = listOf("جهات الاتصال", "الأخيرة", "لوحة المفاتيح")
        val tabs = listOf(2, 0, 1)
        labels.forEachIndexed { index, label ->
            val tab = tabs[index]
            val item = text(label, 13f, if (selectedTab == tab) mint else muted, selectedTab == tab)
            if (selectedTab == tab) item.background = rounded(Color.rgb(13, 34, 29), 18f)
            item.setOnClickListener { showTab(tab) }
            bottomNav.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun showTab(tab: Int) {
        selectedTab = tab
        content.removeAllViews()
        updateNav()
        when (tab) {
            0 -> showHistory()
            1 -> showKeypad()
            else -> showContacts()
        }
    }

    private fun makeScroll(): LinearLayout {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, d(12))
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(18), d(8), d(18), d(16))
        }
        scroll.addView(column, FrameLayout.LayoutParams(-1, -2))
        content.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        return column
    }

    private fun sectionTitle(column: LinearLayout, title: String) {
        val titleView = text(title, 30f, white, true).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            setPadding(0, d(8), d(4), d(8))
        }
        column.addView(titleView, lp(-1, 62))
    }

    private fun showHistory() {
        val column = makeScroll()
        sectionTitle(column, "الأخيرة")
        val filters = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        }
        listOf("الكل", "فائتة").forEachIndexed { index, value ->
            val chip = text(value, 13f, if (index == 0) mint else muted)
            chip.background = rounded(if (index == 0) Color.rgb(18, 49, 40) else surface, 20f)
            filters.addView(chip, lp(76, 36).apply { marginStart = d(7) })
        }
        column.addView(filters, lp(-1, 46))
        column.addView(text("اليوم", 14f, muted, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, d(12), d(8), d(8))
        }, lp(-1, 38))
        if (history.isEmpty()) {
            column.addView(text("لا توجد مكالمات بعد", 15f, muted).apply {
                setPadding(d(12), d(35), d(12), d(35))
            }, lp(-1, 100))
            return
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface, 25f)
            setPadding(d(12), d(4), d(12), d(4))
        }
        history.forEachIndexed { index, entry ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(d(5), d(8), d(5), d(8))
            }
            val arrowColor = if (entry.first.contains("واردة")) green else muted
            row.addView(text(if (entry.first.contains("واردة")) "↙" else "↗", 23f, arrowColor, true), lp(42, 54))
            val details = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            details.addView(text(entry.second, 17f, white, true).apply { gravity = Gravity.RIGHT })
            details.addView(text(entry.third + "  •  " + entry.first, 12f, muted).apply { gravity = Gravity.RIGHT })
            row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("☎", 21f, mint).apply {
                setOnClickListener {
                    activeName = entry.second
                    activeNumber = entry.third
                    showCallOptions()
                }
            }, lp(44, 48))
            panel.addView(row)
            if (index != history.lastIndex) panel.addView(divider(), lp(-1, 1))
        }
        column.addView(panel, lp(-1, -2))
    }

    private fun showKeypad() {
        val column = makeScroll()
        sectionTitle(column, "لوحة المفاتيح")
        nameField = EditText(this).apply {
            hint = "الاسم (اختياري)"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 15f
            gravity = Gravity.CENTER
            setSingleLine(true)
            background = null
        }
        numberField = EditText(this).apply {
            hint = "أدخل رقم الهاتف"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 27f
            gravity = Gravity.CENTER
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
            background = null
        }
        column.addView(nameField, lp(-1, 38))
        column.addView(numberField, lp(-1, 52))
        val digits = arrayOf(
            arrayOf("1", "2", "3"), arrayOf("4", "5", "6"),
            arrayOf("7", "8", "9"), arrayOf("*", "0", "#")
        )
        val letters = arrayOf(
            arrayOf("", "ABC", "DEF"), arrayOf("GHI", "JKL", "MNO"),
            arrayOf("PQRS", "TUV", "WXYZ"), arrayOf("", "+", "")
        )
        digits.indices.forEach { rowIndex ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (colIndex in 0..2) {
                val key = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = rounded(Color.TRANSPARENT, 30f)
                    isClickable = true
                    isFocusable = true
                }
                key.addView(text(digits[rowIndex][colIndex], 30f, white), lp(-1, 39))
                if (letters[rowIndex][colIndex].isNotEmpty()) {
                    key.addView(text(letters[rowIndex][colIndex], 9f, muted), lp(-1, 17))
                } else {
                    key.addView(View(this), lp(-1, 17))
                }
                key.setOnClickListener { numberField?.append(digits[rowIndex][colIndex]) }
                row.addView(key, LinearLayout.LayoutParams(0, d(62), 1f).apply {
                    setMargins(d(4), d(2), d(4), d(2))
                })
            }
            column.addView(row, lp(-1, 66))
        }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val call = text("☎", 30f, white, true).apply {
            background = rounded(green, 60f)
            setOnClickListener {
                val raw = numberField?.text?.toString()?.trim().orEmpty()
                if (raw.isBlank()) {
                    Toast.makeText(this@MainActivity, "أدخل رقم الهاتف أولاً", Toast.LENGTH_SHORT).show()
                } else {
                    activeNumber = raw
                    activeName = nameField?.text?.toString()?.trim().orEmpty().ifBlank { findContactName(raw) ?: "رقم غير معروف" }
                    showCallOptions()
                }
            }
        }
        actions.addView(call, lp(68, 68))
        val erase = text("⌫", 25f, muted).apply {
            setOnClickListener {
                val value = numberField?.text
                if (!value.isNullOrEmpty()) value.delete(value.length - 1, value.length)
            }
        }
        actions.addView(erase, lp(58, 60))
        column.addView(actions, lp(-1, 82))
    }

    private fun showContacts() {
        val column = makeScroll()
        sectionTitle(column, "جهات الاتصال")
        val refresh = text("⟳  تحديث جهات الاتصال", 14f, mint).apply {
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setOnClickListener { importContacts() }
        }
        column.addView(refresh, lp(-1, 42))
        if (contacts.isEmpty()) {
            column.addView(text("لا توجد جهات اتصال معروضة. اضغط تحديث لقراءة جهات الاتصال الموجودة على هاتفك.", 14f, muted).apply {
                setPadding(d(14), d(24), d(14), d(24))
            }, lp(-1, 120))
            return
        }
        contacts.forEach { person ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(surface, 22f)
                setPadding(d(12), d(7), d(14), d(7))
                isClickable = true
            }
            val avatar = text(person.first.firstOrNull()?.toString() ?: "؟", 19f, white, true).apply {
                background = rounded(Color.rgb(75, 91, 145), 50f)
            }
            row.addView(avatar, lp(44, 44))
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            info.addView(text(person.first, 16f, white, true).apply { gravity = Gravity.RIGHT })
            info.addView(text(person.second, 12f, muted).apply { gravity = Gravity.RIGHT })
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(12) })
            row.setOnClickListener {
                activeName = person.first
                activeNumber = person.second
                showCallOptions()
            }
            column.addView(row, lp(-1, 60).apply { bottomMargin = d(7) })
        }
    }

    private fun findContactName(number: String): String? =
        contacts.firstOrNull { normalizeNumber(it.second) == normalizeNumber(number) }?.first

    private fun normalizeNumber(number: String): String = number.filter { it.isDigit() || it == '+' }

    private fun importContacts() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 410)
        } else readContacts()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 410) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) readContacts()
            else Toast.makeText(this, "لم يتم منح إذن جهات الاتصال", Toast.LENGTH_LONG).show()
        }
    }

    private fun readContacts() {
        val result = mutableListOf<Pair<String, String>>()
        try {
            val cursor: Cursor? = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC"
            )
            cursor?.use {
                val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (it.moveToNext()) {
                    val name = if (nameIndex >= 0) it.getString(nameIndex).orEmpty() else ""
                    val number = if (numberIndex >= 0) it.getString(numberIndex).orEmpty() else ""
                    if (number.isNotBlank()) result.add(name.ifBlank { "بدون اسم" } to number)
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "تعذرت قراءة جهات الاتصال", Toast.LENGTH_LONG).show()
            return
        }
        contacts = result.distinct()
        Toast.makeText(this, "تم تحديث " + contacts.size + " جهة اتصال", Toast.LENGTH_SHORT).show()
        showTab(2)
    }

    private fun searchContacts() {
        val input = EditText(this).apply { hint = "ابحث عن اسم أو رقم" }
        AlertDialog.Builder(this).setTitle("بحث في جهات الاتصال").setView(input)
            .setPositiveButton("بحث") { _, _ ->
                val query = input.text.toString().trim()
                val match = contacts.firstOrNull { it.first.contains(query, true) || it.second.contains(query) }
                if (match != null) {
                    activeName = match.first
                    activeNumber = match.second
                    showCallOptions()
                } else Toast.makeText(this, "لم يتم العثور على جهة اتصال", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun showCallOptions() {
        AlertDialog.Builder(this).setTitle(activeName)
            .setMessage(activeNumber)
            .setItems(arrayOf("اتصال تجريبي", "عرض مكالمة واردة تجريبية")) { _, which ->
                if (which == 0) chooseCallResult() else showIncomingScreen(activeName, activeNumber)
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun chooseCallResult() {
        val choices = arrayOf(
            "يرد بعد قليل", "يرد فوراً بضغطة واحدة",
            "المشترك مشغول بمكالمة أخرى", "يرفض الاتصال ثم يعاود الاتصال بي"
        )
        AlertDialog.Builder(this).setTitle("اختر سيناريو المكالمة التجريبية")
            .setItems(choices) { _, which ->
                when (which) {
                    0 -> startOutgoing(false)
                    1 -> startOutgoing(true)
                    2 -> showBusyMessage()
                    3 -> {
                        showOutgoingScreen()
                        handler.postDelayed({ if (!isFinishing) showIncomingScreen(activeName, activeNumber) }, 2200)
                    }
                }
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun showOutgoingScreen() {
        connected = false
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = gradient()
            setPadding(d(22), d(28), d(22), d(24))
        }
        page.addView(text("جارٍ الاتصال...", 17f, white), lp(-1, 48))
        page.addView(text(activeName, 31f, white, true), lp(-1, 64))
        page.addView(text(activeNumber, 18f, Color.rgb(220, 235, 235)), lp(-1, 40))
        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val cancel = text("إنهاء الاتصال", 16f, white, true).apply {
            background = rounded(Color.rgb(220, 55, 60), 50f)
            setOnClickListener { handler.removeCallbacks(timerTask); showTab(0) }
        }
        page.addView(cancel, lp(156, 58))
        content.removeAllViews()
        content.addView(page, FrameLayout.LayoutParams(-1, -1))
    }

    private fun startOutgoing(instant: Boolean) {
        speak("جاري الاتصال")
        showOutgoingScreen()
        handler.postDelayed({
            if (!isFinishing && !connected) {
                history.add(0, Triple("صادرة • تم الرد", activeName, activeNumber))
                showCallScreen()
                speak("مرحباً، هذه مكالمة تجريبية من تطبيق الهاتف")
            }
        }, if (instant) 250 else 2200)
    }

    private fun showBusyMessage() {
        history.add(0, Triple("صادرة • مشغول", activeName, activeNumber))
        AlertDialog.Builder(this).setTitle("الهاتف")
            .setMessage("عذراً، المشترك مشغول بمكالمة أخرى. يرجى المحاولة لاحقاً.")
            .setPositiveButton("حسناً", null).show()
        speak("عذراً، المشترك مشغول بمكالمة أخرى. يرجى المحاولة لاحقاً")
    }

    private fun playRingtone() {
        stopRingtone()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)
            ringtone?.play()
        } catch (_: Exception) { }
    }

    private fun stopRingtone() {
        try { ringtone?.stop() } catch (_: Exception) { }
        ringtone = null
    }

    private fun showIncomingScreen(name: String, number: String) {
        activeName = name
        activeNumber = number
        connected = false
        playRingtone()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = gradient()
            setPadding(d(22), d(28), d(22), d(24))
        }
        page.addView(text("مكالمة واردة", 18f, white), lp(-1, 54))
        page.addView(text(name, 31f, white, true), lp(-1, 68))
        page.addView(text(number, 18f, Color.rgb(220, 235, 235)), lp(-1, 40))
        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val reject = text("رفض", 17f, white, true).apply {
            background = rounded(Color.rgb(220, 55, 60), 60f)
            setOnClickListener {
                stopRingtone()
                history.add(0, Triple("واردة • مرفوضة", activeName, activeNumber))
                showTab(0)
            }
        }
        val answer = text("رد", 17f, white, true).apply {
            background = rounded(green, 60f)
            setOnClickListener {
                stopRingtone()
                history.add(0, Triple("واردة • تم الرد", activeName, activeNumber))
                showCallScreen()
            }
        }
        actions.addView(reject, lp(94, 94).apply { marginEnd = d(48) })
        actions.addView(answer, lp(94, 94))
        page.addView(actions, lp(-1, 112))
        content.removeAllViews()
        content.addView(page, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showCallScreen() {
        connected = true
        callStartedAt = System.currentTimeMillis()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = gradient()
            setPadding(d(18), d(18), d(18), d(14))
        }
        page.addView(text("مكالمة تجريبية", 16f, Color.rgb(220, 235, 235)), lp(-1, 42))
        page.addView(text(activeName, 29f, white, true), lp(-1, 58))
        page.addView(text(activeNumber, 17f, Color.rgb(220, 235, 235)), lp(-1, 34))
        callTimer = text("00:00", 17f, white)
        page.addView(callTimer, lp(-1, 36))
        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(Color.argb(205, 24, 34, 35), 34f)
            setPadding(d(12), d(14), d(12), d(12))
        }
        val labels = arrayOf(
            arrayOf("◉", "البلوتوث"), arrayOf("Ⅱ", "تعليق"), arrayOf("+", "إضافة"),
            arrayOf("▦", "لوحة المفاتيح"), arrayOf("♩", "كتم"), arrayOf("◖))", "مكبر الصوت")
        )
        for (r in 0..1) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (c in 0..2) {
                val item = labels[r * 3 + c]
                val button = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = rounded(Color.rgb(48, 59, 60), 22f)
                    isClickable = true
                    setOnClickListener {
                        when (item[1]) {
                            "لوحة المفاتيح" -> showInCallKeypad()
                            "تعليق" -> speak("تعليق المكالمة التجريبية")
                            "كتم" -> speak("تم تبديل الكتم التجريبي")
                            else -> speak(item[1])
                        }
                    }
                }
                button.addView(text(item[0], 22f, white), lp(-1, 34))
                button.addView(text(item[1], 11f, Color.rgb(220, 230, 230)), lp(-1, 24))
                row.addView(button, LinearLayout.LayoutParams(0, d(72), 1f).apply {
                    setMargins(d(4), d(4), d(4), d(4))
                })
            }
            panel.addView(row, lp(-1, 80))
        }
        val end = text("☎", 34f, white, true).apply {
            background = rounded(Color.rgb(224, 55, 61), 60f)
            setOnClickListener {
                connected = false
                handler.removeCallbacks(timerTask)
                history.add(0, Triple("صادرة • انتهت", activeName, activeNumber))
                showTab(0)
                speak("انتهت المكالمة التجريبية")
            }
        }
        panel.addView(end, lp(72, 72).apply { topMargin = d(8) })
        page.addView(panel, LinearLayout.LayoutParams(-1, -2))
        content.removeAllViews()
        content.addView(page, FrameLayout.LayoutParams(-1, -1))
        handler.removeCallbacks(timerTask)
        handler.post(timerTask)
    }

    private fun showInCallKeypad() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(20, 38, 40), 28f)
            setPadding(d(16), d(10), d(16), d(10))
        }
        arrayOf("1     2     3", "4     5     6", "7     8     9", "*     0     #").forEach {
            panel.addView(text(it, 23f, white), lp(-1, 44))
        }
        AlertDialog.Builder(this).setTitle("لوحة المفاتيح").setView(panel)
            .setPositiveButton("إغلاق", null).show()
    }

    private fun scheduleIncoming() {
        if (contacts.isEmpty()) {
            AlertDialog.Builder(this).setMessage("حدّث جهات الاتصال أولاً حتى تختار اسماً ورقماً موجودين في هاتفك.")
                .setPositiveButton("تحديث") { _, _ -> importContacts() }
                .setNegativeButton("إلغاء", null).show()
            return
        }
        val options = contacts.map { it.first + " • " + it.second }.toTypedArray()
        AlertDialog.Builder(this).setTitle("اختر جهة الاتصال").setItems(options) { _, index ->
            val person = contacts[index]
            val now = Calendar.getInstance()
            DatePickerDialog(this, { _, year, month, day ->
                val calendar = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                TimePickerDialog(this, { _, hour, minute ->
                    calendar.set(Calendar.HOUR_OF_DAY, hour)
                    calendar.set(Calendar.MINUTE, minute)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    if (calendar.timeInMillis <= System.currentTimeMillis()) {
                        Toast.makeText(this, "اختر وقتاً قادماً", Toast.LENGTH_LONG).show()
                    } else {
                        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
                        val intent = Intent(this, ScheduledCallReceiver::class.java).apply {
                            putExtra("person_name", person.first)
                            putExtra("person_number", person.second)
                        }
                        val pending = PendingIntent.getBroadcast(
                            this, person.second.hashCode(), intent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        try {
                            if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
                            } else if (Build.VERSION.SDK_INT >= 23) {
                                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
                            } else {
                                alarm.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
                            }
                            Toast.makeText(this, "تمت جدولة مكالمة واردة تجريبية", Toast.LENGTH_LONG).show()
                        } catch (_: SecurityException) {
                            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
                            Toast.makeText(this, "تمت الجدولة بتنبيه تقريبي حسب قيود النظام", Toast.LENGTH_LONG).show()
                        }
                    }
                }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show()
            }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show()
        }.setNegativeButton("إلغاء", null).show()
    }

    override fun onDestroy() {
        stopRingtone()
        connected = false
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
