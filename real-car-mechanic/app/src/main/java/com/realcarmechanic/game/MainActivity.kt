package com.realcarmechanic.game

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val tasks = listOf(
        "فحص البطارية", "تبديل فلتر الهواء", "فحص شمعات الإشعال",
        "فحص خرطوم الرديتر", "فحص سير الدينمو"
    )
    private var currentTask = 0
    private lateinit var taskLabel: TextView
    private lateinit var progressLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(17, 23, 29)
        window.navigationBarColor = Color.rgb(17, 23, 29)
        showGame()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun showGame() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(20, 27, 33))
            setPadding(dp(18), dp(18), dp(18), dp(14))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val title = TextView(this).apply {
            text = "REAL CAR MECHANIC"
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        content.addView(title, matchWrap())
        val subtitle = TextView(this).apply {
            text = "ورشة الصيانة • التدريب الأول"
            textSize = 16f
            setTextColor(Color.rgb(180, 195, 205))
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(18))
        }
        content.addView(subtitle, matchWrap())
        val garage = TextView(this).apply {
            text = "🚗\n\n╔════════════════════════════╗\n║       ورشة ميكانيك السيارات       ║\n╚════════════════════════════╝\n\n🔧   🛠️   ⚙️"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(42, 55, 64))
            setPadding(dp(12), dp(28), dp(12), dp(28))
        }
        content.addView(garage, LinearLayout.LayoutParams(-1, dp(210)))
        progressLabel = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.rgb(105, 220, 160))
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        }
        content.addView(progressLabel, matchWrap())
        taskLabel = TextView(this).apply {
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(18), dp(12), dp(18))
            setBackgroundColor(Color.rgb(42, 55, 64))
        }
        content.addView(taskLabel, matchWrap())
        val action = Button(this).apply {
            text = "إنجاز المهمة"
            textSize = 17f
            setOnClickListener { completeTask() }
        }
        content.addView(action, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(14) })
        val reset = Button(this).apply {
            text = "إعادة التدريب من البداية"
            setOnClickListener {
                currentTask = 0
                updateTask()
            }
        }
        content.addView(reset, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(8) })
        val note = TextView(this).apply {
            text = "هذه نسخة تدريبية تجريبية. جميع عمليات الصيانة داخل اللعبة افتراضية ولا تتصل بسيارة حقيقية."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(10))
        }
        content.addView(note, matchWrap())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        updateTask()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)

    private fun updateTask() {
        if (currentTask >= tasks.size) {
            progressLabel.text = "اكتمل التدريب بنجاح"
            taskLabel.text = "أحسنت! أنهيت جميع مهام الصيانة."
        } else {
            progressLabel.text = "المهمة ${currentTask + 1} من ${tasks.size}"
            taskLabel.text = tasks[currentTask]
        }
    }

    private fun completeTask() {
        if (currentTask < tasks.size) {
            Toast.makeText(this, "تم إنجاز: ${tasks[currentTask]}", Toast.LENGTH_SHORT).show()
            currentTask++
            updateTask()
        } else {
            Toast.makeText(this, "أعد التدريب لبدء مهام جديدة", Toast.LENGTH_SHORT).show()
        }
    }
}
