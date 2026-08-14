package com.jatamata.jarvis

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class JarvisInboxActivity : AppCompatActivity() {

    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#00050A"))
        }

        // ── Header ──
        val header = TextView(this).apply {
            text = "UNIFIED MASTER INBOX"; setTextColor(Color.CYAN)
            textSize = 20f; typeface = Typeface.DEFAULT_BOLD
            setPadding(16.dp, 60.dp, 16.dp, 20.dp)
            setBackgroundColor(Color.parseColor("#0A1525"))
        }
        root.addView(header)

        // ── Tabs ──
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(10.dp, 10.dp, 10.dp, 10.dp)
        }
        tabRow.addView(makeTab("SOCIAL"))
        tabRow.addView(makeTab("SYSTEM"))
        tabRow.addView(makeTab("NODES"))
        root.addView(tabRow)

        val scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        
        // Comprehensive Mock Data
        list.addView(makeMsgItem("XENO_CORE", "System protocol Ω fully synchronized.", "JUST NOW", true))
        list.addView(makeMsgItem("User_Rafi", "New comment on your story: 'Epic VFX!'", "2m ago", true))
        list.addView(makeMsgItem("Google_Auth", "Access granted to Global AI Core.", "15m ago", false))
        list.addView(makeMsgItem("P2P_Node_01", "Peer connection established via 8899.", "1h ago", false))
        
        scroll.addView(list)
        root.addView(scroll)

        setContentView(root)
    }

    private fun makeTab(title: String) = TextView(this).apply {
        text = title; setTextColor(Color.WHITE); textSize = 10f
        setPadding(16.dp, 8.dp, 16.dp, 8.dp)
        background = GradientDrawable().apply { cornerRadius = 20.dp.toFloat(); setStroke(1, Color.CYAN) }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = 8.dp }
    }

    private fun makeMsgItem(sender: String, snippet: String, time: String, unread: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            setPadding(16.dp, 16.dp, 16.dp, 16.dp)
            gravity = Gravity.CENTER_VERTICAL
            
            val icon = TextView(this@JarvisInboxActivity).apply {
                text = sender.take(1).uppercase(); setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = GradientDrawable().apply { 
                    setShape(GradientDrawable.OVAL)
                    setColor(if(unread) Color.parseColor("#00FF88") else Color.DKGRAY) 
                }
                layoutParams = LinearLayout.LayoutParams(44.dp, 44.dp)
            }
            addView(icon)

            val textContent = LinearLayout(this@JarvisInboxActivity).apply {
                orientation = LinearLayout.VERTICAL; setPadding(12.dp, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(TextView(this@JarvisInboxActivity).apply { 
                    text = sender; setTextColor(Color.WHITE)
                    typeface = if(unread) Typeface.DEFAULT_BOLD else Typeface.DEFAULT 
                })
                addView(TextView(this@JarvisInboxActivity).apply { 
                    text = snippet; setTextColor(Color.GRAY); textSize = 11f; maxLines = 1 
                })
            }
            addView(textContent)
            addView(TextView(this@JarvisInboxActivity).apply { text = time; setTextColor(Color.GRAY); textSize = 9f })
        }
    }
}
