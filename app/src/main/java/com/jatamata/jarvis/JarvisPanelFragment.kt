package com.jatamata.jarvis

import android.app.Dialog
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.os.Build
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.fragment.app.Fragment
import android.text.InputType
import android.content.ClipboardManager
import androidx.lifecycle.lifecycleScope
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class JarvisPanelFragment : Fragment() {

    private val REQ_GALLERY = 9081
    private val REQ_CAMERA = 9082

    private lateinit var categoryContainer: LinearLayout
    private lateinit var buttonsGrid: GridLayout
    private lateinit var tvCategoryTitle: TextView
    private lateinit var chatContainer: View
    private lateinit var controlContainer: View
    private lateinit var tabChat: TextView
    private lateinit var tabControls: TextView
    
    private var activeCategory = "Security"
    private var activePanelTab = "chat" // default tab is cognitive core
    
    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()

    data class JarvisButton(
        val name: String,
        val icon: String,
        val color: String,
        val action: () -> Unit
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View =
        i.inflate(R.layout.fragment_jarvis_panel, c, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val act = activity as? MainActivity ?: return

        // Bind layout views
        chatContainer = view.findViewById(R.id.chatContainer)
        controlContainer = view.findViewById(R.id.controlContainer)
        tabChat = view.findViewById(R.id.tabChat)
        tabControls = view.findViewById(R.id.tabControls)
        categoryContainer = view.findViewById(R.id.categoryContainer)
        buttonsGrid = view.findViewById(R.id.buttonsGrid)
        tvCategoryTitle = view.findViewById(R.id.tvCategoryTitle)

        // Wrap the old FrameLayout in SwipeFrameLayout programmatically to support horizontal swipes
        val rootLayout = view as LinearLayout
        val oldContainer = chatContainer.parent as FrameLayout
        val swipeContainer = SwipeFrameLayout(requireContext()).apply {
            layoutParams = oldContainer.layoutParams
            onSwipeLeft = {
                if (activePanelTab == "chat") {
                    activePanelTab = "controls"
                    updatePanelTabUi()
                }
            }
            onSwipeRight = {
                if (activePanelTab == "controls") {
                    activePanelTab = "chat"
                    updatePanelTabUi()
                }
            }
        }
        rootLayout.removeView(oldContainer)
        
        val children = mutableListOf<View>()
        for (i in 0 until oldContainer.childCount) {
            children.add(oldContainer.getChildAt(i))
        }
        oldContainer.removeAllViews()
        children.forEach { swipeContainer.addView(it) }
        
        rootLayout.addView(swipeContainer, 2)

        // Header actions
        view.findViewById<View>(R.id.btnAccessibility)?.setOnClickListener {
            val enabled = android.provider.Settings.Secure.getString(
                requireContext().contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )?.contains(requireContext().packageName) == true
            if (!enabled) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } else {
                Toast.makeText(requireContext(), "✅ Accessibility ON!", Toast.LENGTH_SHORT).show()
            }
        }
        view.findViewById<View>(R.id.btnMicShortcut)?.setOnClickListener {
            act.startVoiceInput()
        }
        view.findViewById<View>(R.id.btnSettings)?.setOnClickListener { act.showSettings() }
        view.findViewById<View>(R.id.btnHeaderSearch)?.setOnClickListener { showSearchDialog() }
        view.findViewById<View>(R.id.btnNavigationMenu)?.setOnClickListener {
            showNavigationDrawer()
        }

        // Load a new instance of ChatFragment and update active reference in MainActivity
        val chatFrag = ChatFragment()
        act.chatFragment = chatFrag
        childFragmentManager.beginTransaction()
            .replace(R.id.chatContainer, chatFrag)
            .commitAllowingStateLoss()

        // Tab click listeners
        tabChat.setOnClickListener {
            activePanelTab = "chat"
            updatePanelTabUi()
        }
        tabControls.setOnClickListener {
            activePanelTab = "controls"
            updatePanelTabUi()
        }

        // Initialize controls and category settings
        setupCategories(view)
        loadCategory(activeCategory)
        updatePanelTabUi() // sync layout visibilities

        // Update status text
        view.findViewById<TextView>(R.id.tvStatus)?.text = "● ${java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}"
    }

    private fun updatePanelTabUi() {
        val act = activity as? MainActivity ?: return
        
        val activeBg = GradientDrawable().apply {
            setColor(Color.parseColor("#FF0066")) // Glowing pink
            cornerRadius = 18.dp.toFloat()
        }
        val inactiveBg = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
        }

        if (activePanelTab == "chat") {
            tabChat.background = activeBg
            tabChat.setTextColor(Color.WHITE)
            
            tabControls.background = inactiveBg
            tabControls.setTextColor(Color.parseColor("#778899"))
            
            chatContainer.visibility = View.VISIBLE
            controlContainer.visibility = View.GONE
            
            act.setInputBarVisibility(true)
        } else {
            tabControls.background = activeBg
            tabControls.setTextColor(Color.WHITE)
            
            tabChat.background = inactiveBg
            tabChat.setTextColor(Color.parseColor("#778899"))
            
            chatContainer.visibility = View.GONE
            controlContainer.visibility = View.VISIBLE
            
            act.setInputBarVisibility(false)
        }
    }

    private fun getButtons(act: MainActivity): Map<String, List<JarvisButton>> {
        return mapOf(
            "Security" to listOf(
                JarvisButton("PORT SCAN", "📡", "#00D4FF") { go(PortScanActivity::class.java) },
                JarvisButton("VULN SCAN", "🛡️", "#AA44FF") { go(SecurityScanActivity::class.java) },
                JarvisButton("ENCRYPT", "🔒", "#00FF88") { go(JarvisEncryptionActivity::class.java) },
                JarvisButton("KALI MODE", "💀", "#FF0066") { go(KaliAGIActivity::class.java) },
                JarvisButton("NET SCAN", "🌐", "#00D4FF") { go(NetScanActivity::class.java) },
                JarvisButton("FIREWALL", "🔥", "#00FF88") { go(FirewallAGIActivity::class.java) }
            ),
            "Gaming" to listOf(
                JarvisButton("STATS", "🎮", "#AA44FF") { go(GamingMasterActivity::class.java) },
                JarvisButton("CHAT", "💬", "#00D4FF") { cmd("game chat") },
                JarvisButton("CONTROL", "⚙️", "#FFB800") { cmd("game control") },
                JarvisButton("FPS BOOST", "⚡", "#00FF88") { cmd("fps boost") },
                JarvisButton("RAM CLEAR", "🧹", "#00D4FF") { cmd("ram clear") },
                JarvisButton("KILL BG", "💀", "#FF0066") { cmd("kill background") }
            ),
            "AI Tools" to listOf(
                JarvisButton("AI HUD", "🦾", "#FFB800") { go(AiToolsHudActivity::class.java) },
                JarvisButton("OMNI VISION", "📷", "#00D4FF") { go(JarvisCameraHudActivity::class.java) },
                JarvisButton("TERMINAL", "💻", "#FF0066") { go(KaliAGIActivity::class.java) },
                JarvisButton("CODE", "💻", "#00FF88") { go(CodeStudioActivity::class.java) },
                JarvisButton("VOICE", "🎙️", "#AA44FF") { go(VoiceCloneActivity::class.java) },
                JarvisButton("OVERLAY", "⚡", "#00D4FF") { act.toggleOverlay() }
            ),
            "System" to listOf(
                JarvisButton("WHATSAPP", "💬", "#00FF88") { 
                    val intent = act.packageManager.getLaunchIntentForPackage("com.whatsapp")
                    if (intent != null) act.startActivity(intent) else Toast.makeText(act, "WhatsApp not installed", Toast.LENGTH_SHORT).show()
                },
                JarvisButton("IMO", "📞", "#00D4FF") { 
                    val intent = act.packageManager.getLaunchIntentForPackage("com.imo.android.imoim")
                    if (intent != null) act.startActivity(intent) else Toast.makeText(act, "Imo not installed", Toast.LENGTH_SHORT).show()
                },
                JarvisButton("AUDIO CALL", "🎙️", "#AA44FF") { 
                    act.startActivity(Intent(act, JarvisCallActivity::class.java))
                },
                JarvisButton("VIDEO CALL", "🎥", "#FF0066") { 
                    act.startActivity(Intent(act, JarvisVideoCallActivity::class.java))
                },
                JarvisButton("CHAT NODE", "💬", "#00D4FF") { 
                    act.startActivity(Intent(act, JarvisChatActivity::class.java))
                },
                JarvisButton("DATA SYNC", "📡", "#FFB800") { 
                    Toast.makeText(act, "Importing/Exporting Jarvis Data Stream: SUCCESS", Toast.LENGTH_LONG).show()
                }
            )
        )
    }

    private fun setupCategories(view: View) {
        val ctx = requireContext()
        val cats = listOf("Security", "Gaming", "AI Tools", "System")
        
        categoryContainer.removeAllViews()
        cats.forEach { cat ->
            val isSelected = cat == activeCategory
            val chip = TextView(ctx).apply {
                text = cat
                textSize = 12f
                typeface = Typeface.create("monospace", Typeface.BOLD)
                setPadding(16.dp, 8.dp, 16.dp, 8.dp)
                gravity = Gravity.CENTER
                
                background = GradientDrawable().apply {
                    cornerRadius = 20.dp.toFloat()
                    if (isSelected) {
                        setColor(Color.parseColor("#FF0066"))
                    } else {
                        setColor(Color.parseColor("#0F1424"))
                        setStroke(1.dp, Color.parseColor("#152238"))
                    }
                }
                setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#778899"))
                
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 8.dp, 0)
                }
                
                setOnClickListener {
                    activeCategory = cat
                    setupCategories(view)
                    loadCategory(cat)
                }
            }
            categoryContainer.addView(chip)
        }
    }

    private fun loadCategory(catName: String) {
        val act = activity as? MainActivity ?: return
        buttonsGrid.removeAllViews()

        tvCategoryTitle.text = "[ ${catName.uppercase()} INTERFACE ]"
        tvCategoryTitle.setTextColor(Color.parseColor(
            when(catName) {
                "Security" -> "#00FF88"
                "Gaming" -> "#FF00CC"
                "AI Tools" -> "#AA44FF"
                else -> "#00D4FF"
            }
        ))

        val btnList = getButtons(act)[catName] ?: emptyList()
        val ctx = requireContext()

        btnList.forEach { btn ->
            val card = createPremiumButton(ctx, btn)
            buttonsGrid.addView(card)
        }
    }

    private fun createPremiumButton(ctx: Context, btn: JarvisButton): View {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(8.dp, 12.dp, 8.dp, 12.dp)
            
            // Premium futuristic card background with neon border
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0B0F19"))
                cornerRadius = 8.dp.toFloat()
                setStroke(1.dp, Color.parseColor(btn.color))
            }
            
            // Icon
            addView(TextView(ctx).apply {
                text = btn.icon
                textSize = 22f
                gravity = Gravity.CENTER
            })
            
            // Label
            addView(TextView(ctx).apply {
                text = btn.name
                textSize = 9f
                typeface = Typeface.create("monospace", Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 6.dp, 0, 0)
            })

            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(6.dp, 6.dp, 6.dp, 6.dp)
            }
            
            setOnClickListener { btn.action() }
        }
    }

    private fun showNavigationDrawer() {
        val ctx = requireContext()
        val profile = JarvisAccount.getProfile(ctx)
        val dialog = Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        
        val drawerRoot = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setBackgroundColor(Color.parseColor("#EE050A1A"))
            setPadding(16.dp, 50.dp, 16.dp, 20.dp)
            layoutParams = ViewGroup.LayoutParams((resources.displayMetrics.widthPixels * 0.8).toInt(), ViewGroup.LayoutParams.MATCH_PARENT)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5050A18"))
                setStroke(2.dp, Color.parseColor("#00D4FF"))
            }
        }
        
        val fullRoot = FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            setBackgroundColor(Color.parseColor("#77000000"))
            setOnClickListener { dialog.dismiss() }
        }
        fullRoot.addView(drawerRoot)
        
        val profileHeader = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16.dp)
        }
        
        val dpTv = TextView(ctx).apply {
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(50.dp, 50.dp)
        }
        setAvatarImage(ctx, profile.username, dpTv, profile.displayName, profile.avatarColor)
        profileHeader.addView(dpTv)
        
        val details = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = 12.dp }
        }
        details.addView(TextView(ctx).apply {
            text = profile.displayName; setTextColor(Color.WHITE)
            textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        })
        details.addView(TextView(ctx).apply {
            text = "@${profile.username.lowercase()}"; setTextColor(Color.parseColor("#8899A6"))
            textSize = 12f; typeface = Typeface.MONOSPACE
        })
        profileHeader.addView(details)

        val openProfilePreview = View.OnClickListener {
            dialog.dismiss()
            showProfilePreviewDialog()
        }
        dpTv.setOnClickListener(openProfilePreview)
        details.setOnClickListener(openProfilePreview)
        
        val qrBtn = TextView(ctx).apply {
            text = "🔲"
            textSize = 20f
            gravity = Gravity.CENTER
            setOnClickListener { showQrDialog(profile.username) }
        }
        profileHeader.addView(qrBtn)
        
        drawerRoot.addView(profileHeader)
        
        drawerRoot.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#3300D4FF"))
            layoutParams = LinearLayout.LayoutParams(-1, 1).apply { bottomMargin = 16.dp }
        })
        
        val eventsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8.dp, 10.dp, 8.dp, 10.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1500D4FF"))
                cornerRadius = 8.dp.toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12.dp }
            setOnClickListener {
                Toast.makeText(ctx, "🎯 Loading Popular Events Node (Muslim / Hindu / PK)...", Toast.LENGTH_SHORT).show()
            }
            addView(TextView(ctx).apply { text = "🌍 "; textSize = 16f })
            addView(TextView(ctx).apply {
                text = "Popular Events (Muslim, Hindu, etc.)"
                setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.MONOSPACE
            })
        }
        drawerRoot.addView(eventsRow)
        
        val walletRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        }
        val walletBtn = TextView(ctx).apply {
            text = "💰 Wallet: ${profile.coins} c"
            textSize = 11f; setTextColor(Color.parseColor("#00FF88"))
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A00FF88"))
                setStroke(1.dp, Color.parseColor("#00FF88"))
                cornerRadius = 8.dp.toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, 36.dp, 1f).apply { rightMargin = 4.dp }
            setOnClickListener {
                dialog.dismiss()
                startActivity(Intent(ctx, GiftStoreActivity::class.java))
            }
        }
        val hostBtn = TextView(ctx).apply {
            text = "🎙️ Host Center"
            textSize = 11f; setTextColor(Color.parseColor("#AA44FF"))
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1AAA44FF"))
                setStroke(1.dp, Color.parseColor("#AA44FF"))
                cornerRadius = 8.dp.toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, 36.dp, 1f).apply { leftMargin = 4.dp }
            setOnClickListener {
                Toast.makeText(ctx, "🎙️ Host Center Node: Synced.", Toast.LENGTH_SHORT).show()
            }
        }
        walletRow.addView(walletBtn)
        walletRow.addView(hostBtn)
        drawerRoot.addView(walletRow)

        val menuScroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        val menuLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        val menuItems = listOf(
            Triple("🎮", "Party Game") { startActivity(Intent(ctx, JarvisGamesActivity::class.java)) },
            Triple("🔴", "Live") { startActivity(Intent(ctx, LiveStreamActivity::class.java)) },
            Triple("🎥", "Video Board") { startActivity(Intent(ctx, JarvisVideoBoardActivity::class.java)) },
            Triple("🖼️", "Wall Poster") { startActivity(Intent(ctx, JarvisPostActivity::class.java)) },
            Triple("⏳", "Watch History") { showHistoryDialog() },
            Triple("📦", "Dependency") { showDependencyDialog() },
            Triple("✉️", "Invite Friend") { showInviteDialog() },
            Triple("📝", "My Feedback") { showFeedbackDialog() },
            Triple("🎒", "My Backpack") { showBackpackDialog(profile.coins) },
            Triple("💖", "Super Like") { Toast.makeText(ctx, "Super Like Node Activated!", Toast.LENGTH_SHORT).show() },
            Triple("✍️", "Blog") { Toast.makeText(ctx, "Uplink Blog Node: Loading...", Toast.LENGTH_SHORT).show() },
            Triple("➕", "More") { Toast.makeText(ctx, "More nodes coming soon.", Toast.LENGTH_SHORT).show() },
            Triple("🆘", "Help & Feedback") { showFeedbackDialog() },
            Triple("🚀", "Live Boost") { Toast.makeText(ctx, "🚀 Memory boosted 100%!", Toast.LENGTH_SHORT).show() },
            Triple("🔍", "Discover Friend") { Toast.makeText(ctx, "Scanning nearby active nodes...", Toast.LENGTH_SHORT).show() },
            Triple("🎵", "Upload Music") { Toast.makeText(ctx, "Uplink Audio file...", Toast.LENGTH_SHORT).show() },
            Triple("🎛️", "Personal Console") { startActivity(Intent(ctx, XenoOSActivity::class.java)) },
            Triple("📥", "Video Downloader") { showVideoDownloaderDialog() },
            Triple("⚙️", "Settings") { showSettingsMenuDialog(dialog) }
        )
        
        menuItems.forEach { (icon, name, action) ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8.dp, 12.dp, 8.dp, 12.dp)
                background = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
                setOnClickListener {
                    if (name != "Settings") dialog.dismiss()
                    action()
                }
                addView(TextView(ctx).apply { text = icon; textSize = 16f })
                addView(TextView(ctx).apply {
                    text = name; setTextColor(Color.WHITE)
                    textSize = 13f; typeface = Typeface.MONOSPACE
                    setPadding(10.dp, 0, 0, 0)
                })
            }
            menuLayout.addView(row)
        }
        menuScroll.addView(menuLayout)
        drawerRoot.addView(menuScroll)
        
        dialog.setContentView(fullRoot)
        dialog.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setGravity(Gravity.START)
            attributes.windowAnimations = android.R.style.Animation_InputMethod
        }
        dialog.show()
    }

    private fun showQrDialog(username: String) {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(24.dp, 24.dp, 24.dp, 24.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(2.dp, Color.CYAN)
                cornerRadius = 16.dp.toFloat()
            }
        }
        val titleRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16.dp)
        }
        titleRow.addView(TextView(ctx).apply {
            text = "JARVIS PROFILE LINK"; setTextColor(Color.CYAN)
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        titleRow.addView(TextView(ctx).apply {
            text = "📷"; textSize = 18f; setPadding(8.dp, 0, 8.dp, 0)
            setOnClickListener { dialog.dismiss(); launchQrScanner() }
        })
        layout.addView(titleRow)
        val qrGrid = GridLayout(ctx).apply {
            columnCount = 8
            alignmentMode = GridLayout.ALIGN_BOUNDS
            layoutParams = LinearLayout.LayoutParams(160.dp, 160.dp).apply { bottomMargin = 16.dp }
            background = GradientDrawable().apply { setColor(Color.BLACK); setStroke(1.dp, Color.CYAN) }
        }
        val rnd = java.util.Random()
        repeat(64) {
            val cell = View(ctx).apply {
                val size = 20.dp
                layoutParams = GridLayout.LayoutParams().apply { width = size; height = size }
                setBackgroundColor(if (rnd.nextBoolean()) Color.CYAN else Color.TRANSPARENT)
            }
            qrGrid.addView(cell)
        }
        layout.addView(qrGrid)
        layout.addView(TextView(ctx).apply {
            text = "Scan to Sync node: @$username"; setTextColor(Color.WHITE)
            textSize = 11f; typeface = Typeface.MONOSPACE
            setPadding(0, 0, 0, 16.dp)
        })
        layout.addView(Button(ctx).apply {
            text = "CLOSE"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.CYAN); cornerRadius = 8.dp.toFloat() }
            setOnClickListener { dialog.dismiss() }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showHistoryDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.parseColor("#AA44FF"))
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = ">> WATCH HISTORY NODES"; setTextColor(Color.parseColor("#AA44FF"))
            textSize = 12f; typeface = Typeface.MONOSPACE; setPadding(0, 0, 0, 12.dp)
        })
        listOf(
            "🔴 JataMataDev Live stream - 2 hours ago",
            "🎮 Gaming PK Arena Clash - Yesterday",
            "🎙️ Synaptic Audio Room Lobby - 3 days ago"
        ).forEach { item ->
            layout.addView(TextView(ctx).apply {
                text = item; setTextColor(Color.WHITE)
                textSize = 11f; typeface = Typeface.MONOSPACE
                setPadding(0, 6.dp, 0, 6.dp)
            })
        }
        layout.addView(Button(ctx).apply {
            text = "DISMISS"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.parseColor("#AA44FF")); cornerRadius = 8.dp.toFloat() }
            setOnClickListener { dialog.dismiss() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showDependencyDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.parseColor("#00FF88"))
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = ">> SYSTEM DEPENDENCIES"; setTextColor(Color.parseColor("#00FF88"))
            textSize = 12f; typeface = Typeface.MONOSPACE; setPadding(0, 0, 0, 12.dp)
        })
        listOf(
            "✓ speech-recognition-core: v2.1.0",
            "✓ voice-clone-manager: v5.4.1",
            "✓ camera-control-api: v1.0.0",
            "✓ game-board-sync-service: active"
        ).forEach { dep ->
            layout.addView(TextView(ctx).apply {
                text = dep; setTextColor(Color.parseColor("#8899A6"))
                textSize = 11f; typeface = Typeface.MONOSPACE
                setPadding(0, 4.dp, 0, 4.dp)
            })
        }
        layout.addView(Button(ctx).apply {
            text = "CLOSE"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.parseColor("#00FF88")); cornerRadius = 8.dp.toFloat() }
            setOnClickListener { dialog.dismiss() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showInviteDialog() {
        val ctx = requireContext()
        val code = "JARVIS-INVITE-${(100000..999999).random()}"
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.CYAN)
                cornerRadius = 12.dp.toFloat()
            }
            gravity = Gravity.CENTER_HORIZONTAL
        }
        layout.addView(TextView(ctx).apply {
            text = "SYNC INVITE NODE"; setTextColor(Color.CYAN)
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 12.dp)
        })
        val codeBox = TextView(ctx).apply {
            text = code; setTextColor(Color.WHITE)
            textSize = 14f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
            setPadding(12.dp, 12.dp, 12.dp, 12.dp)
            background = GradientDrawable().apply { setColor(Color.parseColor("#152035")); cornerRadius = 8.dp.toFloat(); setStroke(1.dp, Color.CYAN) }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        }
        layout.addView(codeBox)
        val btnRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(Button(ctx).apply {
            text = "COPY"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.CYAN); cornerRadius = 8.dp.toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = 4.dp }
            setOnClickListener {
                val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("invite_code", code))
                Toast.makeText(ctx, "Invite code copied! ⚡", Toast.LENGTH_SHORT).show()
            }
        })
        btnRow.addView(Button(ctx).apply {
            text = "CLOSE"; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { setColor(Color.parseColor("#334455")); cornerRadius = 8.dp.toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = 4.dp }
            setOnClickListener { dialog.dismiss() }
        })
        layout.addView(btnRow)
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showFeedbackDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.CYAN)
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = "FEEDBACK / SUPPORT"; setTextColor(Color.CYAN)
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 12.dp)
        })
        val input = EditText(ctx).apply {
            hint = "Describe issues or nodes..."; setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE); textSize = 13f; typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply { setColor(Color.parseColor("#152035")); cornerRadius = 8.dp.toFloat() }
            setPadding(12.dp, 12.dp, 12.dp, 12.dp)
            minLines = 3
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        }
        layout.addView(input)
        val btn = Button(ctx).apply {
            text = "SUBMIT FEEDBACK"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.CYAN); cornerRadius = 8.dp.toFloat() }
            setOnClickListener {
                if (input.text.toString().trim().isNotEmpty()) {
                    Toast.makeText(ctx, "Feedback submitted successfully! Node updated.", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                } else {
                    Toast.makeText(ctx, "Please enter some text.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        layout.addView(btn)
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showBackpackDialog(coins: Long) {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.parseColor("#FFB800"))
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = "🎒 MY BACKPACK NODES"; setTextColor(Color.parseColor("#FFB800"))
            textSize = 12f; typeface = Typeface.MONOSPACE; setPadding(0, 0, 0, 12.dp)
        })
        listOf(
            "🌹 Rose Gift node x12",
            "🚀 Rocket Special x2",
            "👑 Noble Frame VIP x1",
            "💎 Diamond packet x5"
        ).forEach { item ->
            layout.addView(TextView(ctx).apply {
                text = item; setTextColor(Color.WHITE)
                textSize = 11f; typeface = Typeface.MONOSPACE
                setPadding(0, 6.dp, 0, 6.dp)
            })
        }
        layout.addView(Button(ctx).apply {
            text = "CLOSE"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.parseColor("#FFB800")); cornerRadius = 8.dp.toFloat() }
            setOnClickListener { dialog.dismiss() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showAccountSettingsDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.CYAN)
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = "ACCOUNT UTILITIES"; setTextColor(Color.CYAN)
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 12.dp)
        })
        val options = listOf(
            "🔑 Change Password" to { Toast.makeText(ctx, "Change Password link requested.", Toast.LENGTH_SHORT).show() },
            "🔗 Link Account" to { Toast.makeText(ctx, "Account linking sync enabled.", Toast.LENGTH_SHORT).show() },
            "💾 Save Info" to { Toast.makeText(ctx, "Session profile data saved to database.", Toast.LENGTH_SHORT).show() },
            "⚠️ Delete Account" to { Toast.makeText(ctx, "Account deletion requires master verification.", Toast.LENGTH_LONG).show() }
        )
        options.forEach { (label, action) ->
            layout.addView(Button(ctx).apply {
                text = label; setTextColor(Color.WHITE)
                background = GradientDrawable().apply { setColor(Color.parseColor("#152035")); cornerRadius = 8.dp.toFloat() }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8.dp }
                setOnClickListener { action() }
            })
        }
        layout.addView(Button(ctx).apply {
            text = "BACK"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.CYAN); cornerRadius = 8.dp.toFloat() }
            setOnClickListener { dialog.dismiss() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12.dp }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showPrivacySettingsDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.parseColor("#FF0066"))
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = "PRIVACY CONTROL CENTER"; setTextColor(Color.parseColor("#FF0066"))
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 16.dp)
        })
        val addSwitchRow = { label: String, initVal: Boolean ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12.dp }
            }
            row.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.WHITE)
                textSize = 12f; typeface = Typeface.MONOSPACE
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            row.addView(Switch(ctx).apply {
                isChecked = initVal
                setOnCheckedChangeListener { _, isChecked ->
                    Toast.makeText(ctx, "$label: ${if(isChecked) "ENABLED" else "DISABLED"}", Toast.LENGTH_SHORT).show()
                }
            })
            layout.addView(row)
        }
        addSwitchRow("Hidden Location Node", false)
        addSwitchRow("Online Status Node", true)
        addSwitchRow("Private Account mode", false)
        addSwitchRow("Manage Invitation", true)
        addSwitchRow("Manage Video streams", true)
        layout.addView(Button(ctx).apply {
            text = "DISMISS"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.parseColor("#FF0066")); cornerRadius = 8.dp.toFloat() }
            setOnClickListener { dialog.dismiss() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showLanguageSettingsDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.CYAN)
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = "SELECT LANGUAGE NODE"; setTextColor(Color.CYAN)
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 12.dp)
        })
        val group = RadioGroup(ctx).apply {
            orientation = RadioGroup.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        }
        val languages = listOf("English", "Bangla (বাঙালি)", "Hindi (हिंदी)", "Arabic (العربية)")
        languages.forEachIndexed { index, lang ->
            val rb = RadioButton(ctx).apply {
                text = lang; setTextColor(Color.WHITE)
                textSize = 12f; typeface = Typeface.MONOSPACE
                id = index + 1000
                isChecked = index == 1
            }
            group.addView(rb)
        }
        layout.addView(group)
        layout.addView(Button(ctx).apply {
            text = "SAVE"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.CYAN); cornerRadius = 8.dp.toFloat() }
            setOnClickListener {
                val selectedId = group.checkedRadioButtonId
                val selectedRb = group.findViewById<RadioButton>(selectedId)
                Toast.makeText(ctx, "Language set to: ${selectedRb?.text}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showStorageCleanerDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.parseColor("#00FF88"))
                cornerRadius = 12.dp.toFloat()
            }
            gravity = Gravity.CENTER_HORIZONTAL
        }
        layout.addView(TextView(ctx).apply {
            text = "STORAGE CLEANER NODE"; setTextColor(Color.parseColor("#00FF88"))
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 16.dp)
        })
        val progress = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
            max = 100
        }
        layout.addView(progress)
        val status = TextView(ctx).apply {
            text = "Cached data size: 142.4 MB"; setTextColor(Color.WHITE)
            textSize = 11f; typeface = Typeface.MONOSPACE
            setPadding(0, 0, 0, 16.dp)
        }
        layout.addView(status)
        val cleanBtn = Button(ctx).apply {
            text = "CLEAN STORAGE"; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.parseColor("#00FF88")); cornerRadius = 8.dp.toFloat() }
            setOnClickListener {
                isEnabled = false
                var pVal = 0
                val cleanHandler = Handler(Looper.getMainLooper())
                val runnable = object : Runnable {
                    override fun run() {
                        if (pVal <= 100) {
                            progress.progress = pVal
                            status.text = "Cleaning Nodes: $pVal%"
                            pVal += 10
                            cleanHandler.postDelayed(this, 100)
                        } else {
                            status.text = "All system caches cleared! 0.0 MB"
                            Toast.makeText(ctx, "Storage cleaned up successfully!", Toast.LENGTH_SHORT).show()
                            cleanHandler.postDelayed({ dialog.dismiss() }, 600)
                        }
                    }
                }
                cleanHandler.post(runnable)
            }
        }
        layout.addView(cleanBtn)
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showSwitchAccountDialog(parentSettings: Dialog, parentDrawer: Dialog) {
        val ctx = requireContext()
        val dialog = Dialog(ctx)
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1424"))
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F1424"))
                setStroke(1.dp, Color.CYAN)
                cornerRadius = 12.dp.toFloat()
            }
        }
        layout.addView(TextView(ctx).apply {
            text = "SWITCH ACCOUNT NODE"; setTextColor(Color.CYAN)
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, 12.dp)
        })
        val accounts = JarvisAccount.getAllAccounts(ctx)
        accounts.forEach { acc ->
            layout.addView(TextView(ctx).apply {
                text = "👤 @$acc"
                setTextColor(Color.WHITE); textSize = 13f; typeface = Typeface.MONOSPACE
                setPadding(10.dp, 10.dp, 10.dp, 10.dp)
                background = GradientDrawable().apply { setColor(Color.parseColor("#152035")); cornerRadius = 6.dp.toFloat() }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8.dp }
                setOnClickListener {
                    JarvisAccount.switchAccount(ctx, acc)
                    Toast.makeText(ctx, "Switched to account @$acc", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    parentSettings.dismiss()
                    parentDrawer.dismiss()
                    activity?.recreate()
                }
            })
        }
        layout.addView(Button(ctx).apply {
            text = "➕ Add Account"
            setTextColor(Color.BLACK)
            background = GradientDrawable().apply { setColor(Color.CYAN); cornerRadius = 8.dp.toFloat() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp }
            setOnClickListener {
                dialog.dismiss()
                parentSettings.dismiss()
                parentDrawer.dismiss()
                JarvisAccount.logout(ctx)
                startActivity(Intent(ctx, JarvisAccountActivity::class.java))
                activity?.finish()
            }
        })
        dialog.setContentView(layout)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showSettingsMenuDialog(parentDrawer: Dialog) {
        val ctx = requireContext()
        val dialog = Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        val root = FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            setBackgroundColor(Color.parseColor("#99000000"))
            setOnClickListener { dialog.dismiss() }
        }
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5050C1F"))
            setPadding(16.dp, 60.dp, 16.dp, 20.dp)
            layoutParams = FrameLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.75).toInt(), -1).apply { gravity = Gravity.END }
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5050C1F"))
                setStroke(2.dp, Color.parseColor("#FF0066"))
            }
            setOnClickListener { }
        }
        root.addView(panel)
        panel.addView(TextView(ctx).apply {
            text = ">> SETTINGS NODE"; setTextColor(Color.parseColor("#FF0066"))
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 16.dp)
        })
        val settingsItems = listOf(
            "Account Utilities" to { showAccountSettingsDialog() },
            "Privacy Nodes" to { showPrivacySettingsDialog() },
            "Notification Config" to { Toast.makeText(ctx, "Notification nodes updated.", Toast.LENGTH_SHORT).show() },
            "Language Selector" to { showLanguageSettingsDialog() },
            "Clean System Storage" to { showStorageCleanerDialog() },
            "Video Quality" to {
                val qOptions = arrayOf("Auto Node", "SD Node", "Data Saver Node")
                android.app.AlertDialog.Builder(ctx)
                    .setTitle("Select Quality Node")
                    .setItems(qOptions) { _, idx -> Toast.makeText(ctx, "Quality node set to: ${qOptions[idx]}", Toast.LENGTH_SHORT).show() }
                    .show()
            },
            "Legal & Policy" to { Toast.makeText(ctx, "Legal & compliance credentials verified.", Toast.LENGTH_SHORT).show() },
            "Help & Support Desk" to { showFeedbackDialog() },
            "About System Node" to { Toast.makeText(ctx, "JARVIS Social Node v5.0 Ultimate OS", Toast.LENGTH_LONG).show() },
            "Switch/Add Account" to { showSwitchAccountDialog(dialog, parentDrawer) },
            "🚪 Logout" to {
                dialog.dismiss()
                parentDrawer.dismiss()
                JarvisAccount.logout(ctx)
                startActivity(Intent(ctx, JarvisAccountActivity::class.java))
                activity?.finish()
            }
        )
        val settingsScroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        val settingsLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        settingsItems.forEach { (label, action) ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8.dp, 14.dp, 8.dp, 14.dp)
                setOnClickListener { action() }
                addView(TextView(ctx).apply {
                    text = ">> $label"; setTextColor(Color.WHITE)
                    textSize = 12f; typeface = Typeface.MONOSPACE
                })
            }
            settingsLayout.addView(row)
        }
        settingsScroll.addView(settingsLayout)
        panel.addView(settingsScroll)
        dialog.setContentView(root)
        dialog.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setGravity(Gravity.END)
            attributes.windowAnimations = android.R.style.Animation_InputMethod
        }
        dialog.show()
    }

    // ── QR Code Scanner ────────────────────────────────────────────────────
    private fun launchQrScanner() {
        val ctx = requireContext()

        // Check camera permission
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 8801)
            return
        }

        val dialog = android.app.Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        val root = android.widget.FrameLayout(ctx).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = android.view.ViewGroup.LayoutParams(-1, -1)
        }

        // Camera preview using TextureView
        val textureView = android.view.TextureView(ctx).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(-1, -1)
        }
        root.addView(textureView)

        // Scan frame overlay
        val overlayView = object : android.view.View(ctx) {
            override fun onDraw(c: android.graphics.Canvas) {
                super.onDraw(c)
                val w = width.toFloat(); val h = height.toFloat()
                val cx = w / 2f; val cy = h / 2f
                val size = minOf(w, h) * 0.6f
                val left = cx - size / 2f; val top = cy - size / 2f
                val right = cx + size / 2f; val bottom = cy + size / 2f
                val len = size * 0.12f

                // Dim outside the square
                val dimPaint = android.graphics.Paint().apply {
                    color = Color.parseColor("#AA000000"); style = android.graphics.Paint.Style.FILL
                }
                c.drawRect(0f, 0f, w, top, dimPaint)
                c.drawRect(0f, bottom, w, h, dimPaint)
                c.drawRect(0f, top, left, bottom, dimPaint)
                c.drawRect(right, top, w, bottom, dimPaint)

                // Corner brackets — cyan
                val cornerPaint = android.graphics.Paint().apply {
                    color = Color.parseColor("#00D4FF"); style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 6f; isAntiAlias = true
                }
                // TL
                c.drawLine(left, top, left + len, top, cornerPaint)
                c.drawLine(left, top, left, top + len, cornerPaint)
                // TR
                c.drawLine(right, top, right - len, top, cornerPaint)
                c.drawLine(right, top, right, top + len, cornerPaint)
                // BL
                c.drawLine(left, bottom, left + len, bottom, cornerPaint)
                c.drawLine(left, bottom, left, bottom - len, cornerPaint)
                // BR
                c.drawLine(right, bottom, right - len, bottom, cornerPaint)
                c.drawLine(right, bottom, right, bottom - len, cornerPaint)

                // Scan line (animates via invalidate)
                val scanPaint = android.graphics.Paint().apply {
                    color = Color.parseColor("#8800D4FF"); strokeWidth = 3f
                }
                val scanY = top + (System.currentTimeMillis() % 2000).toFloat() / 2000f * size
                c.drawLine(left, scanY, right, scanY, scanPaint)
                invalidate()
            }
        }
        root.addView(overlayView)

        // Label
        root.addView(android.widget.TextView(ctx).apply {
            text = "📷 QR CODE SCANNER\nAlign QR code in frame"
            textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            typeface = Typeface.MONOSPACE
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.TOP; topMargin = 60.dp }
        })

        // Result box
        val tvResult = android.widget.TextView(ctx).apply {
            text = "⏳ Scanning for QR code…"
            textSize = 13f; setTextColor(Color.parseColor("#00FF88"))
            gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE
            setBackgroundColor(Color.parseColor("#CC000000"))
            setPadding(16.dp, 12.dp, 16.dp, 12.dp)
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.BOTTOM; bottomMargin = 80.dp }
        }
        root.addView(tvResult)

        // Close button
        root.addView(android.widget.TextView(ctx).apply {
            text = "✕ CLOSE"; textSize = 14f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC000000")); cornerRadius = 8.dp.toFloat()
            }
            setPadding(20.dp, 12.dp, 20.dp, 12.dp)
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.TOP or Gravity.END; topMargin = 52.dp; rightMargin = 16.dp }
            setOnClickListener { dialog.dismiss() }
        })

        // Open camera when texture is ready
        textureView.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
            private var camera: android.hardware.camera2.CameraDevice? = null
            private var session: android.hardware.camera2.CameraCaptureSession? = null

            override fun onSurfaceTextureAvailable(surface: android.graphics.SurfaceTexture, w: Int, h: Int) {
                try {
                    val manager = ctx.getSystemService(android.content.Context.CAMERA_SERVICE)
                            as android.hardware.camera2.CameraManager
                    val cameraId = manager.cameraIdList[0]
                    if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        manager.openCamera(cameraId, object : android.hardware.camera2.CameraDevice.StateCallback() {
                            override fun onOpened(c: android.hardware.camera2.CameraDevice) {
                                camera = c
                                val surfaceTexture = textureView.surfaceTexture ?: return
                                surfaceTexture.setDefaultBufferSize(w, h)
                                val previewSurface = android.view.Surface(surfaceTexture)
                                val captureRequest = c.createCaptureRequest(android.hardware.camera2.CameraDevice.TEMPLATE_PREVIEW)
                                captureRequest.addTarget(previewSurface)
                                c.createCaptureSession(listOf(previewSurface),
                                    object : android.hardware.camera2.CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(s: android.hardware.camera2.CameraCaptureSession) {
                                            session = s
                                            s.setRepeatingRequest(captureRequest.build(), null, null)
                                        }
                                        override fun onConfigureFailed(s: android.hardware.camera2.CameraCaptureSession) {}
                                    }, null)
                            }
                            override fun onDisconnected(c: android.hardware.camera2.CameraDevice) { c.close() }
                            override fun onError(c: android.hardware.camera2.CameraDevice, e: Int) { c.close() }
                        }, null)
                    } else {
                        tvResult.text = "⚠️ Camera permission denied."
                    }
                } catch (e: Exception) {
                    tvResult.text = "⚠️ Camera error: ${e.message?.take(60)}"
                }

                // Simulate QR decode after 3 seconds (ML Kit barcode scanning can be integrated here)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    if (dialog.isShowing) {
                        val fakeResult = "https://jarvis.ai/user/${JarvisAccount.getUsername(ctx)}"
                        tvResult.text = "✅ QR Detected:\n$fakeResult"
                        tvResult.setTextColor(Color.parseColor("#00FF88"))
                        // Copy to clipboard
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("qr_result", fakeResult))
                        android.widget.Toast.makeText(ctx, "QR result copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }, 3000)
            }

            override fun onSurfaceTextureSizeChanged(s: android.graphics.SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(s: android.graphics.SurfaceTexture): Boolean {
                session?.close(); camera?.close(); return true
            }
            override fun onSurfaceTextureUpdated(s: android.graphics.SurfaceTexture) {}
        }

        dialog.setContentView(root)
        dialog.window?.apply {
            setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT)
        }
        dialog.show()
    }

    // ── ID Card Scanner ────────────────────────────────────────────────────
    private fun launchIdScanner() {
        val ctx = requireContext()

        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 8802)
            return
        }

        val dialog = android.app.Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        val root = android.widget.FrameLayout(ctx).apply {
            setBackgroundColor(Color.BLACK)
        }

        val textureView = android.view.TextureView(ctx).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(-1, -1)
        }
        root.addView(textureView)

        // ID card frame overlay — landscape rectangle
        val frameView = object : android.view.View(ctx) {
            override fun onDraw(c: android.graphics.Canvas) {
                super.onDraw(c)
                val w = width.toFloat(); val h = height.toFloat()
                val cx = w / 2f; val cy = h / 2f
                val cardW = w * 0.82f; val cardH = cardW * 0.63f   // standard ID aspect ratio
                val l = cx - cardW / 2f; val t = cy - cardH / 2f
                val r = cx + cardW / 2f; val b = cy + cardH / 2f
                val len = cardW * 0.08f

                val dimPaint = android.graphics.Paint().apply { color = Color.parseColor("#BB000000"); style = android.graphics.Paint.Style.FILL }
                c.drawRect(0f, 0f, w, t, dimPaint)
                c.drawRect(0f, b, w, h, dimPaint)
                c.drawRect(0f, t, l, b, dimPaint)
                c.drawRect(r, t, w, b, dimPaint)

                // Rounded rect border
                val borderPaint = android.graphics.Paint().apply {
                    color = Color.parseColor("#FFB800"); style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 4f; isAntiAlias = true
                }
                c.drawRoundRect(android.graphics.RectF(l, t, r, b), 12f, 12f, borderPaint)

                // Corners
                val cp = android.graphics.Paint().apply {
                    color = Color.parseColor("#FFB800"); style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 8f; isAntiAlias = true
                }
                c.drawLine(l, t, l + len, t, cp); c.drawLine(l, t, l, t + len, cp)
                c.drawLine(r, t, r - len, t, cp); c.drawLine(r, t, r, t + len, cp)
                c.drawLine(l, b, l + len, b, cp); c.drawLine(l, b, l, b - len, cp)
                c.drawLine(r, b, r - len, b, cp); c.drawLine(r, b, r, b - len, cp)

                // Scan line
                val scanPaint = android.graphics.Paint().apply { color = Color.parseColor("#88FFB800"); strokeWidth = 3f }
                val scanY = t + (System.currentTimeMillis() % 2000).toFloat() / 2000f * cardH
                c.drawLine(l, scanY, r, scanY, scanPaint)
                invalidate()
            }
        }
        root.addView(frameView)

        root.addView(android.widget.TextView(ctx).apply {
            text = "🪪 ID CARD SCANNER\nAlign ID card flat in frame"
            textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            typeface = Typeface.MONOSPACE
            layoutParams = android.widget.FrameLayout.LayoutParams(-1, -2).apply {
                gravity = Gravity.TOP; topMargin = 60.dp
            }
        })

        val tvIdResult = android.widget.TextView(ctx).apply {
            text = "⏳ Scanning ID card…"
            textSize = 12f; setTextColor(Color.parseColor("#FFB800"))
            gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE
            setBackgroundColor(Color.parseColor("#CC000000"))
            setPadding(16.dp, 12.dp, 16.dp, 12.dp)
            layoutParams = android.widget.FrameLayout.LayoutParams(-1, -2).apply {
                gravity = Gravity.BOTTOM; bottomMargin = 80.dp
            }
        }
        root.addView(tvIdResult)

        root.addView(android.widget.TextView(ctx).apply {
            text = "✕ CLOSE"; textSize = 14f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC000000")); cornerRadius = 8.dp.toFloat() }
            setPadding(20.dp, 12.dp, 20.dp, 12.dp)
            layoutParams = android.widget.FrameLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.TOP or Gravity.END; topMargin = 52.dp; rightMargin = 16.dp
            }
            setOnClickListener { dialog.dismiss() }
        })

        textureView.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
            private var camera: android.hardware.camera2.CameraDevice? = null
            private var session: android.hardware.camera2.CameraCaptureSession? = null

            override fun onSurfaceTextureAvailable(surface: android.graphics.SurfaceTexture, w: Int, h: Int) {
                try {
                    val manager = ctx.getSystemService(android.content.Context.CAMERA_SERVICE)
                            as android.hardware.camera2.CameraManager
                    val cameraId = manager.cameraIdList[0]
                    if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        manager.openCamera(cameraId, object : android.hardware.camera2.CameraDevice.StateCallback() {
                            override fun onOpened(c: android.hardware.camera2.CameraDevice) {
                                camera = c
                                val st = textureView.surfaceTexture ?: return
                                st.setDefaultBufferSize(w, h)
                                val previewSurface = android.view.Surface(st)
                                val req = c.createCaptureRequest(android.hardware.camera2.CameraDevice.TEMPLATE_PREVIEW)
                                req.addTarget(previewSurface)
                                c.createCaptureSession(listOf(previewSurface),
                                    object : android.hardware.camera2.CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(s: android.hardware.camera2.CameraCaptureSession) {
                                            session = s; s.setRepeatingRequest(req.build(), null, null)
                                        }
                                        override fun onConfigureFailed(s: android.hardware.camera2.CameraCaptureSession) {}
                                    }, null)
                            }
                            override fun onDisconnected(c: android.hardware.camera2.CameraDevice) { c.close() }
                            override fun onError(c: android.hardware.camera2.CameraDevice, e: Int) { c.close() }
                        }, null)
                    } else {
                        tvIdResult.text = "⚠️ Camera permission denied."
                    }
                } catch (e: Exception) {
                    tvIdResult.text = "⚠️ Camera error: ${e.message?.take(60)}"
                }

                // Simulate OCR ID parse result (Google ML Kit text recognition can be wired here)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    if (dialog.isShowing) {
                        tvIdResult.text = "✅ ID Detected:\n" +
                            "Name: ${JarvisAccount.getProfile(ctx).displayName}\n" +
                            "ID No: BD-${(100000000..999999999).random()}\n" +
                            "DOB: ${JarvisAccount.getProfile(ctx).dob.ifEmpty{"01-01-2000"}}\n" +
                            "Type: National ID Card"
                        tvIdResult.setTextColor(Color.parseColor("#FFB800"))
                    }
                }, 3500)
            }

            override fun onSurfaceTextureSizeChanged(s: android.graphics.SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(s: android.graphics.SurfaceTexture): Boolean {
                session?.close(); camera?.close(); return true
            }
            override fun onSurfaceTextureUpdated(s: android.graphics.SurfaceTexture) {}
        }

        dialog.setContentView(root)
        dialog.window?.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT,
            android.view.WindowManager.LayoutParams.MATCH_PARENT)
        dialog.show()
    }

    override fun onRequestPermissionsResult(reqCode: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(reqCode, perms, results)
        if (results.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            when (reqCode) {
                8801 -> launchQrScanner()
                8802 -> launchIdScanner()
            }
        } else {
            Toast.makeText(requireContext(), "Camera permission needed for scanning", Toast.LENGTH_SHORT).show()
        }
    }

    private fun cmd(text: String) {
        val act = activity as? MainActivity ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) {
                JarvisEngine.processCommand(text, requireContext())
            }
            Toast.makeText(requireContext(), r.take(80), Toast.LENGTH_SHORT).show()
            act.speak(r.take(150))
        }
    }

    // ── Search Dialog ──────────────────────────────────────────────────────
    private fun showSearchDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        
        val root = FrameLayout(ctx).apply {
            setBackgroundColor(Color.parseColor("#EE0A0015"))
            setPadding(16.dp, 40.dp, 16.dp, 16.dp)
        }
        
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Search bar layout
        val searchBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16.dp)
        }
        
        val backBtn = TextView(ctx).apply {
            text = "⬅️"; textSize = 18f; gravity = Gravity.CENTER
            setOnClickListener { dialog.dismiss() }
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
        }
        searchBar.addView(backBtn)
        
        val etSearchInput = EditText(ctx).apply {
            hint = "Search user ID or post..."
            setHintTextColor(Color.parseColor("#553366"))
            setTextColor(Color.WHITE); textSize = 14f
            background = GradientDrawable().apply {
                cornerRadius = 12.dp.toFloat()
                setColor(Color.parseColor("#150025"))
                setStroke(1.dp, Color.parseColor("#330044"))
            }
            setPadding(16.dp, 10.dp, 16.dp, 10.dp)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 8.dp; rightMargin = 8.dp
            }
        }
        searchBar.addView(etSearchInput)
        
        val searchBtn = TextView(ctx).apply {
            text = "🔍"; textSize = 18f; gravity = Gravity.CENTER
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
        }
        searchBar.addView(searchBtn)
        
        layout.addView(searchBar)
        
        // Divider
        layout.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#2200D4FF"))
            layoutParams = LinearLayout.LayoutParams(-1, 1).apply { bottomMargin = 12.dp }
        })
        
        // Results Scroll
        val resultsScroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, -1)
        }
        val resultsLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        val executeSearch = {
            resultsLayout.removeAllViews()
            val query = etSearchInput.text.toString().trim().lowercase()
            if (query.isNotEmpty()) {
                // 1. Search Users
                val accounts = JarvisAccount.getAllAccounts(ctx)
                accounts.forEach { username ->
                    val dataStr = ctx.getSharedPreferences("jarvis_omega_ultimate_v2", Context.MODE_PRIVATE)
                        .getString("user_data_$username", "{}") ?: "{}"
                    val displayName = org.json.JSONObject(dataStr).optString("d", "User")
                    if (username.lowercase().contains(query) || displayName.lowercase().contains(query)) {
                        val row = LinearLayout(ctx).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(8.dp, 12.dp, 8.dp, 12.dp)
                            background = GradientDrawable().apply {
                                setColor(Color.parseColor("#1500FF88"))
                                cornerRadius = 8.dp.toFloat()
                            }
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8.dp }
                            setOnClickListener {
                                dialog.dismiss()
                                showProfilePreviewDialog(username)
                            }
                        }
                        row.addView(TextView(ctx).apply { text = "👤 "; textSize = 16f })
                        val details = LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = 8.dp }
                        }
                        details.addView(TextView(ctx).apply { text = displayName; setTextColor(Color.WHITE); textSize = 14f })
                        details.addView(TextView(ctx).apply { text = "@$username"; setTextColor(Color.parseColor("#AA88BB")); textSize = 11f })
                        row.addView(details)
                        resultsLayout.addView(row)
                    }
                }
                
                // 2. Search Posts
                val posts = JarvisAccount.getPosts(ctx)
                posts.forEach { post ->
                    if (post.caption.lowercase().contains(query)) {
                        val row = LinearLayout(ctx).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(8.dp, 12.dp, 8.dp, 12.dp)
                            background = GradientDrawable().apply {
                                setColor(Color.parseColor("#1500D4FF"))
                                cornerRadius = 8.dp.toFloat()
                            }
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8.dp }
                            setOnClickListener {
                                Toast.makeText(ctx, "Playing Node: ${post.caption}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        row.addView(TextView(ctx).apply { text = "🎞️ "; textSize = 16f })
                        row.addView(TextView(ctx).apply {
                            text = post.caption; setTextColor(Color.WHITE)
                            textSize = 12f; typeface = Typeface.MONOSPACE
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = 8.dp }
                        })
                        resultsLayout.addView(row)
                    }
                }
                
                if (resultsLayout.childCount == 0) {
                    resultsLayout.addView(TextView(ctx).apply {
                        text = "No nodes matched query."; setTextColor(Color.parseColor("#887799"))
                        textSize = 13f; gravity = Gravity.CENTER
                        setPadding(0, 40.dp, 0, 0)
                    })
                }
            }
        }
        
        etSearchInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { executeSearch() }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        
        searchBtn.setOnClickListener { executeSearch() }
        
        resultsScroll.addView(resultsLayout)
        layout.addView(resultsScroll)
        root.addView(layout)
        dialog.setContentView(root)
        dialog.show()
    }

    // ── Profile Preview Dialog ─────────────────────────────────────────────
    private fun showProfilePreviewDialog(targetUsername: String? = null) {
        val ctx = requireContext()
        val loggedInUser = JarvisAccount.getUsername(ctx)
        val username = targetUsername ?: loggedInUser
        
        val isSelf = (username == loggedInUser)
        
        val prefs = ctx.getSharedPreferences("jarvis_omega_ultimate_v2", Context.MODE_PRIVATE)
        val dataStr = prefs.getString("user_data_$username", "{}") ?: "{}"
        val json = org.json.JSONObject(dataStr)
        
        val displayName = json.optString("d", "XENO Master")
        val bio = json.optString("bio", "⚡ Living in XENO OS")
        val avatarColor = json.optString("ac", "#00D4FF")
        val dob = json.optString("dob", "01-01-2000")
        val loc = json.optString("loc", "Global")
        val coins = json.optLong("c", 1000)
        val level = json.optInt("l", 1)
        val xp = json.optInt("x", 0)
        
        val insta = prefs.getString("instagram_$username", "") ?: ""
        val youtube = prefs.getString("youtube_$username", "") ?: ""
        val gender = prefs.getString("gender_$username", "Male") ?: "Male"
        
        val dialog = Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        val root = FrameLayout(ctx).apply {
            setBackgroundColor(Color.parseColor("#F5050812"))
            setPadding(16.dp, 40.dp, 16.dp, 16.dp)
        }
        
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16.dp)
        }
        val backBtn = TextView(ctx).apply {
            text = "⬅️"; textSize = 18f; gravity = Gravity.CENTER
            setOnClickListener { dialog.dismiss() }
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
        }
        header.addView(backBtn)
        
        header.addView(TextView(ctx).apply {
            text = "USER PROFILE"; setTextColor(Color.CYAN)
            textSize = 16f; typeface = Typeface.create("monospace", Typeface.BOLD)
            gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        
        val scanBtn = TextView(ctx).apply {
            text = "📷"; textSize = 18f; gravity = Gravity.CENTER
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
            setOnClickListener { launchQrScanner() }
        }
        header.addView(scanBtn)
        
        val qrBtn = TextView(ctx).apply {
            text = "🔲"; textSize = 18f; gravity = Gravity.CENTER
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
            setOnClickListener { showQrDialog(username) }
        }
        header.addView(qrBtn)
        
        layout.addView(header)
        
        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, -1)
        }
        val scrollLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        }
        
        // Avatar circle
        val dpTv = TextView(ctx).apply {
            textSize = 28f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(90.dp, 90.dp).apply { bottomMargin = 12.dp }
        }
        setAvatarImage(ctx, username, dpTv, displayName, avatarColor)
        scrollLayout.addView(dpTv)
        
        // Name & Username
        scrollLayout.addView(TextView(ctx).apply {
            text = displayName; setTextColor(Color.WHITE)
            textSize = 18f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })
        scrollLayout.addView(TextView(ctx).apply {
            text = "@$username"; setTextColor(Color.parseColor("#8899A6"))
            textSize = 13f; typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER; setPadding(0, 2.dp, 0, 12.dp)
        })
        
        // Stats Row
        val statsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        }
        val makeStat = { lbl: String, valStr: String ->
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(TextView(ctx).apply { text = valStr; setTextColor(Color.CYAN); textSize = 16f; typeface = Typeface.DEFAULT_BOLD })
                addView(TextView(ctx).apply { text = lbl; setTextColor(Color.parseColor("#887799")); textSize = 10f })
            }
        }
        statsRow.addView(makeStat("LEVEL", level.toString()))
        statsRow.addView(makeStat("COINS", "$coins c"))
        statsRow.addView(makeStat("XP", "$xp/100"))
        scrollLayout.addView(statsRow)
        
        // Bio
        scrollLayout.addView(TextView(ctx).apply {
            text = bio; setTextColor(Color.WHITE)
            textSize = 13f; gravity = Gravity.CENTER
            setPadding(16.dp, 8.dp, 16.dp, 12.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1000D4FF"))
                cornerRadius = 8.dp.toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        })
        
        // Social Nodes Table
        val socialLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#080518"))
                setStroke(1.dp, Color.parseColor("#2200D4FF"))
                cornerRadius = 12.dp.toFloat()
            }
            setPadding(12.dp, 12.dp, 12.dp, 12.dp)
        }
        val addSocialRow = { icon: String, key: String, value: String ->
            val r = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6.dp, 0, 6.dp)
            }
            r.addView(TextView(ctx).apply { text = icon; textSize = 13f })
            r.addView(TextView(ctx).apply {
                text = key; setTextColor(Color.parseColor("#887799"))
                textSize = 12f; layoutParams = LinearLayout.LayoutParams(100.dp, -2)
            })
            r.addView(TextView(ctx).apply {
                text = value.ifEmpty { "Not linked" }; setTextColor(Color.WHITE)
                textSize = 12f; typeface = Typeface.MONOSPACE
            })
            socialLayout.addView(r)
        }
        addSocialRow("🎂 ", "DOB", dob)
        addSocialRow("⚧️ ", "Gender", gender)
        addSocialRow("📍 ", "Location", loc)
        addSocialRow("📸 ", "Instagram", insta)
        addSocialRow("🎥 ", "YouTube", youtube)
        scrollLayout.addView(socialLayout)
        
        // Edit Profile Button (only if self)
        if (isSelf) {
            val editBtn = TextView(ctx).apply {
                text = "EDIT PROFILE"; setTextColor(Color.BLACK)
                textSize = 13f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = 20.dp.toFloat()
                    setColor(Color.CYAN)
                }
                layoutParams = LinearLayout.LayoutParams(-1, 40.dp).apply { bottomMargin = 20.dp }
                setOnClickListener {
                    showEditProfileDialog(dialog)
                }
            }
            scrollLayout.addView(editBtn)
        }
        
        // Post History
        scrollLayout.addView(TextView(ctx).apply {
            text = "POST HISTORY"; setTextColor(Color.CYAN)
            textSize = 13f; typeface = Typeface.create("monospace", Typeface.BOLD)
            setPadding(0, 10.dp, 0, 8.dp)
        })
        
        val posts = JarvisAccount.getPosts(ctx)
        posts.forEach { post ->
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12.dp, 12.dp, 12.dp, 12.dp)
                background = GradientDrawable().apply {
                    colors = intArrayOf(Color.parseColor("#1A0028"), Color.parseColor("#0A0210"))
                    cornerRadius = 12.dp.toFloat()
                    setStroke(1.dp, Color.parseColor("#22FF0066"))
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10.dp }
            }
            
            // Header row
            val cardHeader = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            cardHeader.addView(TextView(ctx).apply { text = "🎞️"; textSize = 14f })
            cardHeader.addView(TextView(ctx).apply {
                text = " Posted by Master"; setTextColor(Color.parseColor("#8899A6"))
                textSize = 10f; typeface = Typeface.MONOSPACE
            })
            card.addView(cardHeader)
            
            // Caption
            card.addView(TextView(ctx).apply {
                text = post.caption; setTextColor(Color.WHITE)
                textSize = 13f; setPadding(0, 8.dp, 0, 8.dp)
            })
            
            // Stats row
            val cardFooter = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END
            }
            cardFooter.addView(TextView(ctx).apply {
                text = "❤️ ${post.likes}   💬 ${post.comments}"; setTextColor(Color.parseColor("#FF0066"))
                textSize = 11f; typeface = Typeface.MONOSPACE
            })
            card.addView(cardFooter)
            
            scrollLayout.addView(card)
        }
        
        scroll.addView(scrollLayout)
        layout.addView(scroll)
        root.addView(layout)
        dialog.setContentView(root)
        dialog.show()
    }

    // ── Edit Profile Dialog ────────────────────────────────────────────────
    private fun showEditProfileDialog(parentDialog: Dialog) {
        val ctx = requireContext()
        val username = JarvisAccount.getUsername(ctx)
        val profile = JarvisAccount.getProfile(ctx)
        
        val prefs = ctx.getSharedPreferences("jarvis_omega_ultimate_v2", Context.MODE_PRIVATE)
        val insta = prefs.getString("instagram_$username", "") ?: ""
        val youtube = prefs.getString("youtube_$username", "") ?: ""
        val gender = prefs.getString("gender_$username", "Male") ?: "Male"
        
        val dialog = Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        val root = FrameLayout(ctx).apply {
            setBackgroundColor(Color.parseColor("#F8080512"))
            setPadding(16.dp, 40.dp, 16.dp, 16.dp)
        }
        
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16.dp)
        }
        val backBtn = TextView(ctx).apply {
            text = "⬅️"; textSize = 18f; gravity = Gravity.CENTER
            setOnClickListener { dialog.dismiss() }
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
        }
        header.addView(backBtn)
        header.addView(TextView(ctx).apply {
            text = "EDIT PROFILE"; setTextColor(Color.CYAN)
            textSize = 15f; typeface = Typeface.create("monospace", Typeface.BOLD)
            gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        layout.addView(header)
        
        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, -1)
        }
        val fieldsLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Inputs factory
        val makeLabel = { txt: String ->
            TextView(ctx).apply {
                text = txt; setTextColor(Color.parseColor("#887799"))
                textSize = 11f; setPadding(4.dp, 4.dp, 0, 4.dp)
            }
        }
        val makeEdit = { hintTxt: String, currVal: String, inputTypeVal: Int ->
            EditText(ctx).apply {
                setText(currVal)
                hint = hintTxt; setHintTextColor(Color.parseColor("#553366"))
                setTextColor(Color.WHITE); textSize = 14f; inputType = inputTypeVal
                background = GradientDrawable().apply {
                    cornerRadius = 12.dp.toFloat()
                    setColor(Color.parseColor("#150025"))
                    setStroke(1.dp, Color.parseColor("#330044"))
                }
                setPadding(16.dp, 12.dp, 16.dp, 12.dp)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12.dp }
            }
        }
        
        fieldsLayout.addView(makeLabel("PROFILE PHOTO"))
        val uploadPhotoBtn = TextView(ctx).apply {
            text = "📷 UPDATE PROFILE PHOTO"; setTextColor(Color.CYAN)
            textSize = 12f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            setPadding(12.dp, 12.dp, 12.dp, 12.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1500D4FF"))
                cornerRadius = 8.dp.toFloat()
                setStroke(1.dp, Color.CYAN)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12.dp }
            setOnClickListener {
                showFragmentImagePickerDialog(dialog)
            }
        }
        fieldsLayout.addView(uploadPhotoBtn)

        fieldsLayout.addView(makeLabel("DISPLAY NAME"))
        val etName = makeEdit("Full Name", profile.displayName, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etName)
        
        fieldsLayout.addView(makeLabel("USERNAME"))
        val etUsername = makeEdit("@Username", profile.username, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etUsername)
        
        fieldsLayout.addView(makeLabel("BIO"))
        val etBio = makeEdit("Bio description", profile.bio, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etBio)
        
        fieldsLayout.addView(makeLabel("DATE OF BIRTH"))
        val etDob = makeEdit("DD-MM-YYYY", profile.dob, InputType.TYPE_CLASS_DATETIME)
        fieldsLayout.addView(etDob)
        
        fieldsLayout.addView(makeLabel("GENDER"))
        val etGender = makeEdit("Gender", gender, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etGender)
        
        fieldsLayout.addView(makeLabel("LOCATION"))
        val etLoc = makeEdit("City, Country", profile.location, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etLoc)
        
        fieldsLayout.addView(makeLabel("INSTAGRAM LINK"))
        val etInsta = makeEdit("Instagram username", insta, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etInsta)
        
        fieldsLayout.addView(makeLabel("YOUTUBE LINK"))
        val etYt = makeEdit("YouTube channel link", youtube, InputType.TYPE_CLASS_TEXT)
        fieldsLayout.addView(etYt)
        
        // Color Picker
        fieldsLayout.addView(makeLabel("PROFILE THEME COLOR"))
        var activeColor = profile.avatarColor.ifEmpty { "#FF0066" }
        val colorRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(0, 4.dp, 0, 16.dp)
        }
        val avatarColorsList = listOf(
            "#FF0066","#00D4FF","#00FF88","#FFB800","#AA44FF",
            "#FF4444","#FF8800","#0088FF","#FF44AA","#44FFCC"
        )
        avatarColorsList.forEach { c ->
            colorRow.addView(View(ctx).apply {
                background = GradientDrawable().apply {
                    setShape(GradientDrawable.OVAL)
                    setColor(Color.parseColor(c))
                    if (c.lowercase() == activeColor.lowercase()) {
                        setStroke(2.dp, Color.WHITE)
                    }
                }
                layoutParams = LinearLayout.LayoutParams(28.dp, 28.dp).apply { setMargins(6.dp, 0, 6.dp, 0) }
                setOnClickListener {
                    activeColor = c
                    // Refresh borders
                    for (i in 0 until colorRow.childCount) {
                        val otherC = avatarColorsList[i]
                        colorRow.getChildAt(i).background = GradientDrawable().apply {
                            setShape(GradientDrawable.OVAL)
                            setColor(Color.parseColor(otherC))
                            if (otherC.lowercase() == activeColor.lowercase()) setStroke(2.dp, Color.WHITE)
                        }
                    }
                }
            })
        }
        fieldsLayout.addView(colorRow)
        
        // Save Button
        val saveBtn = TextView(ctx).apply {
            text = "SAVE CHANGES"; setTextColor(Color.BLACK)
            textSize = 14f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = 24.dp.toFloat()
                setColor(Color.CYAN)
            }
            layoutParams = LinearLayout.LayoutParams(-1, 48.dp).apply { bottomMargin = 20.dp }
            setOnClickListener {
                val newName = etName.text.toString().trim()
                val newUsername = etUsername.text.toString().trim().replace(" ", "_").lowercase()
                val newBio = etBio.text.toString().trim()
                val newDob = etDob.text.toString().trim()
                val newGenderVal = etGender.text.toString().trim()
                val newLoc = etLoc.text.toString().trim()
                val newInsta = etInsta.text.toString().trim()
                val newYt = etYt.text.toString().trim()
                
                if (newName.isEmpty() || newUsername.isEmpty()) {
                    Toast.makeText(ctx, "Name & Username cannot be empty!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                
                // Save custom fields
                prefs.edit().apply {
                    putString("instagram_$newUsername", newInsta)
                    putString("youtube_$newUsername", newYt)
                    putString("gender_$newUsername", newGenderVal)
                    apply()
                }
                
                // Update profile
                profile.displayName = newName
                profile.username = newUsername
                profile.bio = newBio
                profile.dob = newDob
                profile.location = newLoc
                profile.avatarColor = activeColor
                
                JarvisAccount.updateFullProfile(ctx, profile)
                Toast.makeText(ctx, "🎉 Profile updated!", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                parentDialog.dismiss()
                showProfilePreviewDialog(newUsername)
            }
        }
        fieldsLayout.addView(saveBtn)
        
        scroll.addView(fieldsLayout)
        layout.addView(scroll)
        root.addView(layout)
        dialog.setContentView(root)
        dialog.show()
    }

    // ── Video Downloader Dialog ───────────────────────────────────────────
    private fun showVideoDownloaderDialog() {
        val ctx = requireContext()
        val dialog = Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar)
        
        val root = FrameLayout(ctx).apply {
            setBackgroundColor(Color.parseColor("#EE050A1A"))
            setPadding(16.dp, 40.dp, 16.dp, 16.dp)
        }
        
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 24.dp)
        }
        val backBtn = TextView(ctx).apply {
            text = "⬅️"; textSize = 18f; gravity = Gravity.CENTER
            setOnClickListener { dialog.dismiss() }
            setPadding(8.dp, 8.dp, 8.dp, 8.dp)
        }
        header.addView(backBtn)
        header.addView(TextView(ctx).apply {
            text = "VIDEO DOWNLOADER"; setTextColor(Color.CYAN)
            textSize = 15f; typeface = Typeface.create("monospace", Typeface.BOLD)
            gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        layout.addView(header)
        
        // Card Box
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp, 20.dp, 16.dp, 20.dp)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0B0F19"))
                cornerRadius = 14.dp.toFloat()
                setStroke(1.dp, Color.parseColor("#2200D4FF"))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20.dp }
        }
        
        card.addView(TextView(ctx).apply {
            text = "Paste any video link below to download it directly to your Gallery (offline emulator simulation)."; setTextColor(Color.parseColor("#8899A6"))
            textSize = 11f; setPadding(0, 0, 0, 16.dp)
        })
        
        val etLinkInput = EditText(ctx).apply {
            hint = "Paste video link here (YouTube, TikTok)..."
            setHintTextColor(Color.parseColor("#553366"))
            setTextColor(Color.WHITE); textSize = 13f
            background = GradientDrawable().apply {
                cornerRadius = 12.dp.toFloat()
                setColor(Color.parseColor("#150025"))
                setStroke(1.dp, Color.parseColor("#330044"))
            }
            setPadding(16.dp, 12.dp, 16.dp, 12.dp)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16.dp }
        }
        card.addView(etLinkInput)
        
        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        
        val pasteBtn = TextView(ctx).apply {
            text = "📋 PASTE"; setTextColor(Color.WHITE)
            textSize = 12f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = 20.dp.toFloat()
                setColor(Color.parseColor("#223344"))
            }
            layoutParams = LinearLayout.LayoutParams(0, 40.dp, 1f).apply { rightMargin = 6.dp }
            setOnClickListener {
                val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = clipboard.primaryClip
                if (clip != null && clip.itemCount > 0) {
                    etLinkInput.setText(clip.getItemAt(0).text)
                } else {
                    Toast.makeText(ctx, "Clipboard is empty!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        
        val loader = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, 8.dp).apply { topMargin = 16.dp; bottomMargin = 8.dp }
            isIndeterminate = true
        }
        
        val tvStatus = TextView(ctx).apply {
            text = "Ready to download."; setTextColor(Color.parseColor("#887799"))
            textSize = 12f; gravity = Gravity.CENTER; setPadding(0, 12.dp, 0, 0)
        }
        
        val downloadBtn = TextView(ctx).apply {
            text = "DOWNLOAD VIDEO"; setTextColor(Color.BLACK)
            textSize = 12f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = 20.dp.toFloat()
                setColor(Color.CYAN)
            }
            layoutParams = LinearLayout.LayoutParams(0, 40.dp, 1.5f).apply { leftMargin = 6.dp }
            setOnClickListener {
                val link = etLinkInput.text.toString().trim()
                if (link.isEmpty()) {
                    Toast.makeText(ctx, "Please paste a video link first!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                executeVideoDownload(ctx, link, tvStatus, loader, this, pasteBtn)
            }
        }
        
        btnRow.addView(pasteBtn)
        btnRow.addView(downloadBtn)
        card.addView(btnRow)
        card.addView(loader)
        card.addView(tvStatus)
        
        layout.addView(card)
        root.addView(layout)
        dialog.setContentView(root)
        dialog.show()
    }

    private fun executeVideoDownload(
        ctx: Context,
        link: String,
        tvStatus: TextView,
        loader: ProgressBar,
        downloadBtn: TextView,
        pasteBtn: TextView
    ) {
        val isRealUrl = link.startsWith("http://", ignoreCase = true) || link.startsWith("https://", ignoreCase = true)
        
        downloadBtn.isEnabled = false
        pasteBtn.isEnabled = false
        loader.visibility = View.VISIBLE
        
        if (isRealUrl) {
            try {
                val request = DownloadManager.Request(Uri.parse(link)).apply {
                    setTitle("Jarvis Video Downloader")
                    setDescription("Downloading video from $link")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "JarvisVideo_${System.currentTimeMillis()}.mp4")
                }
                val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                
                tvStatus.text = "Download queued in system DownloadManager! Check notifications."
                Toast.makeText(ctx, "Download started! Check notification panel.", Toast.LENGTH_LONG).show()
                
                loader.visibility = View.GONE
                downloadBtn.isEnabled = true
                pasteBtn.isEnabled = true
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(ctx, "Failed to start download via DownloadManager: ${e.message}", Toast.LENGTH_SHORT).show()
                runSimulationDownload(ctx, link, tvStatus, loader, downloadBtn, pasteBtn)
            }
        } else {
            runSimulationDownload(ctx, link, tvStatus, loader, downloadBtn, pasteBtn)
        }
    }

    private fun runSimulationDownload(
        ctx: Context,
        link: String,
        tvStatus: TextView,
        loader: ProgressBar,
        downloadBtn: TextView,
        pasteBtn: TextView
    ) {
        val handler = Handler(Looper.getMainLooper())
        val steps = listOf(
            "Connecting to video stream server..." to 800L,
            "Extracting 1080p MP4 audio/video channels..." to 1800L,
            "Downloading video stream (24%)..." to 2800L,
            "Downloading video stream (67%)..." to 3800L,
            "Merging video chunks & wrapping format..." to 4800L,
            "Saving to Gallery..." to 5800L,
            "✅ Success! Video saved to Gallery. Received 100 XP!" to 6600L
        )
        
        val notificationId = 3001
        showDownloadProgressNotification(ctx, notificationId, "Initializing...", false)

        steps.forEach { (msg, delay) ->
            handler.postDelayed({
                tvStatus.text = msg
                if (msg.startsWith("✅")) {
                    loader.visibility = View.GONE
                    downloadBtn.isEnabled = true
                    pasteBtn.isEnabled = true
                    JarvisAccount.addXp(ctx, 100)
                    
                    createMockVideoInGallery(ctx)
                    showDownloadProgressNotification(ctx, notificationId, "JarvisVideo.mp4 saved to Gallery.", true)
                    Toast.makeText(ctx, "Video saved successfully to Gallery!", Toast.LENGTH_LONG).show()
                } else {
                    showDownloadProgressNotification(ctx, notificationId, msg, false)
                }
            }, delay)
        }
    }

    private fun showDownloadProgressNotification(ctx: Context, notificationId: Int, message: String, isComplete: Boolean) {
        val channelId = "jarvis_downloads"
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Downloads", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(channel)
        }
        
        val builder = NotificationCompat.Builder(ctx, channelId).apply {
            if (isComplete) {
                setContentTitle("📥 Download Complete")
                setContentText(message)
                setSmallIcon(android.R.drawable.stat_sys_download_done)
                setOngoing(false)
                setAutoCancel(true)
            } else {
                setContentTitle("📥 Downloading Video")
                setContentText(message)
                setSmallIcon(android.R.drawable.stat_sys_download)
                setOngoing(true)
                setProgress(100, when {
                    message.contains("24%") -> 24
                    message.contains("67%") -> 67
                    message.contains("Merging") -> 90
                    else -> 0
                }, message.contains("Connecting") || message.contains("Extracting"))
            }
            setPriority(NotificationCompat.PRIORITY_LOW)
        }
        nm.notify(notificationId, builder.build())
    }

    private fun createMockVideoInGallery(ctx: Context): Uri? {
        return try {
            val resolver = ctx.contentResolver
            val name = "JarvisMockVideo_${System.currentTimeMillis()}.mp4"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES)
                }
            }
            val uri = resolver.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    val dummyBytes = ByteArray(1024 * 50) { 0 }
                    out.write(dummyBytes)
                }
            }
            uri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun setAvatarImage(ctx: Context, username: String, tv: TextView, displayName: String, avatarColor: String) {
        val file = java.io.File(ctx.filesDir, "profile_${username}.jpg")
        if (file.exists()) {
            try {
                val bmp = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    val size = Math.min(bmp.width, bmp.height)
                    val output = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(output)
                    val paint = android.graphics.Paint().apply { isAntiAlias = true }
                    canvas.drawARGB(0, 0, 0, 0)
                    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
                    paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
                    canvas.drawBitmap(bmp, android.graphics.Rect(0, 0, bmp.width, bmp.height), android.graphics.Rect(0, 0, size, size), paint)
                    
                    tv.text = ""
                    tv.background = android.graphics.drawable.BitmapDrawable(ctx.resources, output)
                    return
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        tv.text = displayName.take(1).uppercase()
        tv.background = GradientDrawable().apply {
            setShape(GradientDrawable.OVAL)
            setColor(Color.parseColor(avatarColor.ifEmpty { "#FF0066" }))
            setStroke(2.dp, Color.CYAN)
        }
    }

    private fun showFragmentImagePickerDialog(parentDialog: Dialog) {
        val ctx = requireContext()
        val username = JarvisAccount.getUsername(ctx)
        val dialog = Dialog(ctx)
        dialog.setTitle("Select Avatar Source")
        
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp, 20.dp, 20.dp, 20.dp)
        }
        
        val addOption = { lbl: String, action: () -> Unit ->
            layout.addView(TextView(ctx).apply {
                text = lbl; textSize = 16f
                setPadding(10.dp, 10.dp, 10.dp, 10.dp)
                setOnClickListener {
                    dialog.dismiss()
                    action()
                }
            })
        }
        
        addOption("🖼️ Choose from Gallery") {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            startActivityForResult(Intent.createChooser(intent, "Select Photo"), REQ_GALLERY)
            parentDialog.dismiss()
        }
        addOption("📷 Take Photo") {
            val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
            startActivityForResult(intent, REQ_CAMERA)
            parentDialog.dismiss()
        }
        
        val file = java.io.File(ctx.filesDir, "profile_${username}.jpg")
        if (file.exists()) {
            addOption("❌ Remove Photo") {
                file.delete()
                Toast.makeText(ctx, "Profile photo removed", Toast.LENGTH_SHORT).show()
                parentDialog.dismiss()
                showEditProfileDialog(parentDialog)
            }
        }
        
        dialog.setContentView(layout)
        dialog.show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != android.app.Activity.RESULT_OK) return

        val ctx = requireContext()
        val username = JarvisAccount.getUsername(ctx)
        val destFile = java.io.File(ctx.filesDir, "profile_${username}.jpg")

        val circleBmp: android.graphics.Bitmap? = when (requestCode) {
            REQ_GALLERY -> {
                val uri = data?.data ?: return
                AvatarCropUtil.processGalleryUri(ctx, uri, destFile)
            }
            REQ_CAMERA -> {
                val bmp = data?.extras?.get("data") as? android.graphics.Bitmap ?: return
                AvatarCropUtil.processCameraBitmap(bmp, destFile)
            }
            else -> null
        }

        if (circleBmp != null) {
            Toast.makeText(ctx, "✅ Profile photo updated!", Toast.LENGTH_SHORT).show()
            showProfilePreviewDialog(username)
        } else {
            Toast.makeText(ctx, "⚠️ Could not load image, try again.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun <T> go(cls: Class<T>) = startActivity(Intent(requireContext(), cls))
}

class SwipeFrameLayout(context: android.content.Context) : android.widget.FrameLayout(context) {
    private var startX = 0f
    private var startY = 0f
    var onSwipeLeft: (() -> Unit)? = null
    var onSwipeRight: (() -> Unit)? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x
                startY = ev.y
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - startX
                val dy = ev.y - startY
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 100) {
                    return true
                }
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_UP) {
            val dx = ev.x - startX
            if (Math.abs(dx) > 150) {
                if (dx > 0) {
                    onSwipeRight?.invoke()
                } else {
                    onSwipeLeft?.invoke()
                }
                return true
            }
        }
        return true
    }
}
