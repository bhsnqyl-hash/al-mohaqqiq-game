package com.realcarmechanic.game

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max

class MainActivity : Activity() {
    private lateinit var game: MechanicRenderer
    private lateinit var taskText: TextView
    private lateinit var progressText: TextView
    private lateinit var actionButton: Button
    private var taskIndex = 0
    private var repaired = BooleanArray(5)
    private val tasks = listOf(
        "البطارية — افحص وثبّت البطارية",
        "فلتر الهواء — أخرج الفلتر واستبدله",
        "شمعات الإشعال — افحص الشمعات",
        "خرطوم الرديتر — افحص نظام التبريد",
        "سير الدينمو — أعد تركيب السير"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 18, 23)
        window.navigationBarColor = Color.rgb(12, 18, 23)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.rgb(12, 18, 23)) }
        game = MechanicRenderer()
        val surface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(game)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { game.beginLook(event.x, event.y); true }
                    MotionEvent.ACTION_MOVE -> { game.dragLook(event.x, event.y); true }
                    else -> true
                }
            }
        }
        root.addView(surface, FrameLayout.LayoutParams(-1, -1))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setBackgroundColor(Color.argb(225, 10, 17, 22))
        }
        top.addView(label("REAL CAR MECHANIC  •  ورشة الإصلاح", 17f, Color.WHITE, true))
        taskText = label(tasks[0], 14f, Color.rgb(165, 231, 194), true)
        top.addView(taskText)
        progressText = label("المهام المنجزة: 0 / 5", 12f, Color.LTGRAY, false)
        top.addView(progressText)
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.argb(230, 10, 17, 22))
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        fun control(text: String, click: () -> Unit): Button {
            return Button(this).apply {
                this.text = text
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(38, 65, 74)))
                setOnClickListener { click() }
                controls.addView(this, LinearLayout.LayoutParams(dp(104), dp(52)).apply {
                    marginStart = dp(3); marginEnd = dp(3)
                })
            }
        }
        control("◀ يسار") { game.move(-0.25f, 0f) }
        control("▲ أمام") { game.move(0f, -0.3f) }
        control("▼ خلف") { game.move(0f, 0.3f) }
        control("يمين ▶") { game.move(0.25f, 0f) }
        actionButton = control("نفّذ الإصلاح") { performRepair() }
        control("سيارة جديدة") { nextJob() }
        scroll.addView(controls)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        val hint = label("اسحب على المشهد للنظر حول السيارة • تحرك بالأزرار • نفّذ مهام الإصلاح", 11f, Color.WHITE, false).apply {
            setPadding(dp(8), dp(5), dp(8), dp(5))
            setBackgroundColor(Color.argb(180, 0, 0, 0))
            gravity = Gravity.CENTER
        }
        val hintParams = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        hintParams.bottomMargin = dp(64)
        root.addView(hint, hintParams)
        setContentView(root)
        refreshTask()
    }

    private fun performRepair() {
        if (taskIndex >= tasks.size) {
            Toast.makeText(this, "أكملت طلب الزبون! أحسنت.", Toast.LENGTH_LONG).show()
            return
        }
        repaired[taskIndex] = true
        game.setRepaired(taskIndex, true)
        Toast.makeText(this, "تم إنجاز: " + tasks[taskIndex].substringBefore(" —"), Toast.LENGTH_SHORT).show()
        taskIndex++
        refreshTask()
    }

    private fun nextJob() {
        if (repaired.any { !it }) {
            Toast.makeText(this, "أكمل مهام السيارة الحالية أولاً.", Toast.LENGTH_SHORT).show()
            return
        }
        repaired = BooleanArray(5)
        taskIndex = 0
        game.resetRepairs()
        refreshTask()
        Toast.makeText(this, "وصلت سيارة جديدة إلى الكراج.", Toast.LENGTH_SHORT).show()
    }

    private fun refreshTask() {
        progressText.text = "المهام المنجزة: " + repaired.count { it } + " / 5"
        taskText.text = if (taskIndex < tasks.size) "المهمة " + (taskIndex + 1) + ": " + tasks[taskIndex] else "اكتمل إصلاح السيارة — جاهز لاستلام سيارة جديدة"
        actionButton.text = if (taskIndex < tasks.size) "نفّذ الإصلاح" else "اكتمل الإصلاح"
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onPause() { super.onPause(); if (::game.isInitialized) game.pause() }
    override fun onResume() { super.onResume(); if (::game.isInitialized) game.resume() }
}

private class MechanicRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private var posHandle = 0
    private var mvpHandle = 0
    private var colorHandle = 0
    private lateinit var cube: FloatBuffer
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mv = FloatArray(16)
    private val mvp = FloatArray(16)
    @Volatile private var yaw = 0f
    @Volatile private var pitch = -0.10f
    @Volatile private var camX = 0f
    @Volatile private var camZ = 4.8f
    private var lastX = 0f
    private var lastY = 0f
    private val repaired = BooleanArray(5)

    fun beginLook(x: Float, y: Float) { lastX = x; lastY = y }
    fun dragLook(x: Float, y: Float) {
        yaw = (yaw - (x - lastX) * 0.004f).coerceIn(-1.25f, 1.25f)
        pitch = (pitch - (y - lastY) * 0.003f).coerceIn(-0.48f, 0.35f)
        lastX = x; lastY = y
    }
    fun move(x: Float, z: Float) {
        camX = (camX + x).coerceIn(-3f, 3f)
        camZ = (camZ + z).coerceIn(2.3f, 7f)
    }
    fun setRepaired(index: Int, value: Boolean) { if (index in repaired.indices) repaired[index] = value }
    fun resetRepairs() { for (i in repaired.indices) repaired[i] = false }
    fun pause() {}
    fun resume() {}

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.055f, 0.075f, 0.085f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vertices = floatArrayOf(
            -0.5f,-0.5f,0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f,
            0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f,
            0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f,
            -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f
        )
        cube = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        cube.put(vertices).position(0)
        val vs = "attribute vec4 aPosition; uniform mat4 uMVP; void main(){ gl_Position=uMVP*aPosition; }"
        val fs = "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }"
        program = GLES20.glCreateProgram()
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        GLES20.glAttachShader(program, v); GLES20.glAttachShader(program, f); GLES20.glLinkProgram(program)
        posHandle = GLES20.glGetAttribLocation(program, "aPosition")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
    }

    private fun compileShader(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source); GLES20.glCompileShader(id)
        return id
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 58f, width.toFloat() / max(1, height), 0.1f, 60f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val lx = kotlin.math.sin(yaw)
        val lz = -kotlin.math.cos(yaw)
        Matrix.setLookAtM(view, 0, camX, 1.58f, camZ, camX + lx, 1.45f + pitch, camZ + lz, 0f, 1f, 0f)
        GLES20.glUseProgram(program)
        GLES20.glEnableVertexAttribArray(posHandle)
        cube.position(0)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 12, cube)

        // Workshop
        draw(-0.15f,-0.16f,-1f,12f,0.25f,14f,0.20f,0.23f,0.25f)
        draw(-5.7f,2.1f,-1f,0.25f,4.5f,14f,0.12f,0.16f,0.19f)
        draw(5.7f,2.1f,-1f,0.25f,4.5f,14f,0.12f,0.16f,0.19f)
        draw(0f,4.4f,-1f,11.5f,0.18f,14f,0.10f,0.13f,0.15f)
        draw(-4.5f,0.85f,-1.5f,1f,1.7f,1.2f,0.12f,0.22f,0.27f)
        draw(4.45f,0.8f,-2.2f,1.4f,1.6f,1f,0.18f,0.20f,0.22f)
        draw(3.9f,1.55f,-2.2f,2.1f,0.12f,1.1f,0.48f,0.50f,0.52f)
        // Car body and cabin
        draw(0f,0.62f,-0.2f,2.25f,0.62f,4.1f,0.10f,0.34f,0.48f)
        draw(0f,1.22f,-0.72f,1.72f,0.88f,1.9f,0.08f,0.25f,0.36f)
        draw(0f,0.39f,1.91f,2.2f,0.22f,0.22f,0.16f,0.18f,0.19f)
        draw(0f,0.42f,-2.23f,2.1f,0.2f,0.2f,0.16f,0.18f,0.19f)
        for (x in listOf(-1.13f,1.13f)) for (z in listOf(-1.45f,1.35f)) {
            draw(x,0.38f,z,0.34f,0.72f,0.72f,0.035f,0.04f,0.045f)
            draw(x,0.38f,z,0.18f,0.42f,0.42f,0.42f,0.45f,0.47f)
        }
        // Raised hood and engine bay
        draw(0f,1.12f,1f,1.95f,0.10f,1.18f,0.07f,0.23f,0.33f)
        draw(-0.55f,0.83f,0.78f,0.62f,0.38f,0.65f,0.23f,0.25f,0.26f)
        draw(0.48f,0.82f,0.78f,0.56f,0.32f,0.58f,0.30f,0.32f,0.33f)
        val colors = arrayOf(
            floatArrayOf(0.85f,0.66f,0.18f), floatArrayOf(0.56f,0.58f,0.60f),
            floatArrayOf(0.62f,0.62f,0.64f), floatArrayOf(0.28f,0.48f,0.56f),
            floatArrayOf(0.52f,0.54f,0.56f)
        )
        val positions = arrayOf(
            floatArrayOf(-0.62f,1.10f,0.67f), floatArrayOf(0f,1.12f,0.60f),
            floatArrayOf(0.62f,1.10f,0.68f), floatArrayOf(-0.32f,0.88f,1.12f),
            floatArrayOf(0.35f,0.88f,1.12f)
        )
        for (i in 0..4) {
            val c = if (repaired[i]) floatArrayOf(0.18f,0.58f,0.31f) else colors[i]
            draw(positions[i][0],positions[i][1],positions[i][2],0.28f,0.18f,0.28f,c[0],c[1],c[2])
        }
        // First-person hands and tool, rendered in camera space
        Matrix.setIdentityM(view,0)
        draw(-0.34f,-0.62f,-1.35f,0.24f,0.22f,0.34f,0.72f,0.48f,0.34f,true)
        draw(0.34f,-0.62f,-1.35f,0.24f,0.22f,0.34f,0.72f,0.48f,0.34f,true)
        draw(0.20f,-0.48f,-1.05f,0.09f,0.08f,0.62f,0.58f,0.62f,0.66f,true)
        GLES20.glDisableVertexAttribArray(posHandle)
    }

    private fun draw(x: Float,y: Float,z: Float,sx: Float,sy: Float,sz: Float,r: Float,g: Float,b: Float,cameraSpace: Boolean = false) {
        Matrix.setIdentityM(model,0)
        Matrix.translateM(model,0,x,y,z)
        Matrix.scaleM(model,0,sx,sy,sz)
        if (cameraSpace) Matrix.setIdentityM(view,0)
        Matrix.multiplyMM(mv,0,view,0,model,0)
        Matrix.multiplyMM(mvp,0,projection,0,mv,0)
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0)
        GLES20.glUniform4f(colorHandle,r,g,b,1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36)
    }
}
