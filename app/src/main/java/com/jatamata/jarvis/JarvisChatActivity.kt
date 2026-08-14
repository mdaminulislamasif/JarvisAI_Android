package com.jatamata.jarvis

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.text.TextUtils
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class JarvisChatActivity : AppCompatActivity() {

    private lateinit var chatContainer: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var etMsg: EditText
    private lateinit var tvOnlineStatus: TextView
    private lateinit var tabsContainer: LinearLayout
    private lateinit var chatSection: View
    private lateinit var photosSection: View
    private lateinit var sharedSection: View
    private lateinit var collectionsSection: View

    private val handler = Handler(Looper.getMainLooper())
    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()

    // Chat person info from Intent
    private var chatName  = "XENO_User"
    private var chatColor = "#00D4FF"
    private var isOnline  = true
    private var activeTab = "chat"

    // Reactions
    private val reactions = listOf("❤️","😂","😮","😢","😡","👍")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#080E18")
        window.navigationBarColor = Color.parseColor("#080E18")

        chatName  = intent.getStringExtra("chat_name")  ?: "XENO_User"
        chatColor = intent.getStringExtra("chat_color") ?: "#00D4FF"
        isOnline  = intent.getBooleanExtra("chat_online", true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#080E18"))
        }

        root.addView(buildProfileHeader())
        root.addView(buildTabsRow())

        // Section containers — swapped by tab
        chatSection        = buildChatSection()
        sharedSection      = buildSharedPostsSection()
        photosSection      = buildPhotosSection()
        collectionsSection = buildCollectionsSection()

        val wrapper = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            addView(chatSection)
            addView(sharedSection)
            addView(photosSection)
            addView(collectionsSection)
        }
        root.addView(wrapper)
        setContentView(root)

        showTab("chat")
        seedMessages()
    }

    // ── Profile Header ─────────────────────────────────────────────────────
    private fun buildProfileHeader(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0A1220"))
            setPadding(12.dp, 44.dp, 12.dp, 12.dp)

            // Back button
            addView(TextView(this@JarvisChatActivity).apply {
                text = "◀"; textSize = 20f; setTextColor(Color.parseColor("#00D4FF"))
                setPadding(0, 0, 12.dp, 0)
                setOnClickListener { finish() }
            })

            // DP circle with online dot
            val dpFrame = FrameLayout(this@JarvisChatActivity).apply {
                layoutParams = LinearLayout.LayoutParams(50.dp, 50.dp)
            }
            // Try to load saved profile photo
            val avatarFile = java.io.File(filesDir, "profile_${chatName}.jpg")
            val circleView: View = if (avatarFile.exists()) {
                val bmp = AvatarCropUtil.loadCircularAvatar(avatarFile)
                if (bmp != null) {
                    android.widget.ImageView(this@JarvisChatActivity).apply {
                        setImageBitmap(bmp)
                        layoutParams = FrameLayout.LayoutParams(48.dp, 48.dp, Gravity.CENTER)
                    }
                } else makeAvatarText(chatName.take(1), chatColor, 48)
            } else makeAvatarText(chatName.take(1), chatColor, 48)
            dpFrame.addView(circleView)
            if (isOnline) {
                dpFrame.addView(View(this@JarvisChatActivity).apply {
                    background = GradientDrawable().apply {
                        setShape(GradientDrawable.OVAL)
                        setColor(Color.parseColor("#00FF88"))
                        setStroke(2.dp, Color.parseColor("#080E18"))
                    }
                    layoutParams = FrameLayout.LayoutParams(13.dp, 13.dp, Gravity.BOTTOM or Gravity.END)
                })
            }
            addView(dpFrame)

            // Name + username + online status
            val nameCol = LinearLayout(this@JarvisChatActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 10.dp }
            }
            nameCol.addView(TextView(this@JarvisChatActivity).apply {
                text = chatName; textSize = 16f; setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            nameCol.addView(LinearLayout(this@JarvisChatActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(TextView(this@JarvisChatActivity).apply {
                    text = "@${chatName.lowercase().replace(" ", "_")}"
                    textSize = 11f; setTextColor(Color.parseColor("#7799BB"))
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = 8.dp }
                })
                tvOnlineStatus = TextView(this@JarvisChatActivity).apply {
                    text = if (isOnline) "● Active now" else "● Last seen recently"
                    textSize = 10f
                    setTextColor(if (isOnline) Color.parseColor("#00FF88") else Color.parseColor("#556677"))
                }
                addView(tvOnlineStatus)
            })
            // Followers / Following
            nameCol.addView(LinearLayout(this@JarvisChatActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 3.dp, 0, 0)
                addView(makeStat("1.2K", "Followers"))
                addView(makeStat("348", "Following"))
            })
            addView(nameCol)

            // Right: View Profile + "..." menu
            val actions = LinearLayout(this@JarvisChatActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            }
            actions.addView(TextView(this@JarvisChatActivity).apply {
                text = "👤"; textSize = 18f; gravity = Gravity.CENTER
                setPadding(8.dp, 4.dp, 8.dp, 4.dp)
                setOnClickListener {
                    Toast.makeText(this@JarvisChatActivity, "Opening ${chatName}'s profile…", Toast.LENGTH_SHORT).show()
                }
            })
            actions.addView(TextView(this@JarvisChatActivity).apply {
                text = "•••"; textSize = 16f; setTextColor(Color.parseColor("#AABBCC"))
                gravity = Gravity.CENTER; setPadding(8.dp, 0, 8.dp, 0)
                setOnClickListener { showChatOptions() }
            })
            addView(actions)
        }
    }

    private fun makeStat(value: String, label: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = 16.dp }
        addView(TextView(this@JarvisChatActivity).apply {
            text = value; textSize = 12f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        })
        addView(TextView(this@JarvisChatActivity).apply {
            text = label; textSize = 9f; setTextColor(Color.parseColor("#556677")); gravity = Gravity.CENTER
        })
    }

    // ── Tabs row: Chat | Shared | Photos | Collections ─────────────────────
    private fun buildTabsRow(): LinearLayout {
        tabsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#0A1220"))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        listOf(
            "💬" to "chat",
            "📤" to "shared",
            "🖼️" to "photos",
            "📂" to "collections"
        ).forEach { (icon, tag) ->
            tabsContainer.addView(TextView(this).apply {
                text = icon; textSize = 20f; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, 44.dp, 1f)
                this.tag = tag
                setOnClickListener { showTab(tag) }
            })
        }
        return tabsContainer
    }

    private fun showTab(tab: String) {
        activeTab = tab
        listOf(chatSection, sharedSection, photosSection, collectionsSection).forEach {
            it.visibility = View.GONE
        }
        val tabMap = mapOf(
            "chat" to chatSection, "shared" to sharedSection,
            "photos" to photosSection, "collections" to collectionsSection
        )
        tabMap[tab]?.visibility = View.VISIBLE

        // Highlight active tab icon
        for (i in 0 until tabsContainer.childCount) {
            val tv = tabsContainer.getChildAt(i) as? TextView ?: continue
            val isActive = tv.tag == tab
            tv.alpha = if (isActive) 1f else 0.4f
            tv.background = if (isActive) GradientDrawable().apply {
                setColor(Color.parseColor("#0D1A2A"))
                val bottom = android.graphics.drawable.LayerDrawable(arrayOf(this))
            } else null
        }
    }
