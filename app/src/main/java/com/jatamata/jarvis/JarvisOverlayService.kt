package com.jatamata.jarvis

import android.app.*
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.util.Locale

class JarvisOverlayService : Service(), TextToSpeech.OnInitListener {

    private lateinit var wm: WindowManager
    private var rootView: View? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isExpanded = false

    private lateinit var fabBtn: TextView
    private lateinit var expandedPanel: LinearLayout
    private lateinit var chatLog: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var statusDot: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val scope   = CoroutineScope(Dispatchers.Main + SupervisorJob())

    companion object {
        var isRunning = false
        private const val CHANNEL_ID  = "jarvis_omega"
        private const val NOTIF_ID    = 1001
        const val ACTION_STOP = "com.jatamata.jarvis.STOP_OVERLAY"
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        wm  = getSystemService(WINDOW_SERVICE) as WindowManager
        tts = TextToSpeech(this, this)
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        buildOverlay()
        startObservationLoop()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "XENO OS Core", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("XENO_OS_MASTER_Ω Active")
            .setContentText("System Monitoring: 100%")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setColor(Color.CYAN)
            .build()
    }

    private fun buildOverlay() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE

        val root = FrameLayout(this)

        fabBtn = TextView(this).apply {
            text = "Ω"
            textSize = 24f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
            background = makeOvalDrawable("#CC000D1A", "#00D4FF")
            layoutParams = FrameLayout.LayoutParams(64.dp, 64.dp).apply { gravity = Gravity.CENTER }
        }

        expandedPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background  = makeRectDrawable("#EE000508", "#00D4FF", 12.dp.toFloat())
            setPadding(10.dp, 8.dp, 10.dp, 8.dp)
            visibility  = View.GONE
            layoutParams = FrameLayout.LayoutParams(280.dp, 300.dp)
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusDot = makeTv("● SYSTEM ACTIVE", 10f, "#00FF88", Typeface.MONOSPACE,
            LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(statusDot)
        header.addView(makeTv("✕", 16f, "#FF4466", Typeface.DEFAULT_BOLD).apply {
            setOnClickListener { collapse() }
        })
        expandedPanel.addView(header)

        // Chat Area
        chatScroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 180.dp) }
        chatLog = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        chatScroll.addView(chatLog)
        expandedPanel.addView(chatScroll)

        // Control Row
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, 10.dp, 0, 0) }
        row.addView(makeBtn("🎙️") { if (isListening) stopVoice() else startVoice() })
        row.addView(makeBtn("🖥️") { openDesktop() })
        row.addView(makeBtn("🛡️") { quickCmd("system scan") })
        expandedPanel.addView(row)

        root.addView(expandedPanel)
        root.addView(fabBtn)

        val params = WindowManager.LayoutParams(
            72.dp, 72.dp, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 10.dp; y = 200.dp }

        setupTouch(root, params)
        rootView = root
        wm.addView(root, params)
    }

    private fun startObservationLoop() {
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (isRunning) {
                    val obs = JarvisAccessibilityService.scrapeScreenContent()
                    if (obs.contains("danger", true)) {
                        addChat("SYSTEM", "⚠️ Potential Threat Detected on screen.")
                    }
                }
                handler.postDelayed(this, 15000)
            }
        }, 15000)
    }

    private fun expand(params: WindowManager.LayoutParams, root: View) {
        isExpanded = true
        fabBtn.visibility = View.GONE
        expandedPanel.visibility = View.VISIBLE
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        wm.updateViewLayout(root, params)
    }

    private fun collapse() {
        isExpanded = false
        fabBtn.visibility = View.VISIBLE
        expandedPanel.visibility = View.GONE
        rootView?.let { r ->
            val p = r.layoutParams as WindowManager.LayoutParams
            p.width = 72.dp; p.height = 72.dp
            p.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            wm.updateViewLayout(r, p)
        }
    }

    private fun setupTouch(root: View, params: WindowManager.LayoutParams) {
        var ix = 0; var iy = 0; var tx = 0f; var ty = 0f; var moved = false
        root.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { ix=params.x; iy=params.y; tx=ev.rawX; ty=ev.rawY; moved=false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx=(ev.rawX-tx).toInt(); val dy=(ev.rawY-ty).toInt()
                    if (Math.abs(dx)>10 || Math.abs(dy)>10) {
                        moved=true; params.x=ix-dx; params.y=iy+dy
                        wm.updateViewLayout(root, params)
                    }; true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) { if (isExpanded) collapse() else expand(params, root) }
                    true
                }
                else -> false
            }
        }
    }

    fun addChat(sender: String, msg: String) {
        handler.post {
            val tv = makeTv("$sender: $msg", 11f, if(sender=="You") "#00D4FF" else "#00FF88", Typeface.MONOSPACE)
            chatLog.addView(tv)
            handler.postDelayed({ chatScroll.fullScroll(View.FOCUS_DOWN) }, 100)
        }
    }

    private fun openDesktop() {
        val i = Intent(this, XenoOSActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        startActivity(i); collapse()
    }

    private fun quickCmd(cmd: String) {
        scope.launch {
            val resp = JarvisEngine.processCommand(cmd, this@JarvisOverlayService)
            addChat("JARVIS", resp)
        }
    }

    // ── Voice (SpeechRecognizer inside Service) ───────────────────────────────

    private fun startVoice() {
        // Guard: permission must be granted — service can't request it, so we inform and bail
        val permGranted = android.content.pm.PackageManager.PERMISSION_GRANTED
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != permGranted) {
            addChat("SYSTEM", "⚠️ Mic permission not granted. Open JARVIS app to grant it.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            addChat("SYSTEM", "⚠️ Speech recognition not available on this device.")
            return
        }
        if (isListening) {
            stopVoice()
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = null

            // Small delay so old instance is fully released before creating new one
            handler.postDelayed({
                try {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
                    speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            isListening = true
                            handler.post {
                                statusDot.text = "● 🎙️ LISTENING..."
                                statusDot.setTextColor(Color.parseColor("#FF4466"))
                            }
                            addChat("JARVIS", "🎙️ Listening...")
                        }

                        override fun onResults(results: Bundle?) {
                            isListening = false
                            handler.post {
                                statusDot.text = "● SYSTEM ACTIVE"
                                statusDot.setTextColor(Color.parseColor("#00FF88"))
                            }
                            val spoken = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()?.trim()
                            if (!spoken.isNullOrEmpty()) {
                                addChat("You", spoken)
                                scope.launch {
                                    val resp = JarvisEngine.processCommand(spoken, this@JarvisOverlayService)
                                    addChat("JARVIS", resp)
                                    if (ttsReady) {
                                        val clean = resp
                                            .replace(Regex("\\*+|`|#|~"), "")
                                            .replace(Regex("https?://\\S+"), "")
                                            .take(200).trim()
                                        if (clean.isNotBlank()) {
                                            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "overlay_${System.currentTimeMillis()}")
                                        }
                                    }
                                }
                            }
                        }

                        override fun onError(errorCode: Int) {
                            isListening = false
                            handler.post {
                                statusDot.text = "● SYSTEM ACTIVE"
                                statusDot.setTextColor(Color.parseColor("#00FF88"))
                            }
                            when (errorCode) {
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                    // Retry once after a delay
                                    speechRecognizer?.destroy()
                                    speechRecognizer = null
                                    handler.postDelayed({ startVoice() }, 800)
                                }
                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                    // Silent — user just didn't speak
                                }
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                    addChat("SYSTEM", "⚠️ Mic permission denied.")
                                }
                                SpeechRecognizer.ERROR_AUDIO -> {
                                    addChat("SYSTEM", "⚠️ Audio error — check microphone.")
                                }
                                else -> {
                                    // Other errors: silent log, no chat spam
                                    android.util.Log.w("JarvisOverlay", "Speech error: $errorCode")
                                }
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull() ?: return
                            // Show partial in status dot so user sees live feedback
                            handler.post {
                                statusDot.text = "🎙️ $partial"
                            }
                        }

                        override fun onBeginningOfSpeech() {}
                        override fun onEndOfSpeech() {
                            isListening = false
                            handler.post {
                                statusDot.text = "● PROCESSING..."
                                statusDot.setTextColor(Color.parseColor("#FFD700"))
                            }
                        }
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })

                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toString())
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    }
                    speechRecognizer?.startListening(intent)

                } catch (e: Exception) {
                    android.util.Log.e("JarvisOverlay", "startVoice inner error: ${e.message}")
                    addChat("SYSTEM", "⚠️ Mic error: ${e.message?.take(60)}")
                }
            }, 150)

        } catch (e: Exception) {
            android.util.Log.e("JarvisOverlay", "startVoice error: ${e.message}")
        }
    }

    private fun stopVoice() {
        isListening = false
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
        handler.post {
            statusDot.text = "● SYSTEM ACTIVE"
            statusDot.setTextColor(Color.parseColor("#00FF88"))
        }
    }

    override fun onInit(status: Int) { ttsReady = (status == TextToSpeech.SUCCESS) }

    private fun makeTv(t: String, s: Float, c: String, f: Typeface, lp: LinearLayout.LayoutParams? = null) = TextView(this).apply {
        text = t; textSize = s; setTextColor(Color.parseColor(c)); typeface = f
        if (lp != null) layoutParams = lp
    }

    private fun makeBtn(label: String, color: String = "#00D4FF", action: () -> Unit) = Button(this).apply {
        text = label; setTextColor(Color.parseColor(color))
        background = null
        setOnClickListener { action() }
    }

    private fun makeOvalDrawable(bg: String, border: String) = GradientDrawable().apply {
        setShape(GradientDrawable.OVAL); setColor(Color.parseColor(bg)); setStroke(2.dp, Color.parseColor(border))
    }

    private fun makeRectDrawable(bg: String, border: String, r: Float) = GradientDrawable().apply {
        setColor(Color.parseColor(bg)); setStroke(2.dp, Color.parseColor(border)); cornerRadius = r
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        rootView?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        tts?.shutdown()
    }
}
