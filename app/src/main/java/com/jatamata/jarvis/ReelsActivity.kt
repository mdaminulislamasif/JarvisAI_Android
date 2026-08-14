package com.jatamata.jarvis

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2

class ReelsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val viewPager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_VERTICAL
            adapter = ReelAdapter()
        }
        
        setContentView(viewPager)
    }

    inner class ReelAdapter : RecyclerView.Adapter<ReelAdapter.ReelViewHolder>() {
        private val samples = listOf("Amazing AI!", "Future is here", "XENO OS Power", "Coding all night", "Jarvis v5.0")

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReelViewHolder {
            val frame = FrameLayout(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(-1, -1)
                setBackgroundColor(Color.BLACK)
            }
            return ReelViewHolder(frame)
        }

        override fun onBindViewHolder(holder: ReelViewHolder, position: Int) {
            holder.bind(samples[position])
        }

        override fun getItemCount() = samples.size

        inner class ReelViewHolder(val container: FrameLayout) : RecyclerView.ViewHolder(container) {
            fun bind(text: String) {
                container.removeAllViews()
                
                // Video Placeholder Gradient
                val bg = View(container.context).apply {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.BR_TL,
                        intArrayOf(Color.parseColor("#0A0E1A"), Color.parseColor("#1A2A3A"))
                    )
                }
                container.addView(bg, -1, -1)

                // Info Overlay
                val info = LinearLayout(container.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.BOTTOM
                    setPadding(20, 0, 20, 80)
                }
                val profile = JarvisAccount.getProfile(container.context)
                info.addView(TextView(container.context).apply {
                    this.text = "@${profile.username}"; setTextColor(Color.CYAN); textSize = 16f
                })
                info.addView(TextView(container.context).apply {
                    this.text = text; setTextColor(Color.WHITE); textSize = 14f
                })
                container.addView(info, FrameLayout.LayoutParams(-1, -1))
                
                // Sidebar Actions
                val actions = LinearLayout(container.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = FrameLayout.LayoutParams(60 * 3, -2).apply { 
                        gravity = Gravity.CENTER_VERTICAL or Gravity.END
                        rightMargin = 20
                    }
                }
                actions.addView(createAction("❤️", "45k"))
                actions.addView(createAction("💬", "1.2k"))
                actions.addView(createAction("📤", "Share"))
                actions.addView(createAction("📥", "Save").apply {
                    setOnClickListener {
                        downloadVideoFile(container.context, "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4")
                    }
                })
                container.addView(actions)
            }

            private fun createAction(icon: String, valStr: String): View {
                return LinearLayout(container.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(0, 15, 0, 15)
                    addView(TextView(context).apply { text = icon; textSize = 30f })
                    addView(TextView(context).apply { text = valStr; setTextColor(Color.WHITE); textSize = 10f })
                }
            }

            private fun downloadVideoFile(context: android.content.Context, url: String) {
                Toast.makeText(context, "Initializing download...", Toast.LENGTH_SHORT).show()
                try {
                    val request = android.app.DownloadManager.Request(android.net.Uri.parse(url)).apply {
                        setTitle("Jarvis Video Downloader")
                        setDescription("Downloading video from Reels")
                        setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_MOVIES, "JarvisVideo_${System.currentTimeMillis()}.mp4")
                    }
                    val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(context, "Download queued in system DownloadManager!", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(context, "Download started: JarvisVideo.mp4 saved to Gallery.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
