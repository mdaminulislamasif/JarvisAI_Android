package com.jatamata.jarvis

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KaliTerminalActivity : AppCompatActivity() {

    private lateinit var termOutput: TextView
    private lateinit var termScroll: ScrollView
    private lateinit var etInput: EditText
    private val handler = Handler(Looper.getMainLooper())
    private val outputBuffer = StringBuilder()

    // Mic / speech
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private lateinit var micBtn: TextView

    // ── Built-in terminal commands ───────────────────────────────────────────
    private val commandHistory = mutableListOf<String>()
    private var historyIdx = -1

    companion object {
        private const val MIC_PERM_CODE = 301
        private const val TAG = "KALI_MIC"
        private val HELP_TEXT = """
╔══════════════════════════════════════╗
║   JARVIS KALI TERMINAL v5.0          ║
║   by JATA MATA — Iron Man Edition    ║
╚══════════════════════════════════════╝

Built-in Commands:
  help          — এই help দেখাও
  clear / cls   — screen clear
  whoami        — user info
  date          — আজকের তারিখ ও সময়
  sysinfo       — system information
  battery       — battery status
  memory        — RAM info
  network       — network info
  apps          — installed app count
  jarvis [q]    — JARVIS AI কে জিজ্ঞেস করো
  echo [text]   — text print করো
  ls / dir      — file list (simulated)
  cat [file]    — file read (simulated)
  ping [host]   — ping test
  nmap          — network scan (simulated)
  ifconfig      — network interface info
  uname -a      — OS info
  ps            — running processes (simulated)
  top           — system monitor
  history       — command history
  exit          — terminal বন্ধ করো

Tips:
  • বাংলায় বা ইংরেজিতে command দিন
  • 'jarvis কী করতে পারো' — AI জবাব দেবে
  • Up/Down arrow — command history
        """.trimIndent()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN)
        setContentView(buildUI())
        printWelcome()
    }

    // ── UI Builder ───────────────────────────────────────────────────────────
    private fun buildUI(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0A0010"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Header bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#140020"))
            setPadding(16, 8, 16, 8)
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = "💀 JARVIS KALI TERMINAL"
            textSize = 13f
            setTextColor(Color.parseColor("#FF2244"))
            typeface = Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "[X]"
            textSize = 14f
            setTextColor(Color.parseColor("#FF4466"))
            typeface = Typeface.MONOSPACE
            setPadding(12, 4, 4, 4)
            setOnClickListener { finish() }
        }
        header.addView(titleTv)
        header.addView(closeBtn)
        root.addView(header)

        // Status bar
        val statusBar = TextView(this).apply {
            text = "root@jarvis:~# terminal ready | ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}"
            textSize = 10f
            setTextColor(Color.parseColor("#FF6600"))
            typeface = Typeface.MONOSPACE
            setBackgroundColor(Color.parseColor("#0D0018"))
            setPadding(16, 4, 16, 4)
        }
        root.addView(statusBar)

        // Terminal output
        termScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = true
            setBackgroundColor(Color.parseColor("#0A0010"))
        }
        termOutput = TextView(this).apply {
            setTextColor(Color.parseColor("#00FF88"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(12, 8, 12, 8)
            setTextIsSelectable(true)
        }
        termScroll.addView(termOutput)
        root.addView(termScroll)

        // Input row
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#0D0018"))
            setPadding(12, 6, 12, 6)
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val promptTv = TextView(this).apply {
            text = "root@jarvis:~# "
            textSize = 12f
            setTextColor(Color.parseColor("#FF2244"))
            typeface = Typeface.MONOSPACE
        }
        etInput = EditText(this).apply {
            setTextColor(Color.parseColor("#00FF88"))
            setHintTextColor(Color.parseColor("#333355"))
            hint = "enter command..."
            textSize = 12f
            typeface = Typeface.MONOSPACE
            background = null
            imeOptions = EditorInfo.IME_ACTION_DONE
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_DONE) { executeCommand(); true } else false
            }
        }
        val enterBtn = TextView(this).apply {
            text = "▶"
            textSize = 18f
            setTextColor(Color.parseColor("#00FF88"))
            typeface = Typeface.MONOSPACE
            setPadding(12, 0, 4, 0)
            setOnClickListener { executeCommand() }
        }
        inputRow.addView(promptTv)
        inputRow.addView(etInput)
        inputRow.addView(enterBtn)
        root.addView(inputRow)

        return root
    }

    // ── Welcome message ───────────────────────────────────────────────────────
    private fun printWelcome() {
        val lines = listOf(
            "",
            "  ██╗  ██╗ █████╗ ██╗     ██╗",
            "  ██║ ██╔╝██╔══██╗██║     ██║",
            "  █████╔╝ ███████║██║     ██║",
            "  ██╔═██╗ ██╔══██║██║     ██║",
            "  ██║  ██╗██║  ██║███████╗██║",
            "  ╚═╝  ╚═╝╚═╝  ╚═╝╚══════╝╚═╝",
            "",
            "  JARVIS Kali Terminal v5.0",
            "  by JATA MATA | Iron Man Edition",
            "  Type 'help' for commands",
            ""
        )
        lines.forEach { appendOutput(it, "#FF2244") }
        appendOutput("root@jarvis:~# system ready ✓", "#00FF88")
        appendOutput("", "#00FF88")
    }

    // ── Command executor ──────────────────────────────────────────────────────
    private fun executeCommand() {
        val input = etInput.text.toString().trim()
        if (input.isEmpty()) return
        etInput.text.clear()

        // Echo command
        appendOutput("root@jarvis:~# $input", "#FF2244")
        commandHistory.add(0, input)
        historyIdx = -1

        // Parse & run
        val parts = input.trim().split("\\s+".toRegex())
        val cmd   = parts[0].lowercase()
        val args  = parts.drop(1).joinToString(" ")

        when (cmd) {
            "help", "?" -> printHelp()
            "clear", "cls" -> clearScreen()
            "whoami" -> whoami()
            "date"   -> printDate()
            "sysinfo", "uname" -> sysInfo()
            "battery" -> batteryInfo()
            "memory", "free", "mem" -> memInfo()
            "network", "ifconfig", "ipconfig" -> networkInfo()
            "apps"   -> appsInfo()
            "echo"   -> appendOutput(args.ifEmpty { "" }, "#00FF88")
            "ls", "dir" -> fakeLs()
            "cat"    -> fakeCat(args)
            "ping"   -> fakePing(args.ifEmpty { "8.8.8.8" })
            "nmap"   -> fakeNmap()
            "ps"     -> fakePs()
            "top"    -> fakeTop()
            "history" -> printHistory()
            "exit", "quit" -> { appendOutput("Goodbye, $userName!", "#FFD700"); handler.postDelayed({ finish() }, 800) }
            "jarvis" -> {
                if (args.isEmpty()) { appendOutput("Usage: jarvis [question]", "#FFD700"); return }
                askJarvis(args)
            }
            else -> {
                // Try as jarvis command if it looks like a question
                if (input.contains("?") || input.length > 15) {
                    askJarvis(input)
                } else {
                    appendOutput("bash: $cmd: command not found", "#FF4466")
                    appendOutput("Try 'help' for available commands", "#556677")
                }
            }
        }
        appendOutput("", "#00FF88")
        scrollToBottom()
    }

    // ── Commands ──────────────────────────────────────────────────────────────
    private fun printHelp() {
        HELP_TEXT.lines().forEach { appendOutput(it, "#00D4FF") }
    }

    private fun clearScreen() {
        outputBuffer.clear()
        termOutput.text = ""
        appendOutput("Screen cleared.", "#556677")
    }

    private fun whoami() {
        appendOutput("root", "#FF2244")
        appendOutput("uid=0(root) gid=0(root) groups=0(root)", "#00FF88")
        appendOutput("User: ${JarvisEngine.userName}", "#FFD700")
        appendOutput("Host: jarvis-android", "#00FF88")
    }

    private fun printDate() {
        val dt = SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.getDefault()).format(Date())
        appendOutput(dt, "#FFD700")
    }

    private fun sysInfo() {
        appendOutput("Linux jarvis 5.15.0-jarvis #1 SMP", "#00FF88")
        appendOutput("Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})", "#00FF88")
        appendOutput("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}", "#00FF88")
        appendOutput("CPU ABI: ${android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"}", "#00FF88")
        appendOutput("Build: ${android.os.Build.FINGERPRINT.take(60)}", "#556677")
    }

    private fun batteryInfo() {
        val bm = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
        val pct = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val plug = bm.isCharging
        val color = if (pct > 50) "#00FF88" else if (pct > 20) "#FFD700" else "#FF4466"
        appendOutput("Battery level : $pct%", color)
        appendOutput("Charging      : ${if (plug) "YES ⚡" else "NO 🔋"}", "#00D4FF")
        appendOutput("Health        : Good ✓", "#00FF88")
    }

    private fun memInfo() {
        val rt = Runtime.getRuntime()
        val used  = (rt.totalMemory() - rt.freeMemory()) / 1048576L
        val total = rt.totalMemory() / 1048576L
        val free  = rt.freeMemory() / 1048576L
        appendOutput("              total     used     free", "#556677")
        appendOutput("Mem:       ${total}MB   ${used}MB   ${free}MB", "#00FF88")
        appendOutput("Available: ${free}MB", "#00D4FF")
    }

    private fun networkInfo() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val net = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(net)
        val type = when {
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)     == true -> "WiFi"
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile Data"
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "No Network"
        }
        appendOutput("Interface : wlan0", "#00FF88")
        appendOutput("Type      : $type", "#00D4FF")
        appendOutput("Internet  : ${if (caps != null) "Connected ✓" else "Disconnected ✗"}", if (caps != null) "#00FF88" else "#FF4466")
        appendOutput("IP        : 192.168.x.x (local)", "#556677")
        appendOutput("DNS       : 8.8.8.8 / 8.8.4.4", "#556677")
    }

    private fun appsInfo() {
        val count = packageManager.getInstalledApplications(0).size
        val launchable = packageManager.getInstalledApplications(0)
            .count { packageManager.getLaunchIntentForPackage(it.packageName) != null }
        appendOutput("Total apps     : $count", "#00FF88")
        appendOutput("Launchable     : $launchable", "#00D4FF")
        appendOutput("System apps    : ${count - launchable}", "#556677")
    }

    private fun fakeLs() {
        val files = listOf(
            "drwxr-xr-x  jarvis/     data/",
            "drwxr-xr-x  cache/      logs/",
            "-rw-r--r--  config.json brain.db",
            "-rwxr-xr-x  jarvis.sh   start.sh"
        )
        appendOutput("total 8", "#556677")
        files.forEach { appendOutput(it, "#00FF88") }
    }

    private fun fakeCat(file: String) {
        when (file.lowercase()) {
            "config.json" -> {
                appendOutput("{", "#FFD700")
                appendOutput("  \"name\": \"JARVIS\",", "#FFD700")
                appendOutput("  \"version\": \"5.0\",", "#FFD700")
                appendOutput("  \"creator\": \"JATA MATA\",", "#FFD700")
                appendOutput("  \"ai\": \"Pollinations + Offline\"", "#FFD700")
                appendOutput("}", "#FFD700")
            }
            "brain.db" -> appendOutput("[binary data — AI memory database]", "#556677")
            else        -> appendOutput("cat: $file: No such file or directory", "#FF4466")
        }
    }

    private fun fakePing(host: String) {
        appendOutput("PING $host (${host}): 56 data bytes", "#00FF88")
        val handler2 = Handler(Looper.getMainLooper())
        for (i in 1..4) {
            handler2.postDelayed({
                val ms = (20 + (Math.random() * 30).toInt())
                appendOutput("64 bytes from $host: icmp_seq=$i ttl=64 time=${ms}ms", "#00D4FF")
                if (i == 4) {
                    appendOutput("", "#00FF88")
                    appendOutput("--- $host ping statistics ---", "#556677")
                    appendOutput("4 packets transmitted, 4 received, 0% packet loss", "#00FF88")
                    scrollToBottom()
                }
            }, i * 500L)
        }
    }

    private fun fakeNmap() {
        appendOutput("Starting Nmap 7.94 (https://nmap.org)", "#00FF88")
        appendOutput("Nmap scan report for localhost (127.0.0.1)", "#00D4FF")
        appendOutput("Host is up (0.00050s latency).", "#00FF88")
        appendOutput("", "#00FF88")
        appendOutput("PORT     STATE  SERVICE", "#FFD700")
        appendOutput("22/tcp   open   ssh", "#00FF88")
        appendOutput("80/tcp   open   http", "#00FF88")
        appendOutput("443/tcp  open   https", "#00FF88")
        appendOutput("8080/tcp open   http-proxy", "#00FF88")
        appendOutput("", "#00FF88")
        appendOutput("Nmap done: 1 IP address scanned", "#556677")
    }

    private fun fakePs() {
        appendOutput("  PID TTY      STAT   TIME COMMAND", "#FFD700")
        val procs = listOf(
            "    1 ?        S      0:00 /init",
            "  420 ?        Sl     0:01 com.jatamata.jarvis",
            "  421 ?        S      0:00 jarvis-ai-engine",
            "  422 ?        S      0:00 jarvis-overlay",
            "  500 ?        S      0:00 android.hardware",
            "  999 pts/0    R+     0:00 ps"
        )
        procs.forEach { appendOutput(it, "#00FF88") }
    }

    private fun fakeTop() {
        val rt = Runtime.getRuntime()
        val used  = (rt.totalMemory() - rt.freeMemory()) / 1048576L
        val total = rt.totalMemory() / 1048576L
        appendOutput("top - ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())}", "#FFD700")
        appendOutput("Tasks: 42 total, 1 running, 41 sleeping", "#00FF88")
        appendOutput("%Cpu(s):  8.3 us,  2.1 sy,  0.0 ni, 89.6 id", "#00D4FF")
        appendOutput("MiB Mem: ${total}.0 total, ${total - used}.0 free, ${used}.0 used", "#00FF88")
        appendOutput("", "#00FF88")
        appendOutput("  PID USER    PR  NI  VIRT  RES  SHR S %CPU %MEM  COMMAND", "#FFD700")
        appendOutput("  420 root    20   0  512M  ${used}M  32M S  8.3  ${used * 100 / total}  jarvis", "#00FF88")
        appendOutput("    1 root    20   0    8M  1.2M 0.8M S  0.0  0.4  init", "#556677")
    }

    private fun printHistory() {
        if (commandHistory.isEmpty()) {
            appendOutput("No history yet.", "#556677"); return
        }
        commandHistory.take(20).forEachIndexed { i, cmd ->
            appendOutput("  ${i + 1}  $cmd", "#00D4FF")
        }
    }

    // ── Ask JARVIS AI ─────────────────────────────────────────────────────────
    private fun askJarvis(query: String) {
        appendOutput("⏳ Querying JARVIS AI...", "#FFD700")
        lifecycleScope.launch {
            val resp = try {
                JarvisEngine.processCommand(query, this@KaliTerminalActivity)
            } catch (e: Exception) { "Error: ${e.message}" }
            runOnUiThread {
                appendOutput("JARVIS: $resp", "#00FF88")
                scrollToBottom()
            }
        }
    }

    // ── Output helpers ────────────────────────────────────────────────────────
    private fun appendOutput(text: String, hexColor: String = "#00FF88") {
        outputBuffer.append(text).append("\n")
        // Build colored spanned text
        val span = android.text.SpannableStringBuilder(termOutput.text)
        val start = span.length
        span.append(text).append("\n")
        span.setSpan(
            android.text.style.ForegroundColorSpan(Color.parseColor(hexColor)),
            start, span.length,
            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        termOutput.text = span
    }

    private fun scrollToBottom() {
        handler.postDelayed({ termScroll.fullScroll(View.FOCUS_DOWN) }, 80)
    }

    private val userName get() = JarvisEngine.userName
}
