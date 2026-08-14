package com.jatamata.jarvis

import android.animation.*
import android.content.Intent
import android.app.Dialog
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.text.InputType
import android.view.*
import android.view.animation.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class JarvisAccountActivity : AppCompatActivity() {

    private var isLogin = true
    private var selectedColor = "#FF0066"
    private val REQ_GALLERY = 9081
    private val REQ_CAMERA = 9082
    private var hasCustomAvatar = false
    private lateinit var etLoginPhone: EditText
    private lateinit var etLoginPassword: EditText
    private lateinit var etRegisterName: EditText
    private lateinit var etRegisterUsername: EditText
    private lateinit var etRegisterEmail: EditText
    private lateinit var etRegisterPhone: EditText
    private lateinit var etRegisterPassword: EditText
    private lateinit var etRegisterBio: EditText
    private lateinit var tvStatus: TextView
    private lateinit var btnSubmit: TextView
    private lateinit var avatarView: TextView
    private lateinit var avatarContainer: FrameLayout   // holds avatarView + ring overlay
    private lateinit var formScroll: ScrollView
    private lateinit var formContainer: LinearLayout
    private val handler = Handler(Looper.getMainLooper())

    private val avatarColors = listOf(
        "#FF0066","#00D4FF","#00FF88","#FFB800","#AA44FF",
        "#FF4444","#FF8800","#0088FF","#FF44AA","#44FFCC"
    )

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.statusBarColor = Color.parseColor("#0A0010")
        window.navigationBarColor = Color.parseColor("#0A0010")

        if (JarvisAccount.isLoggedIn(this)) {
            go(MainActivity::class.java); finish(); return
        }
        setContentView(buildUI())
        animateParticles()
    }

    private fun buildUI(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0A0010"))
        }

        // ── Animated background gradient ──────────────────────────────────
        val bgGrad = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#150028"), Color.parseColor("#0A0010"), Color.parseColor("#001428")))
        }
        root.addView(bgGrad)

        // ── Particle dots (decoration) ────────────────────────────────────
        repeat(12) {
            val dot = View(this).apply {
                val size = (4 + Math.random() * 6).toInt().dp
                layoutParams = FrameLayout.LayoutParams(size, size).apply {
                    leftMargin = (Math.random() * resources.displayMetrics.widthPixels).toInt()
                    topMargin = (Math.random() * resources.displayMetrics.heightPixels).toInt()
                }
                background = GradientDrawable().apply {
                    setShape(GradientDrawable.OVAL)
                    setColor(Color.parseColor(avatarColors[it % avatarColors.size]).let { c ->
                        Color.argb(80, Color.red(c), Color.green(c), Color.blue(c))
                    })
                }
                tag = "particle"
            }
            root.addView(dot)
        }

        // ── Main scroll ───────────────────────────────────────────────────
        formScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        formContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28.dp, 60.dp, 28.dp, 40.dp)
        }

        // Logo + title
        formContainer.addView(buildLogoSection())

        // Avatar picker
        formContainer.addView(buildAvatarPicker())

        // Tab: Login / Register
        formContainer.addView(buildTabs())

        // Form fields
        buildFormFields()
        formContainer.addView(buildForm())

        // Submit button
        btnSubmit = buildSubmitBtn()
        formContainer.addView(btnSubmit)

        // Social login buttons
        formContainer.addView(buildSocialLogin())

        // Switch tab hint
        formContainer.addView(buildSwitchHint())

        // Status message
        tvStatus = TextView(this).apply {
            textSize = 12f; gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#FF4466"))
            setPadding(0, 8.dp, 0, 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        formContainer.addView(tvStatus)

        formScroll.addView(formContainer)
        root.addView(formScroll)
        return root
    }

    // ── Logo section ──────────────────────────────────────────────────────
    private fun buildLogoSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 24.dp }

            // Glow circle behind logo
            val glowOuter = View(this@JarvisAccountActivity).apply {
                background = GradientDrawable().apply {
                    setShape(GradientDrawable.OVAL)
                    setColor(Color.parseColor("#20FF0066"))
                }
                layoutParams = LinearLayout.LayoutParams(120.dp, 120.dp).apply { gravity = Gravity.CENTER }
            }
            addView(glowOuter)

            // Logo text
            addView(TextView(this@JarvisAccountActivity).apply {
                text = "⚡"
                textSize = 52f; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER; topMargin = -92.dp
                }
            })

            // App name
            addView(TextView(this@JarvisAccountActivity).apply {
                text = "JarvisSocial"
                textSize = 28f; setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(0, -64.dp, 0, 0)
            })

            // Tagline
            addView(TextView(this@JarvisAccountActivity).apply {
                text = "Connect • Create • Live"
                textSize = 12f; setTextColor(Color.parseColor("#AA88BB"))
                gravity = Gravity.CENTER; setPadding(0, 4.dp, 0, 0)
            })
        }
    }

    // ── Avatar picker ─────────────────────────────────────────────────────
    private fun buildAvatarPicker(): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 16.dp }
        }

        // FrameLayout so we can layer: avatar + ring + camera-icon badge
        avatarContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(90.dp, 90.dp).apply { gravity = Gravity.CENTER }
            // Default idle ring (pink, thin)
            background = GradientDrawable().apply {
                setShape(GradientDrawable.OVAL)
                setColor(Color.TRANSPARENT)
                setStroke(2.dp, Color.parseColor("#FF0066"))
            }
            setOnClickListener { showImagePickerDialog() }
        }

        avatarView = TextView(this).apply {
            text = "J"; textSize = 32f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setShape(GradientDrawable.OVAL)
                setColor(Color.parseColor(selectedColor))
            }
            layoutParams = FrameLayout.LayoutParams(80.dp, 80.dp, Gravity.CENTER)
            // Pass clicks up to container
            isClickable = false
        }
        avatarContainer.addView(avatarView)

        // Small camera badge at bottom-right
        val cameraBadge = TextView(this).apply {
            text = "📷"; textSize = 14f; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setShape(GradientDrawable.OVAL)
                setColor(Color.parseColor("#FF0066"))
            }
            layoutParams = FrameLayout.LayoutParams(26.dp, 26.dp, Gravity.BOTTOM or Gravity.END)
            isClickable = false
        }
        avatarContainer.addView(cameraBadge)

        col.addView(avatarContainer)

        // "Tap to change photo" hint
        col.addView(TextView(this).apply {
            text = "Tap to set photo"
            textSize = 10f; setTextColor(Color.parseColor("#AA88BB"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER; topMargin = 6.dp
            }
        })

        // Color swatches row
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(0, 10.dp, 0, 0)
        }
        avatarColors.forEach { c ->
            colorRow.addView(View(this).apply {
                background = GradientDrawable().apply { setShape(GradientDrawable.OVAL); setColor(Color.parseColor(c)) }
                layoutParams = LinearLayout.LayoutParams(26.dp, 26.dp).apply { setMargins(4.dp, 0, 4.dp, 0) }
                setOnClickListener {
                    if (!hasCustomAvatar) {
                        selectedColor = c
                        avatarView.background = GradientDrawable().apply { setShape(GradientDrawable.OVAL); setColor(Color.parseColor(c)) }
                        avatarContainer.background = GradientDrawable().apply {
                            setShape(GradientDrawable.OVAL); setColor(Color.TRANSPARENT)
                            setStroke(2.dp, Color.parseColor(c))
                        }
                    }
                }
            })
        }
        col.addView(colorRow)
        return col
    }

    // ── Tabs ──────────────────────────────────────────────────────────────
    private lateinit var tvTabLogin: TextView
    private lateinit var tvTabReg: TextView

    private fun buildTabs(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 46.dp).apply { bottomMargin = 20.dp }
            background = GradientDrawable().apply {
                cornerRadius = 23.dp.toFloat()
                setColor(Color.parseColor("#1A0028"))
                setStroke(1.dp, Color.parseColor("#330044"))
            }
        }
        tvTabLogin = TextView(this).apply {
            text = "Log In"; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            background = GradientDrawable().apply { cornerRadius = 23.dp.toFloat(); setColor(Color.parseColor("#FF0066")) }
            setOnClickListener { switchToLogin() }
        }
        tvTabReg = TextView(this).apply {
            text = "Sign Up"; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#AA88BB"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener { switchToRegister() }
        }
        row.addView(tvTabLogin); row.addView(tvTabReg)
        return row
    }

    // ── Form fields ───────────────────────────────────────────────────────
    private fun buildFormFields() {
        etLoginPhone       = makeInput("📱  Phone Number", InputType.TYPE_CLASS_PHONE)
        etLoginPassword    = makeInput("🔒  Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        etRegisterName     = makeInput("👤  Full Name", InputType.TYPE_CLASS_TEXT)
        etRegisterUsername = makeInput("@   Username", InputType.TYPE_CLASS_TEXT)
        etRegisterEmail    = makeInput("✉️  Email Address", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        etRegisterPhone    = makeInput("📱  Phone Number", InputType.TYPE_CLASS_PHONE)
        etRegisterPassword = makeInput("🔒  Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        etRegisterBio      = makeInput("📝  Bio (optional)", InputType.TYPE_CLASS_TEXT)
    }

    private lateinit var loginForm: LinearLayout
    private lateinit var registerForm: LinearLayout

    private fun buildForm(): FrameLayout {
        val frame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 16.dp }
        }

        // Login form
        loginForm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(etLoginPhone)
            addView(etLoginPassword)
            addView(TextView(this@JarvisAccountActivity).apply {
                text = "Forgot password?"
                textSize = 12f; setTextColor(Color.parseColor("#FF0066"))
                gravity = Gravity.END; setPadding(0, 4.dp, 0, 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            })
        }

        // Register form
        registerForm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            addView(etRegisterName)
            addView(etRegisterUsername)
            addView(etRegisterEmail)
            addView(etRegisterPhone)
            addView(etRegisterPassword)
            addView(etRegisterBio)
            addView(TextView(this@JarvisAccountActivity).apply {
                text = "By signing up, you agree to our Terms & Privacy Policy"
                textSize = 10f; setTextColor(Color.parseColor("#665577"))
                gravity = Gravity.CENTER; setPadding(0, 4.dp, 0, 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            })
        }

        frame.addView(loginForm); frame.addView(registerForm)
        return frame
    }

    // ── Submit button ─────────────────────────────────────────────────────
    private fun buildSubmitBtn(): TextView {
        return TextView(this).apply {
            text = "LOG IN"; textSize = 15f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = 26.dp.toFloat()
                colors = intArrayOf(Color.parseColor("#FF0066"), Color.parseColor("#AA00FF"))
                gradientType = GradientDrawable.LINEAR_GRADIENT
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 52.dp).apply { bottomMargin = 16.dp }
            elevation = 8f
            setOnClickListener { submitForm() }
        }
    }

    // ── Social login ──────────────────────────────────────────────────────
    private fun buildSocialLogin(): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 16.dp }
        }
        col.addView(TextView(this).apply {
            text = "─── or continue with ───"
            textSize = 11f; setTextColor(Color.parseColor("#553366")); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 12.dp }
        })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        }
        listOf("G  Google" to "#DB4437", "f  Facebook" to "#1877F2", "🤖  Guest" to "#334455").forEach { (label, color) ->
            row.addView(TextView(this).apply {
                text = label; textSize = 12f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = 20.dp.toFloat()
                    setColor(Color.parseColor(color))
                    setStroke(1.dp, Color.parseColor("#FFFFFF33"))
                }
                layoutParams = LinearLayout.LayoutParams(0, 42.dp, 1f).apply { setMargins(4.dp, 0, 4.dp, 0) }
                setOnClickListener {
                    if (label.contains("Guest")) quickGuest()
                    else showStatus("Coming soon!")
                }
            })
        }
        col.addView(row)
        return col
    }

    // ── Switch hint ───────────────────────────────────────────────────────
    private fun buildSwitchHint(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        }
        row.addView(TextView(this).apply {
            text = "Don't have an account? "
            textSize = 12f; setTextColor(Color.parseColor("#665577"))
        })
        row.addView(TextView(this).apply {
            text = "Sign Up"; textSize = 12f
            setTextColor(Color.parseColor("#FF0066")); typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { if (isLogin) switchToRegister() else switchToLogin() }
        })
        return row
    }

    // ── Switch tabs ───────────────────────────────────────────────────────
    private fun switchToLogin() {
        isLogin = true
        tvTabLogin.background = GradientDrawable().apply { cornerRadius = 23.dp.toFloat(); setColor(Color.parseColor("#FF0066")) }
        tvTabLogin.setTextColor(Color.WHITE)
        tvTabReg.background = null
        tvTabReg.setTextColor(Color.parseColor("#AA88BB"))
        loginForm.visibility = View.VISIBLE
        registerForm.visibility = View.GONE
        avatarView.visibility = View.GONE
        btnSubmit.text = "LOG IN"
        tvStatus.text = ""
    }

    private fun switchToRegister() {
        isLogin = false
        tvTabReg.background = GradientDrawable().apply { cornerRadius = 23.dp.toFloat(); setColor(Color.parseColor("#FF0066")) }
        tvTabReg.setTextColor(Color.WHITE)
        tvTabLogin.background = null
        tvTabLogin.setTextColor(Color.parseColor("#AA88BB"))
        loginForm.visibility = View.GONE
        registerForm.visibility = View.VISIBLE
        avatarView.visibility = View.VISIBLE
        btnSubmit.text = "CREATE ACCOUNT"
        tvStatus.text = ""
    }

    // ── Submit ────────────────────────────────────────────────────────────
    private fun submitForm() {
        btnSubmit.text = "⏳ Please wait..."
        btnSubmit.isEnabled = false

        handler.postDelayed({
            if (isLogin) {
                val phone = etLoginPhone.text.toString().trim()
                if (phone.length < 6) { showStatus("⚠️ Enter valid phone number"); return@postDelayed }
                val existing = JarvisAccount.getProfile(this)
                val username = if (existing.username.isNotEmpty() && existing.username != "user") existing.username else "user_$phone"
                JarvisAccount.login(this, username, existing.displayName.ifEmpty { "User" }, existing.bio, existing.avatarColor.ifEmpty { selectedColor })
                showStatus("✅ Login successful!")
                handler.postDelayed({ go(MainActivity::class.java); finish() }, 800)
            } else {
                val name     = etRegisterName.text.toString().trim()
                val username = etRegisterUsername.text.toString().trim().replace(" ", "_").lowercase()
                val pass     = etRegisterPassword.text.toString()
                val bio      = etRegisterBio.text.toString().trim()
                if (name.isEmpty()) { showStatus("⚠️ Enter your name"); return@postDelayed }
                if (username.length < 3) { showStatus("⚠️ Username min 3 chars"); return@postDelayed }
                if (pass.length < 6) { showStatus("⚠️ Password min 6 chars"); return@postDelayed }
                JarvisAccount.login(this, username, name, bio.ifEmpty { "👋 New to JarvisSocial!" }, selectedColor)
                val tempFile = java.io.File(filesDir, "temp_avatar.jpg")
                if (tempFile.exists()) {
                    val destFile = java.io.File(filesDir, "profile_${username}.jpg")
                    tempFile.renameTo(destFile)
                }
                showStatus("🎉 Account created!")
                // Update AI username too
                // JarvisEngine saves automatically
                handler.postDelayed({ go(MainActivity::class.java); finish() }, 800)
            }
            btnSubmit.isEnabled = true
        }, 1000)
    }

    private fun quickGuest() {
        val gid = "guest_${(1000..9999).random()}"
        JarvisAccount.login(this, gid, "Guest User", "👋 Just visiting!", "#778899")
        go(MainActivity::class.java); finish()
    }

    private fun showStatus(msg: String) {
        tvStatus.text = msg
        tvStatus.setTextColor(if (msg.startsWith("✅") || msg.startsWith("🎉"))
            Color.parseColor("#00FF88") else Color.parseColor("#FF4466"))
        btnSubmit.text = if (isLogin) "LOG IN" else "CREATE ACCOUNT"
        btnSubmit.isEnabled = true
    }

    // ── Particle animation ────────────────────────────────────────────────
    private fun animateParticles() {
        val root = (formScroll.parent as? FrameLayout) ?: return
        for (i in 0 until root.childCount) {
            val v = root.getChildAt(i)
            if (v.tag == "particle") {
                val anim = ObjectAnimator.ofFloat(v, "translationY", 0f, -resources.displayMetrics.heightPixels.toFloat())
                anim.duration = (6000 + Math.random() * 8000).toLong()
                anim.startDelay = (Math.random() * 4000).toLong()
                anim.repeatCount = ValueAnimator.INFINITE
                anim.interpolator = LinearInterpolator()
                anim.start()
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────
    private fun makeInput(hint: String, inputType: Int): EditText {
        return EditText(this).apply {
            this.hint = hint; this.inputType = inputType
            setHintTextColor(Color.parseColor("#553366"))
            setTextColor(Color.WHITE); textSize = 14f
            background = GradientDrawable().apply {
                cornerRadius = 12.dp.toFloat()
                setColor(Color.parseColor("#150025"))
                setStroke(1.dp, Color.parseColor("#330044"))
            }
            setPadding(16.dp, 14.dp, 16.dp, 14.dp)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 12.dp }
        }
    }

    private fun showImagePickerDialog() {
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Profile Photo")
            .create()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#150025"))
            setPadding(0, 8.dp, 0, 8.dp)
        }

        val addOption = { lbl: String, action: () -> Unit ->
            layout.addView(TextView(this).apply {
                text = lbl; textSize = 15f; setTextColor(Color.WHITE)
                setPadding(24.dp, 14.dp, 24.dp, 14.dp)
                setOnClickListener { dialog.dismiss(); action() }
            })
        }

        addOption("🖼️ Choose from Gallery") {
            // ACTION_GET_CONTENT works on all API levels including Android 10+
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            startActivityForResult(Intent.createChooser(intent, "Select Photo"), REQ_GALLERY)
        }
        addOption("📷 Take Photo") {
            val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
            startActivityForResult(intent, REQ_CAMERA)
        }
        if (hasCustomAvatar) {
            addOption("❌ Remove Photo") {
                val tempFile = java.io.File(filesDir, "temp_avatar.jpg")
                if (tempFile.exists()) tempFile.delete()
                hasCustomAvatar = false
                updateAvatarRing(false)
                avatarView.text = "J"
                avatarView.background = GradientDrawable().apply {
                    setShape(GradientDrawable.OVAL)
                    setColor(Color.parseColor(selectedColor))
                }
            }
        }

        dialog.setView(layout)
        dialog.show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return

        val destFile = java.io.File(filesDir, "temp_avatar.jpg")

        val circleBmp: Bitmap? = when (requestCode) {
            REQ_GALLERY -> {
                val uri = data?.data ?: return
                AvatarCropUtil.processGalleryUri(this, uri, destFile)
            }
            REQ_CAMERA -> {
                val bmp = data?.extras?.get("data") as? Bitmap ?: return
                AvatarCropUtil.processCameraBitmap(bmp, destFile)
            }
            else -> null
        }

        if (circleBmp != null) {
            avatarView.text = ""
            avatarView.background = android.graphics.drawable.BitmapDrawable(resources, circleBmp)
            hasCustomAvatar = true
            updateAvatarRing(true)
        } else {
            android.widget.Toast.makeText(this, "Could not load image, try again.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Show/hide a cyan selection ring around the avatar circle. */
    private fun updateAvatarRing(selected: Boolean) {
        val border = if (selected) 3.dp else 2.dp
        val borderColor = if (selected) Color.parseColor("#00F3FF") else Color.parseColor("#FF0066")
        val bg = avatarView.background
        // If it's a BitmapDrawable (custom photo), wrap it with a ring container
        val ringDrawable = GradientDrawable().apply {
            setShape(GradientDrawable.OVAL)
            setColor(Color.TRANSPARENT)
            setStroke(border, borderColor)
        }
        // We set the ring on the container rather than the avatar background so the photo stays
        avatarContainer.background = ringDrawable
    }

    private fun <T> go(cls: Class<T>) = startActivity(Intent(this, cls))
    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()
    override fun onDestroy() { super.onDestroy(); handler.removeCallbacksAndMessages(null) }
}
