package com.jatamata.jarvis

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object JarvisEngine {
    private const val PREFS_NAME = "jarvis_core_master_v5"
    var userName: String = "Master"
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun loadMemory(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        userName = prefs.getString("user_name", "Master") ?: "Master"
    }

    fun clearMemory(ctx: Context) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        userName = "Master"
    }

    private suspend fun askGlobalAI(prompt: String): String = withContext(Dispatchers.IO) {
        val encodedPrompt = Uri.encode(prompt)
        
        // Priority 1: Google Gemini Flash (Using User's Master Key)
        val masterKey = BuildConfig.GEMINI_API_KEY
        if (masterKey.isNotBlank() && masterKey != "null") {
            try {
                val geminiUrl = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$masterKey"
                val body = JSONObject().put("contents", listOf(JSONObject().put("parts", listOf(JSONObject().put("text", "You are XENO MASTER AI. Be concise and high-tech. Task: $prompt")))))
                val request = Request.Builder().url(geminiUrl).post(body.toString().toRequestBody("application/json".toMediaType())).build()
                val response = client.newCall(request).execute()
                val json = JSONObject(response.body?.string() ?: "{}")
                val text = json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                if (text.isNotBlank()) return@withContext text
            } catch (e: Exception) { Log.w("JARVIS_ENGINE", "Master Key Limit/Error. Rotating to Secondary Nodes...") }
        }

        // Priority 2: High-Performance Llama-3 Node (Pollinations)
        try {
            val url = "https://text.pollinations.ai/$encodedPrompt?model=llama&system=You are XENO MASTER AI. Be concise, futuristic and highly intelligent."
            val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            val response = client.newCall(request).execute()
            val result = response.body?.string() ?: ""
            if (result.isNotBlank() && !result.contains("error", true)) return@withContext result
        } catch (e: Exception) { Log.e("JARVIS_ENGINE", "Node 1 Offline") }

        // Priority 3: Secondary Neural Link (Hercai)
        try {
            val fallbackUrl = "https://hercai.onrender.com/v3/hercai?question=$encodedPrompt"
            val fallbackReq = Request.Builder().url(fallbackUrl).build()
            val fallbackRes = client.newCall(fallbackReq).execute()
            val fallbackJson = JSONObject(fallbackRes.body?.string() ?: "{}")
            val reply = fallbackJson.optString("reply", "")
            if (reply.isNotBlank()) return@withContext reply
        } catch (e: Exception) { Log.e("JARVIS_ENGINE", "Node 2 Offline") }

        // Priority 4: Emergency Backup Node
        try {
            val emergencyUrl = "https://api.simsimi.vn/v2/simsimi?text=$encodedPrompt&lc=en"
            val request = Request.Builder().url(emergencyUrl).build()
            val response = client.newCall(request).execute()
            val json = JSONObject(response.body?.string() ?: "{}")
            val message = json.optString("message", "")
            if (message.isNotBlank()) return@withContext message
        } catch (e: Exception) { Log.e("JARVIS_ENGINE", "Node 3 Offline") }

        "Status: Global Uplink Interrupted. Neural capacity depleted, Boss."
    }

    suspend fun processCommand(input: String, context: Context): String {
        val trimmed = input.trim().lowercase()
        Log.d("JARVIS_ENGINE", "Processing: $trimmed")

        // ── Critical System Commands ──
        if (trimmed.hasAny("torch on", "লাইট জ্বালাও")) {
            val i = Intent(context, JarvisAutomationService::class.java).apply { action = "TORCH_ON" }
            context.startService(i)
            return "Flashlight activated, Master."
        }
        
        if (trimmed.hasAny("torch off", "লাইট নেভাও")) {
            val i = Intent(context, JarvisAutomationService::class.java).apply { action = "TORCH_OFF" }
            context.startService(i)
            return "Flashlight deactivated."
        }

        if (trimmed.hasAny("lock screen", "lock phone", "লক করো", "ফোন লক করো")) {
            val success = JarvisAccessibilityService.performLockScreen()
            return if (success) "Locking screen, Master." else "Unable to lock. Ensure Accessibility Service is enabled."
        }

        if (trimmed.startsWith("open ") || trimmed.startsWith("খোল ") || trimmed.startsWith("চালু করো ")) {
            val appName = input.substringAfter("open ").substringAfter("খোল ").substringAfter("চালু করো ").trim()
            if (appName.isNotEmpty()) {
                val pm = context.packageManager
                val apps = pm.getInstalledApplications(0)
                val matchedApp = apps.find { pm.getApplicationLabel(it).toString().equals(appName, ignoreCase = true) }
                if (matchedApp != null) {
                    val intent = pm.getLaunchIntentForPackage(matchedApp.packageName)
                    if (intent != null) {
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        context.startActivity(intent)
                        return "Opening $appName, Master."
                    }
                }
                val matchedPkg = apps.find { it.packageName.contains(appName.replace(" ", "").lowercase()) }
                if (matchedPkg != null) {
                    val intent = pm.getLaunchIntentForPackage(matchedPkg.packageName)
                    if (intent != null) {
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        context.startActivity(intent)
                        return "Opening package ${matchedPkg.packageName}."
                    }
                }
                return "I could not find the application named $appName installed on your phone."
            }
        }

        if (trimmed.startsWith("send message to ") || trimmed.startsWith("message send to ") || trimmed.startsWith("মেসেজ পাঠাও ")) {
            val raw = input.substringAfter("send message to ").substringAfter("message send to ").substringAfter("মেসেজ পাঠাও ").trim()
            val parts = raw.split(" ", limit = 2)
            if (parts.size == 2) {
                val dest = parts[0]
                val msgBody = parts[1]
                try {
                    val smsManager = android.telephony.SmsManager.getDefault()
                    smsManager.sendTextMessage(dest, null, msgBody, null, null)
                    return "Message successfully sent to $dest."
                } catch (e: Exception) {
                    val uri = Uri.parse("smsto:$dest")
                    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                        putExtra("sms_body", msgBody)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    return "Opening SMS composer to send message to $dest."
                }
            }
        }

        if (trimmed.startsWith("create file ") || trimmed.startsWith("write file ") || trimmed.startsWith("ফাইল তৈরি করো ")) {
            val filename = input.substringAfter("create file ").substringAfter("write file ").substringAfter("ফাইল তৈরি করো ").trim()
            if (filename.isNotEmpty()) {
                val file = java.io.File(context.getExternalFilesDir(null), filename)
                try {
                    file.writeText("Created by JARVIS Command Engine.\nTimestamp: ${System.currentTimeMillis()}\n")
                    return "File created successfully at ${file.name} in external files storage."
                } catch (e: Exception) {
                    return "Could not create file: ${e.message}"
                }
            }
        }

        // ── YouTube / Browser ──────────────────────────────────────────────
        // "open youtube", "youtube kholo", "ইউটিউব খোলো"
        if (trimmed.hasAny("open youtube", "youtube open", "youtube kholo",
                            "ইউটিউব খোলো", "ইউটিউব চালু", "play youtube")) {
            val intent = Intent(context, WebBrowserActivity::class.java).apply {
                putExtra("URL", "https://m.youtube.com")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return "Opening YouTube inside JARVIS Browser, Master. 📺"
        }

        // "play [video title]" or "youtube play [title]"
        if (trimmed.startsWith("play ") || trimmed.startsWith("youtube play ") ||
            trimmed.startsWith("ইউটিউবে চালাও ")) {
            val query = input
                .substringAfter("youtube play ").substringAfter("play ")
                .substringAfter("ইউটিউবে চালাও ").trim()
            if (query.isNotEmpty()) {
                val url = "https://m.youtube.com/results?search_query=" + Uri.encode(query)
                val intent = Intent(context, WebBrowserActivity::class.java).apply {
                    putExtra("URL", url)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return "Playing \"$query\" on YouTube inside JARVIS, Master. 🎬"
            }
        }

        // "search youtube for [query]"
        if (trimmed.contains("search youtube") || trimmed.contains("youtube search") ||
            trimmed.contains("ইউটিউব সার্চ")) {
            val query = input.substringAfter("search youtube for ").substringAfter("youtube search ")
                .substringAfter("ইউটিউব সার্চ ").trim()
            if (query.isNotEmpty()) {
                val url = "https://m.youtube.com/results?search_query=" + Uri.encode(query)
                val intent = Intent(context, WebBrowserActivity::class.java).apply {
                    putExtra("URL", url)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return "Searching YouTube for \"$query\" inside JARVIS Browser. 🔍"
            }
        }

        // "open browser", "browser kholo", "ব্রাউজার খোলো"
        if (trimmed.hasAny("open browser", "browser open", "browser kholo",
                            "ব্রাউজার খোলো", "web kholo", "website open")) {
            val query = input.substringAfter("open browser ").substringAfter("browser open ")
                .substringAfter("ব্রাউজার খোলো ").trim()
            val url = if (query.startsWith("http") || query.contains(".")) query
                      else if (query.isNotEmpty()) "https://www.google.com/search?q=${Uri.encode(query)}"
                      else "https://www.google.com"
            val intent = Intent(context, WebBrowserActivity::class.java).apply {
                putExtra("URL", url)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return "Opening JARVIS Browser. 🌐"
        }

        if (trimmed.contains("search google") || trimmed.contains("google search") || trimmed.contains("গুগল সার্চ") || trimmed.startsWith("search ")) {
            val query = input.substringAfter("search google for ").substringAfter("google search ").substringAfter("গুগল সার্চ ").substringAfter("search ").trim()
            if (query.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return "Searching Google for: $query."
            }
        }

        // ── Navigation ──
        if (trimmed.hasAny("open games", "গেম খোলো")) {
            context.startActivity(Intent(context, JarvisGamesActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Opening XENO Game Arena."
        }

        if (trimmed.hasAny("open code", "কোডিং")) {
            context.startActivity(Intent(context, CodeStudioActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Launching Code Studio."
        }

        if (trimmed.hasAny("port scan", "পোর্ট স্ক্যান")) {
            context.startActivity(Intent(context, PortScanActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Initializing High-Tech Port Radar."
        }

        if (trimmed.hasAny("vuln scan", "vulnerability audit", "সিকিউরিটি স্ক্যান")) {
            context.startActivity(Intent(context, SecurityScanActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Launching Deep Vulnerability Core."
        }

        if (trimmed.hasAny("encrypt", "এনক্রিপ্ট")) {
            context.startActivity(Intent(context, JarvisEncryptionActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Established Neural Encryption Session."
        }

        if (trimmed.hasAny("network scan", "net scan", "নেট স্ক্যান")) {
            context.startActivity(Intent(context, NetScanActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Launching Advanced Network HUD."
        }

        if (trimmed.hasAny("firewall", "ফায়ারওয়াল")) {
            context.startActivity(Intent(context, FirewallAGIActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Established Firewall AGI Neural Link."
        }

        if (trimmed.hasAny("ai tools", "এআই টুলস", "flipper")) {
            context.startActivity(Intent(context, AiToolsHudActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Launching Omni-Control AI HUD."
        }

        if (trimmed.hasAny("camera", "ক্যামেরা", "hunter", "vision")) {
            context.startActivity(Intent(context, JarvisCameraHudActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Activating Omni-Vision Hunter Mode."
        }

        if (trimmed.hasAny("shop", "বাজার", "marketplace", "কেনাকাটা")) {
            context.startActivity(Intent(context, JarvisShopActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            return "Opening XENO AI Marketplace."
        }

        // Default to Global AI if no local command matches
        return askGlobalAI(input)
    }

    private fun String.hasAny(vararg terms: String): Boolean {
        return terms.any { this.contains(it) }
    }
}
