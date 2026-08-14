package com.jatamata.jarvis

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class WebBrowserActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlBar: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var tvTitle: TextView
    private lateinit var btnBack: TextView
    private lateinit var btnForward: TextView
    private lateinit var btnRefresh: TextView
    private lateinit var btnHome: TextView
    private lateinit var btnYT: TextView
    private lateinit var btnFullscreen: TextView
    private var isFullscreen = false

    private val Int.dp get() = (this * resources.displayMetrics.density + 0.5f).toInt()

    // Quick bookmark shortcuts
    private val quickLinks = listOf(
        "▶ YouTube"   to "https://m.youtube.com",
        "🔍 Google"   to "https://www.google.com",
        "📘 Facebook" to "https://m.facebook.com",
        "🎵 TikTok"   to "https://www.tiktok.com",
        "📸 Instagram"to "https://www.instagram.com",
        "🤖 JARVIS AI"to "https://pollinations.ai"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Full immersive — hide status bar
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
        window.statusBarColor  = Color.parseColor("#050A14")
        window.navigationBarColor = Color.parseColor("#050A14")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#050A14"))
        }

        // ── Top toolbar ──────────────────────────────────────────────────────
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#080E1C"))
            setPadding(8.dp, 36.dp, 8.dp, 8.dp)
        }

        // Back
        btnBack = makeTvBtn("◀", CYAN) { if (webView.canGoBack()) webView.goBack() }
        // Forward
        btnForward = makeTvBtn("▶", CYAN) { if (webView.canGoForward()) webView.goForward() }
        // Refresh
        btnRefresh = makeTvBtn("↺", GREEN) {
            if (webView.progress < 100) webView.stopLoading() else webView.reload()
        }

        // URL bar
        urlBar = EditText(this).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#445566"))
            hint = "Search or enter URL..."
            textSize = 13f
            setSingleLine()
            setPadding(14.dp, 8.dp, 14.dp, 8.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0D1A2A"))
                setStroke(1.dp, Color.parseColor("#1A3A5A"))
                cornerRadius = 20.dp.toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, 42.dp, 1f).apply {
                setMargins(6.dp, 0, 6.dp, 0)
            }
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, _, _ ->
                loadUrl(urlBar.text.toString().trim())
                true
            }
        }

        // Go
        val btnGo = makeTvBtn("➤", CYAN) { loadUrl(urlBar.text.toString().trim()) }
        // Fullscreen toggle
        btnFullscreen = makeTvBtn("⛶", PURPLE) { toggleFullscreen() }
        // Home
        btnHome = makeTvBtn("⌂", GOLD) { loadUrl("https://m.youtube.com") }

        toolbar.addView(btnBack)
        toolbar.addView(btnForward)
        toolbar.addView(btnRefresh)
        toolbar.addView(urlBar)
        toolbar.addView(btnGo)
        toolbar.addView(btnHome)
        toolbar.addView(btnFullscreen)

        root.addView(toolbar)

        // ── Title bar ────────────────────────────────────────────────────────
        tvTitle = TextView(this).apply {
            text = "JARVIS Browser"
            textSize = 11f
            setTextColor(Color.parseColor("#445566"))
            setPadding(16.dp, 2.dp, 16.dp, 2.dp)
            setBackgroundColor(Color.parseColor("#060B18"))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        root.addView(tvTitle)

        // ── Progress bar ─────────────────────────────────────────────────────
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressDrawable.setTint(Color.parseColor("#00D4FF"))
            max = 100
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, 4.dp)
        }
        root.addView(progressBar)

        // ── Quick bookmark strip ─────────────────────────────────────────────
        val bookmarkScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.parseColor("#060B18"))
        }
        val bookmarkRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8.dp, 6.dp, 8.dp, 6.dp)
        }
        quickLinks.forEach { (label, url) ->
            bookmarkRow.addView(TextView(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.parseColor("#AABBCC"))
                setPadding(10.dp, 5.dp, 10.dp, 5.dp)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0D1A2A"))
                    setStroke(1.dp, Color.parseColor("#1A3050"))
                    cornerRadius = 14.dp.toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    setMargins(4.dp, 0, 4.dp, 0)
                }
                setOnClickListener { loadUrl(url) }
            })
        }
        bookmarkScroll.addView(bookmarkRow)
        root.addView(bookmarkScroll)

        // ── WebView ──────────────────────────────────────────────────────────
        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            setBackgroundColor(Color.BLACK)

            settings.apply {
                javaScriptEnabled          = true
                domStorageEnabled          = true
                databaseEnabled            = true
                allowFileAccess            = true
                allowContentAccess         = true
                loadWithOverviewMode       = true
                useWideViewPort            = true
                setSupportZoom(true)
                builtInZoomControls        = true
                displayZoomControls        = false
                mediaPlaybackRequiresUserGesture = false  // ← auto-play video
                mixedContentMode           = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                cacheMode                  = WebSettings.LOAD_DEFAULT
                // Mobile user agent so YouTube mobile works properly
                userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) " +
                    "AppleWebKit/537.36 (KHTML, like Gecko) " +
                    "Chrome/124.0.0.0 Mobile Safari/537.36"
            }

            // Allow fullscreen video (YouTube full-screen button)
            webChromeClient = object : WebChromeClient() {

                private var customView: View? = null
                private var customViewCallback: CustomViewCallback? = null
                private var originalOrientation = requestedOrientation

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressBar.progress = newProgress
                    progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
                    btnRefresh.text = if (newProgress >= 100) "↺" else "✕"
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    tvTitle.text = title ?: ""
                    title?.let { urlBar.setText(view?.url ?: "") }
                }

                // ── Full-screen video support ─────────────────────────────
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    customView?.let {
                        onHideCustomView(); return
                    }
                    customView = view
                    customViewCallback = callback
                    // Show the video view full-screen
                    window.decorView.systemUiVisibility = (
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    )
                    (window.decorView as FrameLayout).addView(
                        view, FrameLayout.LayoutParams(-1, -1)
                    )
                    root.visibility = View.GONE
                }

                override fun onHideCustomView() {
                    (window.decorView as FrameLayout).removeView(customView)
                    customView = null
                    customViewCallback?.onCustomViewHidden()
                    window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    root.visibility = View.VISIBLE
                }

                // Allow mic/camera if YouTube needs it
                override fun onPermissionRequest(request: PermissionRequest?) {
                    request?.grant(request.resources)
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    urlBar.setText(url)
                    btnBack.alpha    = if (canGoBack())    1f else 0.4f
                    btnForward.alpha = if (canGoForward()) 1f else 0.4f
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    btnBack.alpha    = if (canGoBack())    1f else 0.4f
                    btnForward.alpha = if (canGoForward()) 1f else 0.4f
                }
                // Open all links inside the WebView (don't launch external browser)
                override fun shouldOverrideUrlLoading(
                    view: WebView?, request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    // Let YouTube, Google, etc. open inside
                    view?.loadUrl(url)
                    return true
                }
            }
        }
        root.addView(webView)

        setContentView(root)

        // ── Load initial URL ─────────────────────────────────────────────────
        val startUrl = intent.getStringExtra("URL") ?: "https://m.youtube.com"
        loadUrl(startUrl)
    }

    // ── Load URL with smart detection ────────────────────────────────────────
    private fun loadUrl(input: String) {
        val trimmed = input.trim()
        val url = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        urlBar.setText(url)
        webView.loadUrl(url)
        // Hide keyboard
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
            .hideSoftInputFromWindow(urlBar.windowToken, 0)
    }

    // ── Fullscreen toggle ────────────────────────────────────────────────────
    private fun toggleFullscreen() {
        isFullscreen = !isFullscreen
        if (isFullscreen) {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
            btnFullscreen.text = "⊡"
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            btnFullscreen.text = "⛶"
        }
    }

    // ── Helper ───────────────────────────────────────────────────────────────
    private fun makeTvBtn(label: String, color: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 18f
            setTextColor(color)
            gravity = Gravity.CENTER
            setPadding(10.dp, 0, 10.dp, 0)
            setOnClickListener { onClick() }
        }
    }

    override fun onBackPressed() {
        when {
            webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }

    override fun onPause()  { super.onPause();  webView.onPause()  }
    override fun onResume() { super.onResume(); webView.onResume() }

    override fun onDestroy() {
        webView.stopLoading()
        webView.clearHistory()
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        val CYAN   = Color.parseColor("#00D4FF")
        val GREEN  = Color.parseColor("#00FF88")
        val GOLD   = Color.parseColor("#FFB800")
        val PURPLE = Color.parseColor("#AA44FF")

        // Launch helper
        fun open(activity: Activity, url: String = "https://m.youtube.com") {
            activity.startActivity(
                Intent(activity, WebBrowserActivity::class.java).apply {
                    putExtra("URL", url)
                }
            )
        }
    }
}
