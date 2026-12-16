package com.freeconnect.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.*
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.net.*
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val port = 45454
    private val rate = 8000
    private val running = AtomicBoolean(false)
    private var sendSocket: DatagramSocket? = null
    private var receiverSocket: DatagramSocket? = null
    private var recorder: AudioRecord? = null
    private var player: AudioTrack? = null
    private var lock: WifiManager.MulticastLock? = null
    private val tag = UUID.randomUUID().toString().take(8).toByteArray()
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 22, 40)
        window.navigationBarColor = Color.rgb(10, 22, 40)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(26, 44, 26, 24)
            setBackgroundColor(Color.rgb(10, 22, 40))
        }
        fun text(value: String, size: Float, color: Int) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        }
        val title = text("اتصال مجاني", 30f, Color.WHITE)
        val desc = text("مكالمات صوتية عبر الشبكة المحلية والإنترنت", 15f, Color.LTGRAY)
        status = text("اختر طريقة الاتصال", 16f, Color.rgb(130, 225, 190))
        status.setPadding(8, 24, 8, 24)
        fun button(label: String, action: () -> Unit) = Button(this).apply {
            text = label; isAllCaps = false; textSize = 16f
            setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(15, 116, 121))
            setOnClickListener { action() }
        }
        val local = button("اتصال قريب دون إنترنت") { startLocal() }
        val online = button("مكالمة عبر الإنترنت (Wi-Fi)") { createRoom() }
        val stop = button("إنهاء المكالمة") { stopLocal(); status.text = "تم إنهاء الاتصال" }
        val info = text(
            "للاتصال المحلي: افتح التطبيق على الهاتفين، وصِلهما بشبكة Wi-Fi واحدة أو بنقطة اتصال من أحدهما، ثم اضغط بدء الاتصال على كليهما. لا يحتاج ذلك إلى إنترنت أو رصيد هاتف.\n\nللاتصال عبر الإنترنت: ينشئ التطبيق غرفة صوتية على خدمة Jitsi؛ يحتاج الطرفان إلى الإنترنت وفتح الغرفة نفسها.",
            14f, Color.rgb(205, 215, 230)
        )
        info.setPadding(4, 24, 4, 0)
        root.addView(title, params()); root.addView(desc, params())
        root.addView(status, params())
        root.addView(local, buttonParams()); root.addView(online, buttonParams()); root.addView(stop, buttonParams())
        root.addView(info, params())
        setContentView(root)
    }

    private fun params() = LinearLayout.LayoutParams(-1, -2)
    private fun buttonParams() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 }

    private fun startLocal() {
        if (running.get()) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 71); return
        }
        try {
            val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            lock = wifi.createMulticastLock("freeconnect").apply { setReferenceCounted(false); acquire() }
            val inputSize = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val outputSize = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (inputSize <= 0 || outputSize <= 0) error("Audio غير مدعوم")
            recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(inputSize, 2048))
            player = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(outputSize, 2048)).setTransferMode(AudioTrack.MODE_STREAM).build()
            sendSocket = DatagramSocket().apply { broadcast = true }
            receiverSocket = DatagramSocket(null).apply {
                reuseAddress = true; broadcast = true; bind(InetSocketAddress(port))
            }
            running.set(true); recorder!!.startRecording(); player!!.play()
            thread(name = "fc-send") {
                val buffer = ByteArray(640)
                while (running.get()) {
                    val count = try { recorder?.read(buffer, 0, buffer.size) ?: -1 } catch (_: Exception) { -1 }
                    if (count > 0) {
                        val packet = ByteArray(8 + count)
                        System.arraycopy(tag, 0, packet, 0, 8)
                        System.arraycopy(buffer, 0, packet, 8, count)
                        try { sendSocket?.send(DatagramPacket(packet, packet.size, InetAddress.getByName("255.255.255.255"), port)) } catch (_: Exception) {}
                    }
                }
            }
            thread(name = "fc-receive") {
                val data = ByteArray(1500)
                while (running.get()) {
                    try {
                        val packet = DatagramPacket(data, data.size)
                        receiverSocket?.receive(packet)
                        if (packet.length > 8 && !data.copyOfRange(0, 8).contentEquals(tag))
                            player?.write(data, 8, packet.length - 8)
                    } catch (_: Exception) { if (!running.get()) break }
                }
            }
            status.text = "الاتصال المحلي يعمل… تأكد أن الهاتف الآخر على الشبكة نفسها."
        } catch (e: Exception) {
            stopLocal()
            status.text = "تعذر بدء الاتصال: " + (e.localizedMessage ?: "تحقق من Wi-Fi والميكروفون")
        }
    }

    private fun createRoom() {
        val room = "FreeConnect-" + UUID.randomUUID().toString().replace("-", "").take(12)
        val url = "https://meet.jit.si/" + room
        status.text = "أرسل رابط الغرفة للطرف الآخر. يلزم الإنترنت."
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "انضم إلى المكالمة الصوتية: " + url)
        }
        try {
            startActivity(Intent.createChooser(share, "مشاركة رابط المكالمة"))
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر فتح خدمة المكالمات", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopLocal() {
        running.set(false)
        try { recorder?.stop() } catch (_: Exception) {}
        try { player?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        try { sendSocket?.close() } catch (_: Exception) {}
        try { receiverSocket?.close() } catch (_: Exception) {}
        try { lock?.release() } catch (_: Exception) {}
        recorder = null; player = null; sendSocket = null; receiverSocket = null; lock = null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 71 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startLocal()
        else if (requestCode == 71) status.text = "يجب السماح باستخدام الميكروفون."
    }

    override fun onDestroy() { stopLocal(); super.onDestroy() }
}