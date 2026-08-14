package com.jatamata.jarvis

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.*
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.*
import android.view.animation.LinearInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.math.*

class IronManHUDActivity : AppCompatActivity() {

    private lateinit var hudCanvas: HUDView
    private val handler = Handler(Looper.getMainLooper())
    private var scanAngle = 0f
    private var pulseAlpha = 255
    private var pulseDir = -4

    // Mic / speech
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private lateinit var btnMic: TextView
    private lateinit var tvResp: TextView
    private lateinit var etHud: android.widget.EditText

    companion object {
        private const val MIC_PERM_CODE = 201
        private const val TAG = "HUD_MIC"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Fullscreen immersive
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )
        window.navigationBarColor = Color.BLACK
        window.statusBarColor     = Color.BLACK

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        hudCanvas = HUDView(this)
        root.addView(hudCanvas, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT))

        // CLOSE button
        val closeBtn = TextView(this).apply {
            text = "✕ EXIT HUD"
            textSize = 12f
            setTextColor(Color.parseColor("#FF4466"))
            typeface = Typeface.MONOSPACE
            setPadding(20, 10, 20, 10)
            setBackgroundColor(Color.parseColor("#33000000"))
            setOnClickListener { finish() }
        }
        root.addView(closeBtn, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.END
            setMargins(0, 40, 20, 0)
        })

        // JARVIS input row — mic + text + send
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 8, 16, 8)
            setBackgroundColor(Color.parseColor("#CC000D1A"))
        }

        // Mic button
        btnMic = TextView(this).apply {
            text = "🎙️"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(10, 8, 10, 8)
            setOnClickListener { toggleMic() }
        }

        etHud = android.widget.EditText(this).apply {
            hint = "Ask JARVIS..."
            setHintTextColor(Color.parseColor("#334455"))
            setTextColor(Color.parseColor("#00D4FF"))
            background = null
            typeface = Typeface.MONOSPACE
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnAsk = TextView(this).apply {
            text = "⚡ASK"
            textSize = 12f
            setTextColor(Color.parseColor("#00FF88"))
            typeface = Typeface.MONOSPACE
            setPadding(12, 8, 12, 8)
        }

        inputRow.addView(btnMic)
        inputRow.addView(etHud)
        inputRow.addView(btnAsk)

        root.addView(inputRow, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM
            setMargins(0, 0, 0, 0)
        })

        // Response text
        tvResp = TextView(this).apply {
            text = "JARVIS HUD ONLINE — Tap 🎙️ to speak or ⚡ASK to type"
            textSize = 11f
            setTextColor(Color.parseColor("#00FF88"))
            typeface = Typeface.MONOSPACE
            setPadding(20, 6, 20, 6)
            maxLines = 3
        }
        root.addView(tvResp, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM
            setMargins(0, 0, 0, 56)
        })

        btnAsk.setOnClickListener {
            val q = etHud.text.toString().trim()
            if (q.isEmpty()) return@setOnClickListener
            etHud.text.clear()
            queryJarvis(q)
        }

        setContentView(root)

        // Animation loop
        handler.post(animLoop)
    }

    private val animLoop = object : Runnable {
        override fun run() {
            scanAngle = (scanAngle + 2f) % 360f
            pulseAlpha += pulseDir
            if (pulseAlpha <= 80 || pulseAlpha >= 255) pulseDir = -pulseDir
            pulseAlpha = pulseAlpha.coerceIn(80, 255)
            hudCanvas.update(scanAngle, pulseAlpha, getBattery(), getMemInfo())
            handler.postDelayed(this, 50)
        }
    }

    private fun getBattery(): Int {
        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun getMemInfo(): Pair<Long, Long> {
        val rt = Runtime.getRuntime()
        val used  = (rt.totalMemory() - rt.freeMemory()) / 1048576L
        val total = rt.totalMemory() / 1048576L
        return used to total
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}

// ── Custom HUD Canvas View ────────────────────────────────────────────────────
class HUDView(ctx: android.content.Context) : View(ctx) {

    private var scanAngle = 0f
    private var pulseAlpha = 255
    private var battery = 100
    private var memUsed = 0L
    private var memTotal = 256L

    private val cyan    = Color.parseColor("#00D4FF")
    private val green   = Color.parseColor("#00FF88")
    private val gold    = Color.parseColor("#FFB800")
    private val red     = Color.parseColor("#FF2244")
    private val dimCyan = Color.parseColor("#1A3A5A")

    private val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cyan; strokeWidth = 1.5f; style = Paint.Style.STROKE
    }
    private val paintArc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cyan; strokeWidth = 2f; style = Paint.Style.STROKE
    }
    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = green; textSize = 28f; typeface = Typeface.MONOSPACE
    }
    private val paintSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cyan; textSize = 20f; typeface = Typeface.MONOSPACE
    }
    private val paintDim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dimCyan; strokeWidth = 1f; style = Paint.Style.STROKE
    }
    private val paintScan = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f
    }
    private val paintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun update(angle: Float, alpha: Int, bat: Int, mem: Pair<Long, Long>) {
        scanAngle = angle; pulseAlpha = alpha
        battery = bat; memUsed = mem.first; memTotal = mem.second
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f

        canvas.drawColor(Color.BLACK)

        // ── Grid lines ────────────────────────────────────────────────────
        paintDim.color = Color.parseColor("#0A1A2A")
        val gridStep = 60f
        var x = 0f
        while (x <= w) { canvas.drawLine(x, 0f, x, h, paintDim); x += gridStep }
        var y = 0f
        while (y <= h) { canvas.drawLine(0f, y, w, y, paintDim); y += gridStep }

        // ── Corner brackets ───────────────────────────────────────────────
        val bLen = 40f; val bOff = 20f
        paintLine.color = cyan; paintLine.strokeWidth = 2f
        // TL
        canvas.drawLine(bOff, bOff, bOff + bLen, bOff, paintLine)
        canvas.drawLine(bOff, bOff, bOff, bOff + bLen, paintLine)
        // TR
        canvas.drawLine(w - bOff, bOff, w - bOff - bLen, bOff, paintLine)
        canvas.drawLine(w - bOff, bOff, w - bOff, bOff + bLen, paintLine)
        // BL
        canvas.drawLine(bOff, h - bOff, bOff + bLen, h - bOff, paintLine)
        canvas.drawLine(bOff, h - bOff, bOff, h - bOff - bLen, paintLine)
        // BR
        canvas.drawLine(w - bOff, h - bOff, w - bOff - bLen, h - bOff, paintLine)
        canvas.drawLine(w - bOff, h - bOff, w - bOff, h - bOff - bLen, paintLine)

        // ── Outer rings ───────────────────────────────────────────────────
        val r1 = minOf(cx, cy) * 0.82f
        val r2 = minOf(cx, cy) * 0.72f
        val r3 = minOf(cx, cy) * 0.55f

        paintArc.color = Color.argb(60, 0, 212, 255); paintArc.strokeWidth = 1f
        canvas.drawCircle(cx, cy, r1, paintArc)
        paintArc.color = Color.argb(80, 0, 255, 136); paintArc.strokeWidth = 1.5f
        canvas.drawCircle(cx, cy, r2, paintArc)

        // Scan sweep
        val sweepShader = SweepGradient(cx, cy,
            intArrayOf(Color.TRANSPARENT, Color.argb(180, 0, 212, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.15f, 0.3f))
        paintScan.shader = sweepShader
        paintScan.strokeWidth = r3 * 0.6f
        paintScan.alpha = 100
        val matrix = Matrix()
        matrix.setRotate(scanAngle, cx, cy)
        sweepShader.setLocalMatrix(matrix)
        canvas.drawCircle(cx, cy, r3 * 0.7f, paintScan)
        paintScan.shader = null

        // Tick marks on outer ring
        paintLine.color = Color.argb(120, 0, 212, 255); paintLine.strokeWidth = 1f
        for (i in 0 until 72) {
            val a = Math.toRadians(i * 5.0)
            val len = if (i % 9 == 0) 16f else if (i % 3 == 0) 8f else 4f
            val x1 = cx + (r1 - len) * cos(a).toFloat()
            val y1 = cy + (r1 - len) * sin(a).toFloat()
            val x2 = cx + r1 * cos(a).toFloat()
            val y2 = cy + r1 * sin(a).toFloat()
            canvas.drawLine(x1, y1, x2, y2, paintLine)
        }

        // ── Arc reactor center ────────────────────────────────────────────
        val rcx = cx; val rcy = cy
        val rr = 55f

        // Glow
        paintFill.color = Color.argb(pulseAlpha / 6, 0, 212, 255)
        canvas.drawCircle(rcx, rcy, rr * 2.2f, paintFill)
        paintFill.color = Color.argb(pulseAlpha / 3, 0, 212, 255)
        canvas.drawCircle(rcx, rcy, rr * 1.4f, paintFill)

        // Ring
        paintArc.color = Color.argb(pulseAlpha, 0, 212, 255); paintArc.strokeWidth = 3f
        canvas.drawCircle(rcx, rcy, rr, paintArc)
        paintArc.color = cyan; paintArc.strokeWidth = 1.5f
        canvas.drawCircle(rcx, rcy, rr * 0.75f, paintArc)

        // Triangle inside arc reactor
        val tri = Path()
        for (i in 0..2) {
            val a = Math.toRadians(i * 120.0 - 90)
            val px = rcx + rr * 0.5f * cos(a).toFloat()
            val py = rcy + rr * 0.5f * sin(a).toFloat()
            if (i == 0) tri.moveTo(px, py) else tri.lineTo(px, py)
        }
        tri.close()
        paintArc.color = Color.argb(pulseAlpha, 0, 212, 255); paintArc.strokeWidth = 2f
        canvas.drawPath(tri, paintArc)

        // Center dot
        paintFill.color = Color.argb(pulseAlpha, 0, 212, 255)
        canvas.drawCircle(rcx, rcy, 8f, paintFill)

        // ── Cross-hairs ───────────────────────────────────────────────────
        paintLine.color = Color.argb(60, 0, 212, 255); paintLine.strokeWidth = 1f
        canvas.drawLine(cx, 0f, cx, cy - rr - 10f, paintLine)
        canvas.drawLine(cx, cy + rr + 10f, cx, h, paintLine)
        canvas.drawLine(0f, cy, cx - rr - 10f, cy, paintLine)
        canvas.drawLine(cx + rr + 10f, cy, w, cy, paintLine)

        // ── Stats panels ──────────────────────────────────────────────────
        val now = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val device = android.os.Build.MODEL
        val sdk    = android.os.Build.VERSION.SDK_INT
        val batColor = when {
            battery > 50 -> green
            battery > 20 -> gold
            else         -> red
        }
        val memPct = if (memTotal > 0) (memUsed * 100 / memTotal).toInt() else 0

        // Top-left panel
        paintSmall.color = cyan; paintSmall.textSize = 18f
        drawHUDText(canvas, "J.A.R.V.I.S v5.0", bOff + 10f, bOff + 80f)
        paintSmall.color = green; paintSmall.textSize = 16f
        drawHUDText(canvas, "STATUS: ONLINE", bOff + 10f, bOff + 105f)
        drawHUDText(canvas, "TIME: $now", bOff + 10f, bOff + 128f)
        drawHUDText(canvas, "DEVICE: $device", bOff + 10f, bOff + 151f)
        drawHUDText(canvas, "ANDROID SDK: $sdk", bOff + 10f, bOff + 174f)

        // Top-right panel
        paintSmall.color = cyan; paintSmall.textSize = 18f
        drawHUDTextRight(canvas, "IRON MAN HUD", w - bOff - 10f, bOff + 80f)
        paintSmall.color = batColor; paintSmall.textSize = 16f
        drawHUDTextRight(canvas, "BATTERY: $battery%", w - bOff - 10f, bOff + 105f)
        paintSmall.color = green
        drawHUDTextRight(canvas, "RAM: ${memUsed}MB/${memTotal}MB", w - bOff - 10f, bOff + 128f)
        drawHUDTextRight(canvas, "RAM LOAD: $memPct%", w - bOff - 10f, bOff + 151f)
        drawHUDTextRight(canvas, "AI: POLLINATIONS", w - bOff - 10f, bOff + 174f)

        // Bottom-left
        paintSmall.color = Color.argb(160, 0, 212, 255); paintSmall.textSize = 15f
        drawHUDText(canvas, "SCAN: ${scanAngle.toInt()}°", bOff + 10f, h - bOff - 100f)
        drawHUDText(canvas, "JATA MATA", bOff + 10f, h - bOff - 78f)

        // Bottom-right
        drawHUDTextRight(canvas, "REPULSOR: READY", w - bOff - 10f, h - bOff - 100f)
        drawHUDTextRight(canvas, "WEAPONS: STANDBY", w - bOff - 10f, h - bOff - 78f)

        // ── Battery arc bar ───────────────────────────────────────────────
        val barRect = RectF(cx - r2 * 0.9f, cy + r2 * 0.75f,
                            cx + r2 * 0.9f, cy + r2 * 0.75f + 12f)
        paintFill.color = Color.parseColor("#0A1A2A")
        canvas.drawRoundRect(barRect, 6f, 6f, paintFill)
        val fillRect = RectF(barRect.left, barRect.top,
            barRect.left + barRect.width() * battery / 100f, barRect.bottom)
        paintFill.color = batColor
        canvas.drawRoundRect(fillRect, 6f, 6f, paintFill)
        paintSmall.color = Color.WHITE; paintSmall.textSize = 14f; paintSmall.textAlign = Paint.Align.CENTER
        canvas.drawText("POWER $battery%", cx, barRect.bottom + 20f, paintSmall)
        paintSmall.textAlign = Paint.Align.LEFT
    }

    private fun drawHUDText(c: Canvas, text: String, x: Float, y: Float) {
        paintSmall.textAlign = Paint.Align.LEFT
        c.drawText(text, x, y, paintSmall)
    }

    private fun drawHUDTextRight(c: Canvas, text: String, x: Float, y: Float) {
        paintSmall.textAlign = Paint.Align.RIGHT
        c.drawText(text, x, y, paintSmall)
        paintSmall.textAlign = Paint.Align.LEFT
    }
}
