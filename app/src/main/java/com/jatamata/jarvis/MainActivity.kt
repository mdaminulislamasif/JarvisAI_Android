package com.jatamata.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.graphics.Typeface
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jatamata.jarvis.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var binding: ActivityMainBinding
    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var tts: TextToSpeech
    private var isListening   = false
    private var ttsReady      = false
    private var speechAvailable = false
    private var chatFragment: ChatFragment? = null
    private var currentTab = "jarvis"

    companion object {
        private const val PERMISSION_CODE      = 101
        private const val OVERLAY_PERMISSION_CODE = 102
        private const val TAG = "JARVIS_MAIN"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        speechAvailable = SpeechRecognizer.isRecognitionAvailable(this)
        Log.d(TAG, "Speech recognition available: $speechAvailable")
        
        JarvisEngine.loadMemory(this)
        initTTS()
        initFragments()
        initBottomNav()
        initInputBar()
        requestPerms()
        startClock()
        switchTab("jarvis")
    }

    // ── TTS ───────────────────────────────────────────────────────────────────
    private fun initTTS() {
        tts = try { TextToSpeech(this, this, "com.google.android.tts") }
        catch (e: Exception) { TextToSpeech(this, this) }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { 
            Log.e(TAG, "TTS Init failed")
            tts = TextToSpeech(this, this); return 
        }
        ttsReady = false
        VoiceCloneManager.pickBestVoice(tts)
        for (locale in listOf(Locale("bn","BD"), Locale("hi","IN"), Locale.US)) {
            val r = tts.setLanguage(locale)
            if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) break
        }
        tts.setSpeechRate(0.85f); tts.setPitch(1.15f)
        VoiceCloneManager.applyToTTS(tts, this)
        ttsReady = true
        Handler(Looper.getMainLooper()).postDelayed({ speak("JARVIS online!") }, 1200)
    }

    // ── Fragments ─────────────────────────────────────────────────────────────
    private fun initFragments() {
        chatFragment = ChatFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.mainContainer, chatFragment!!)
            .commitAllowingStateLoss()
    }

    // ── Bottom Navigation ─────────────────────────────────────────────────────
    private fun initBottomNav() {
        binding.navFeed.setOnClickListener   { switchTab("feed") }
        binding.navCompass.setOnClickListener{ showCompassTab() }
        binding.navCreate.setOnClickListener { go(JarvisPostActivity::class.java) }
        binding.navMessage.setOnClickListener{ showMessageTab() }
        binding.navJarvis.setOnClickListener { switchTab("jarvis") }
    }

    private fun switchTab(tab: String) {
        currentTab = tab
        updateNavColors(tab)
        when (tab) {
            "feed" -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.mainContainer, SocialFeedFragment())
                    .commitAllowingStateLoss()
                binding.inputBar.visibility = View.GONE
            }
            "jarvis" -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.mainContainer, JarvisPanelFragment())
                    .commitAllowingStateLoss()
                binding.inputBar.visibility = View.VISIBLE
            }
        }
    }

    private fun updateNavColors(active: String) {
        val tabs = mapOf(
            "feed"   to binding.navFeed,
            "jarvis" to binding.navJarvis
        )
        tabs.forEach { (key, view) ->
            val icon = view.getChildAt(0)
            val label = view.getChildAt(1) as? TextView
            val isActive = key == active
            icon?.alpha = if (isActive) 1f else 0.5f
            label?.setTextColor(if (isActive) Color.parseColor("#00D4FF") else Color.parseColor("#556677"))
        }
    }

    private fun showMessageTab() {
        val ctx = this
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#080C14"))
            setPadding(16.dp, 16.dp, 16.dp, 24.dp)
        }

        // Header
        root.addView(TextView(ctx).apply {
            text = "💬 MESSAGES"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setPadding(0, 0, 0, 16.dp)
        })

        // Followed accounts with live status
        val accounts = listOf(
            Triple("Admin_XENO",   true,  "Hey, check the new update! 🔥"),
            Triple("System_Bot",   true,  "Daily sync complete ✅"),
            Triple("Support_Node", false, "Your ticket #441 was resolved."),
            Triple("Mim_Official", true,  "Going live soon! 🎙️"),
            Triple("Rafi_Live",    false, "That was an amazing game 🎮"),
            Triple("ASIF_GK",      false, "Quran quiz battle tonight!")
        )

        accounts.forEach { (name, isLive, lastMsg) ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(8.dp, 10.dp, 8.dp, 10.dp)
                setOnClickListener {
                    dialog.dismiss()
                    startActivity(Intent(ctx, JarvisChatActivity::class.java))
                }
            }
            // Avatar
            row.addView(TextView(ctx).apply {
                text = name.take(1).uppercase()
                textSize = 14f
                gravity = android.view.Gravity.CENTER
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                background = android.graphics.drawable.GradientDrawable().apply {
                    setShape(android.graphics.drawable.GradientDrawable.OVAL)
                    setColor(Color.parseColor(if (isLive) "#FF0066" else "#334455"))
                }
                layoutParams = LinearLayout.LayoutParams(40.dp, 40.dp)
            })
            // Info
            val info = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 12.dp }
            }
            info.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                addView(TextView(ctx).apply {
                    text = name; setTextColor(Color.WHITE)
                    textSize = 13f; typeface = Typeface.DEFAULT_BOLD
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = 8.dp }
                })
                addView(TextView(ctx).apply {
                    text = if (isLive) "🟢 LIVE" else "🔴 Offline"
                    textSize = 9f
                    setTextColor(if (isLive) Color.parseColor("#00FF88") else Color.GRAY)
                    typeface = Typeface.MONOSPACE
                })
            })
            info.addView(TextView(ctx).apply {
                text = lastMsg; setTextColor(Color.GRAY)
                textSize = 11f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            row.addView(info)
            root.addView(row)

            // Divider
            root.addView(android.view.View(ctx).apply {
                setBackgroundColor(Color.parseColor("#111820"))
                layoutParams = LinearLayout.LayoutParams(-1, 1).apply { setMargins(0, 2.dp, 0, 2.dp) }
            })
        }

        dialog.setContentView(root)
        dialog.show()
    }

    private fun showCompassTab() {
        val ctx = this
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#080C14"))
            setPadding(16.dp, 16.dp, 16.dp, 32.dp)
        }

        root.addView(TextView(ctx).apply {
            text = "🧭 EVENT COMPASS"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setPadding(0, 0, 0, 16.dp)
        })

        val events = listOf(
            Triple("10:00 AM", "Morning Quran Recitation",     "Online • 45 min • Islamic Center"),
            Triple("12:00 PM", "Global Network Sync",          "Online • 30 min • All Nodes"),
            Triple("03:00 PM", "Ludo Battle Tournament",       "Game Room • 90 min • Prize: 500 Coins"),
            Triple("05:30 PM", "Creator Masterclass",          "Live Stream • 60 min • Creator Center"),
            Triple("07:00 PM", "Audio Room: BDTech Talk",      "Audio • 120 min • Open Mic"),
            Triple("09:00 PM", "Network Security Audit",       "Private • 30 min • Admin Only"),
            Triple("09:30 PM", "Battle Royale Finals",         "Game Room • 60 min • Top 8 Players")
        )

        events.forEach { (time, title, desc) ->
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(8.dp, 10.dp, 8.dp, 10.dp)
            }
            // Time badge
            card.addView(TextView(ctx).apply {
                text = time
                textSize = 10f
                setTextColor(Color.parseColor("#00D4FF"))
                typeface = Typeface.MONOSPACE
                gravity = android.view.Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#0A1C2A"))
                    setStroke(1.dp, Color.parseColor("#00D4FF"))
                    cornerRadius = 6.dp.toFloat()
                }
                setPadding(8.dp, 6.dp, 8.dp, 6.dp)
                layoutParams = LinearLayout.LayoutParams(88.dp, -2)
            })
            // Details
            val details = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 12.dp }
            }
            details.addView(TextView(ctx).apply {
                text = title; setTextColor(Color.WHITE)
                textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            })
            details.addView(TextView(ctx).apply {
                text = desc; setTextColor(Color.GRAY)
                textSize = 10f; typeface = Typeface.MONOSPACE
            })
            card.addView(details)
            root.addView(card)

            root.addView(android.view.View(ctx).apply {
                setBackgroundColor(Color.parseColor("#111820"))
                layoutParams = LinearLayout.LayoutParams(-1, 1).apply { setMargins(0, 2.dp, 0, 2.dp) }
            })
        }

        val sv = android.widget.ScrollView(ctx).apply {
            addView(root)
        }
        dialog.setContentView(sv)
        dialog.show()
    }

    // ── Input Bar ─────────────────────────────────────────────────────────────
    private fun initInputBar() {
        binding.btnMic.setOnClickListener {
            Log.d(TAG, "Mic button clicked")
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPerms()
                return@setOnClickListener
            }
            if (!speechAvailable) { 
                toast("Speech recognition is not supported on this device.")
                return@setOnClickListener 
            }
            if (isListening) stopListening() else startListening()
        }
        binding.btnSend.setOnClickListener { sendMessage() }
        binding.etInput.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_SEND || id == EditorInfo.IME_ACTION_DONE) { sendMessage(); true } else false
        }
    }

    private fun sendMessage() {
        val text = binding.etInput.text?.toString()?.trim() ?: return
        if (text.isEmpty()) return
        binding.etInput.text?.clear()
        processInput(text)
    }

    private fun processInput(userText: String) {
        val lower = userText.lowercase().trim()
        chatFragment?.addMessage("You", userText, isUser = true)

        // Direct phone actions
        if (lower.startsWith("call ") || lower.startsWith("কল ")) {
            val num = lower.removePrefix("call ").removePrefix("কল ").trim()
            if (num.isNotEmpty()) {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")))
                chatFragment?.addMessage("JARVIS", "📞 Calling $num...", isUser = false)
                return
            }
        }
        if (lower.startsWith("google ") || lower.startsWith("search ")) {
            val q = lower.removePrefix("google ").removePrefix("search ").trim()
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(q)}")))
            chatFragment?.addMessage("JARVIS", "🔍 Searching: $q", isUser = false)
            return
        }
        when {
            lower.contains("wifi settings") -> startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            lower.contains("accessibility") -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            lower.contains("bluetooth") -> startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }

        // AI processing
        val thinking = chatFragment?.showThinking()
        binding.btnSend.isEnabled = false
        lifecycleScope.launch {
            val response = JarvisEngine.processCommand(userText, this@MainActivity)
            runOnUiThread {
                chatFragment?.removeThinking(thinking)
                binding.btnSend.isEnabled = true
                chatFragment?.addMessage("JARVIS", response, isUser = false)
                val clean = response.replace(Regex("\\*+|`|#|~|\\[.*?]|•"), "")
                    .replace(Regex("https?://\\S+"), "").replace(Regex("\\s+"), " ").take(200).trim()
                if (clean.isNotBlank()) speak(clean)
            }
        }
    }

    // ── Speech ────────────────────────────────────────────────────────────────
    // Public so JarvisPanelFragment header mic shortcut can trigger it
    fun startVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPerms(); return
        }
        if (!speechAvailable) { toast("Speech recognition not supported on this device."); return }
        if (isListening) stopListening() else startListening()
    }

    private fun startListening() {
        try {
            // Always destroy old instance first to avoid ERROR_RECOGNIZER_BUSY
            speechRecognizer?.destroy()
            speechRecognizer = null
            Handler(Looper.getMainLooper()).postDelayed({
                if (!speechAvailable) return@postDelayed
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer?.setRecognitionListener(buildRecognitionListener())
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                }
                speechRecognizer?.startListening(intent)
            }, 150) // small delay ensures old instance is fully released
        } catch (e: Exception) {
            Log.e(TAG, "Error starting listener: ${e.message}")
            isListening = false
            toast("Microphone error — try again")
        }
    }

    private fun buildRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(p: Bundle?) {
            Log.d(TAG, "Speech ready")
            isListening = true
            runOnUiThread {
                binding.btnMic.setImageResource(R.drawable.ic_mic_active)
                binding.btnMic.scaleX = 1f; binding.btnMic.scaleY = 1f
                toast("🎙️ Listening...")
            }
        }
        override fun onResults(r: Bundle?) {
            isListening = false
            runOnUiThread { binding.btnMic.setImageResource(R.drawable.ic_mic); binding.btnMic.scaleX = 1f; binding.btnMic.scaleY = 1f }
            val spoken = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
            Log.d(TAG, "Speech results: $spoken")
            if (!spoken.isNullOrEmpty()) runOnUiThread { processInput(spoken) }
        }
        override fun onError(e: Int) {
            isListening = false
            runOnUiThread { binding.btnMic.setImageResource(R.drawable.ic_mic); binding.btnMic.scaleX = 1f; binding.btnMic.scaleY = 1f }
            when (e) {
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    // Busy — destroy and retry once after a short delay
                    Log.w(TAG, "Recognizer busy, retrying...")
                    speechRecognizer?.destroy(); speechRecognizer = null
                    Handler(Looper.getMainLooper()).postDelayed({ startListening() }, 600)
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // Silent fail — user just didn't say anything, no toast needed
                    Log.d(TAG, "No speech input (error $e)")
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    Log.e(TAG, "Mic permission missing")
                    toast("Microphone permission required"); requestPerms()
                }
                SpeechRecognizer.ERROR_AUDIO -> {
                    Log.e(TAG, "Audio recording error")
                    toast("Audio error — check mic permission")
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    Log.e(TAG, "Network error for speech ($e)")
                    toast("Network error — using offline mode")
                }
                else -> Log.w(TAG, "Speech error code: $e")
            }
        }
        override fun onPartialResults(b: Bundle?) {
            val p = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (!p.isNullOrEmpty()) runOnUiThread { binding.etInput.setText(p[0]) }
        }
        override fun onBeginningOfSpeech() { Log.d(TAG, "Speech beginning") }
        override fun onEndOfSpeech() {
            Log.d(TAG, "Speech end")
            isListening = false
            runOnUiThread { binding.btnMic.setImageResource(R.drawable.ic_mic); binding.btnMic.scaleX = 1f; binding.btnMic.scaleY = 1f }
        }
        override fun onRmsChanged(v: Float) {
            if (isListening) {
                val s = 1f + v.coerceIn(0f, 10f) / 30f
                runOnUiThread { binding.btnMic.scaleX = s; binding.btnMic.scaleY = s }
            }
        }
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEvent(t: Int, p: Bundle?) {}
    }

    private fun stopListening() {
        isListening = false
        try { speechRecognizer?.stopListening() } catch (_: Exception) {}
        binding.btnMic.setImageResource(R.drawable.ic_mic)
        binding.btnMic.scaleX = 1f; binding.btnMic.scaleY = 1f
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        try { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "j${System.currentTimeMillis()}") }
        catch (e: Exception) { ttsReady = false; tts = TextToSpeech(this, this) }
    }

    // ── Clock ─────────────────────────────────────────────────────────────────
    private fun startClock() {
        val h = Handler(Looper.getMainLooper())
        h.post(object : Runnable {
            override fun run() {
                h.postDelayed(this, 30000)
            }
        })
    }

    // ── Overlay ───────────────────────────────────────────────────────────────
    fun toggleOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("⚡ Overlay Permission")
                .setMessage("JARVIS সব app-এর উপরে float করতে permission দিন।")
                .setPositiveButton("Settings") { _, _ ->
                    startActivityForResult(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")), OVERLAY_PERMISSION_CODE)
                }.setNegativeButton("Cancel", null).show()
            return
        }
        if (JarvisOverlayService.isRunning) stopOverlay() else startOverlay()
    }

    private fun startOverlay() {
        val i = Intent(this, JarvisOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        toast("⚡ JARVIS Overlay ON!")
    }

    private fun stopOverlay() {
        stopService(Intent(this, JarvisOverlayService::class.java))
        toast("Overlay OFF")
    }

    // ── Settings ──────────────────────────────────────────────────────────────
    fun showSettings() {
        AlertDialog.Builder(this)
            .setTitle("JARVIS Settings")
            .setItems(arrayOf("Switch/Add Account", "Clear Memory", "WiFi Auditor", "Logout", "Accessibility")) { _, i ->
                when(i) {
                    0 -> showAccountSwitcher()
                    1 -> { JarvisEngine.clearMemory(this); chatFragment?.clearChat() }
                    2 -> go(JarvisWifiActivity::class.java)
                    3 -> { JarvisAccount.logout(this); finish(); startActivity(Intent(this, JarvisAccountActivity::class.java)) }
                    4 -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }.show()
    }

    private fun showAccountSwitcher() {
        val accounts = JarvisAccount.getAllAccounts(this)
        val items = accounts.toMutableList().apply { add("+ Add New Account") }.toTypedArray()
        
        AlertDialog.Builder(this)
            .setTitle("Switch Account")
            .setItems(items) { _, i ->
                if (i == accounts.size) {
                    startActivity(Intent(this, JarvisAccountActivity::class.java))
                    finish()
                } else {
                    JarvisAccount.switchAccount(this, accounts[i])
                    recreate()
                }
            }.show()
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private fun <T> go(cls: Class<T>) = startActivity(Intent(this, cls))
    fun socialPower(p: String) = startActivity(Intent(this, SocialMediaPowerActivity::class.java).putExtra("platform", p))
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ── Permissions ───────────────────────────────────────────────────────────
    private fun requestPerms() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.RECORD_AUDIO)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.CAMERA)
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), PERMISSION_CODE)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == OVERLAY_PERMISSION_CODE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this))
            startOverlay()
    }

    override fun onResume() { super.onResume() }
    override fun onPause() { super.onPause(); if (isListening) stopListening() }
    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer?.destroy()
        if (::tts.isInitialized) tts.shutdown()
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()
}
