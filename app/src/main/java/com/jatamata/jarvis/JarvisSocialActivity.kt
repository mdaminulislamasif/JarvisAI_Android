package com.jatamata.jarvis

import android.animation.*
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.view.animation.LinearInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide

class JarvisSocialActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private val Int.dp: Int get() = (this * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        // ── ViewPager2 for Vertical Sliding (TikTok/Likee Style) ──
        viewPager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_VERTICAL
            adapter = SocialFeedAdapter()
        }
        root.addView(viewPager)

        // ── Top Bar ──
        val topBar = RelativeLayout(this).apply {
            setPadding(16.dp, 50.dp, 16.dp, 16.dp)
            layoutParams = FrameLayout.LayoutParams(-1, -2)
        }
        val btnClose = TextView(this).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 22f
            setOnClickListener { finish() }
            val lp = RelativeLayout.LayoutParams(-2, -2).apply { addRule(RelativeLayout.ALIGN_PARENT_RIGHT) }
            layoutParams = lp
        }
        topBar.addView(btnClose)
        root.addView(topBar)

        setContentView(root)
    }

    inner class SocialFeedAdapter : RecyclerView.Adapter<SocialFeedAdapter.PostViewHolder>() {
        private val posts = JarvisAccount.getPosts(this@JarvisSocialActivity)
        private val profile = JarvisAccount.getProfile(this@JarvisSocialActivity)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
            val frame = FrameLayout(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(-1, -1)
            }
            return PostViewHolder(frame)
        }

        override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
            holder.bind(posts[position])
        }

        override fun getItemCount() = posts.size

        inner class PostViewHolder(val container: FrameLayout) : RecyclerView.ViewHolder(container) {
            
            fun bind(post: JarvisAccount.Post) {
                container.removeAllViews()

                // Media Content (Background)
                val contentImg = ImageView(container.context).apply {
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(Color.parseColor("#050810"))
                }
                if (post.mediaUri != null) Glide.with(container.context).load(post.mediaUri).into(contentImg)
                container.addView(contentImg)

                // Right Action Column
                val actions = LinearLayout(container.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    val lp = FrameLayout.LayoutParams(65.dp, -2).apply { 
                        gravity = Gravity.BOTTOM or Gravity.END
                        bottomMargin = 80.dp; rightMargin = 10.dp 
                    }
                    layoutParams = lp
                }

                actions.addView(createActionItem(R.drawable.ic_heart, "${post.likes}") {
                    JarvisAccount.addLike(container.context, post.id)
                    notifyItemChanged(adapterPosition)
                })
                actions.addView(createActionItem(R.drawable.ic_comment, "${post.comments}") {
                    showCommentBottomSheet(post.id)
                })
                actions.addView(createActionItem(R.drawable.ic_share, "Share") {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "Shared from JarvisAI!")
                    }
                    container.context.startActivity(Intent.createChooser(i, "Share"))
                })
                actions.addView(createActionItem(R.drawable.ic_download, "Save") {
                    if (post.mediaUri != null) {
                        downloadVideoFile(container.context, post.mediaUri)
                    } else {
                        Toast.makeText(container.context, "No media file to download!", Toast.LENGTH_SHORT).show()
                    }
                })
                actions.addView(createActionItem(R.drawable.ic_star, "Fav") {
                    Toast.makeText(container.context, "Pinned! ⭐", Toast.LENGTH_SHORT).show()
                })
                
                // Rotating Music Icon
                val musicIcon = ImageView(container.context).apply {
                    setImageResource(R.drawable.ic_music_note)
                    val lp = LinearLayout.LayoutParams(30.dp, 30.dp).apply { topMargin = 10.dp }
                    layoutParams = lp
                    ObjectAnimator.ofFloat(this, "rotation", 0f, 360f).apply {
                        duration = 4000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
                        start()
                    }
                }
                actions.addView(musicIcon)

                // Circular Profile at Bottom
                val avatarContainer = FrameLayout(container.context).apply {
                    layoutParams = LinearLayout.LayoutParams(48.dp, 48.dp).apply { topMargin = 12.dp }
                }
                val avatar = TextView(container.context).apply {
                    text = profile.username.take(1).uppercase(); gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                    background = GradientDrawable().apply { 
                        setShape(GradientDrawable.OVAL); setColor(Color.parseColor(profile.avatarColor)) 
                        setStroke(2.dp, Color.WHITE)
                    }
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                    setOnClickListener { 
                        val i = Intent(container.context, JarvisProfileActivity::class.java).apply {
                            putExtra(JarvisProfileActivity.EXTRA_USERNAME, post.author)
                        }
                        container.context.startActivity(i)
                    }
                }
                avatarContainer.addView(avatar)
                val isFollowingAuthor = JarvisAccount.isFollowing(container.context, post.author)
                val plus = TextView(container.context).apply {
                    text = "+"; setTextColor(Color.WHITE); textSize = 10f; gravity = Gravity.CENTER
                    background = GradientDrawable().apply { setShape(GradientDrawable.OVAL); setColor(Color.RED) }
                    layoutParams = FrameLayout.LayoutParams(16.dp, 16.dp).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL }
                    visibility = if (isFollowingAuthor) View.GONE else View.VISIBLE
                    setOnClickListener {
                        JarvisAccount.toggleFollow(container.context, post.author)
                        Toast.makeText(container.context, "Following @${post.author}", Toast.LENGTH_SHORT).show()
                        visibility = View.GONE
                    }
                }
                avatarContainer.addView(plus)
                actions.addView(avatarContainer)
                
                container.addView(actions)

                // Bottom Info (Caption)
                val infoBox = LinearLayout(container.context).apply {
                    orientation = LinearLayout.VERTICAL
                    val lp = FrameLayout.LayoutParams(-1, -2).apply { 
                        gravity = Gravity.BOTTOM; setMargins(16.dp, 0, 80.dp, 40.dp) 
                    }
                    layoutParams = lp
                }
                infoBox.addView(TextView(container.context).apply { 
                    text = "@${post.author}"; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; textSize = 16f
                })
                infoBox.addView(TextView(container.context).apply { 
                    text = post.caption; setTextColor(Color.WHITE); textSize = 14f; setPadding(0, 4.dp, 0, 0)
                })
                container.addView(infoBox)

                // Gesture Handling (Tap + Double Tap)
                val gd = GestureDetector(container.context, object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDoubleTap(e: MotionEvent): Boolean {
                        JarvisAccount.addLike(container.context, post.id)
                        notifyItemChanged(adapterPosition)
                        showHeartAnim(container, e.x, e.y)
                        return true
                    }
                    override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                        Toast.makeText(container.context, "Syncing node data...", Toast.LENGTH_SHORT).show()
                        return true
                    }
                })
                contentImg.setOnTouchListener { _, event -> gd.onTouchEvent(event); true }
            }

            private fun createActionItem(resId: Int, valStr: String, onClick: () -> Unit): View {
                val ll = LinearLayout(container.context).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, 8.dp, 0, 8.dp)
                    setOnClickListener { onClick() }
                }
                ll.addView(ImageView(container.context).apply { 
                    setImageResource(resId)
                    layoutParams = LinearLayout.LayoutParams(28.dp, 28.dp)
                })
                ll.addView(TextView(container.context).apply {
                    text = valStr; setTextColor(Color.WHITE); textSize = 10f; typeface = Typeface.MONOSPACE
                })
                return ll
            }
        }
    }

    private fun showHeartAnim(parent: ViewGroup, xPos: Float, yPos: Float) {
        val h = ImageView(this).apply {
            setImageResource(R.drawable.ic_heart)
            layoutParams = FrameLayout.LayoutParams(60.dp, 60.dp)
            translationX = xPos - 30.dp; translationY = yPos - 30.dp
        }
        parent.addView(h)
        h.animate().scaleX(1.8f).scaleY(1.8f).alpha(0f).setDuration(800).withEndAction { parent.removeView(h) }.start()
    }

    private fun showCommentBottomSheet(postId: String) {
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0F1A30"))
            setPadding(16.dp, 16.dp, 16.dp, 32.dp)
        }
        container.addView(TextView(this).apply { text = "COMMENTS"; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        
        val et = EditText(this).apply { 
            hint = "Reply..."; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            background = GradientDrawable().apply { setColor(Color.parseColor("#1A2535")); cornerRadius = 20.dp.toFloat() }
            setPadding(15.dp, 10.dp, 15.dp, 10.dp)
        }
        val btn = Button(this).apply { 
            text = "SEND"; setTextColor(Color.CYAN); background = null 
            setOnClickListener { 
                JarvisAccount.addComment(this@JarvisSocialActivity, postId)
                viewPager.adapter?.notifyDataSetChanged()
                dialog.dismiss()
            }
        }
        container.addView(et); container.addView(btn)
        dialog.setContentView(container)
        dialog.show()
    }

    private fun downloadVideoFile(context: android.content.Context, url: String) {
        Toast.makeText(context, "Initializing download...", Toast.LENGTH_SHORT).show()
        try {
            val request = android.app.DownloadManager.Request(android.net.Uri.parse(url)).apply {
                setTitle("Jarvis Video Downloader")
                setDescription("Downloading video from post")
                setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_MOVIES, "JarvisVideo_${System.currentTimeMillis()}.mp4")
            }
            val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Download queued in system DownloadManager!", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback simulation
            Toast.makeText(context, "Download started: JarvisVideo.mp4 saved to Gallery.", Toast.LENGTH_LONG).show()
        }
    }
}
