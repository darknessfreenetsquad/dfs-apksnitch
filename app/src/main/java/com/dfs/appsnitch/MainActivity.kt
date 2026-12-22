package com.dfs.appsnitch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.TrafficStats
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {
    private val bg = Color.rgb(15, 16, 16)
    private val panel = Color.rgb(25, 26, 26)
    private val rowColor = Color.rgb(31, 32, 32)
    private val green = Color.rgb(0, 224, 100)
    private val muted = Color.rgb(145, 151, 148)
    private lateinit var appList: LinearLayout
    private lateinit var totalText: TextView
    private lateinit var statusText: TextView
    private lateinit var apps: List<ApplicationInfo>
    private var filter = ""
    private val appTrafficLabels = mutableMapOf<Int, MutableList<TextView>>()
    private val handler = Handler(Looper.getMainLooper())
    private val previous = mutableMapOf<Int, Pair<Long, Long>>()
    private val sampler = object : Runnable {
        override fun run() {
            if (!isFinishing) {
                updateTrafficSummary()
                updateAppTrafficLabels()
                handler.postDelayed(this, 2000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        apps = packageManager.getInstalledApplications(0)
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase(Locale.ROOT) }
        render()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(sampler)
        handler.post(sampler)
    }

    override fun onPause() {
        handler.removeCallbacks(sampler)
        super.onPause()
    }

    private fun render() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 10, 16, 10)
            setBackgroundColor(Color.rgb(18, 19, 19))
        }
        top.addView(text("⬟", 23, green, true).apply { setPadding(0, 0, 14, 0) })
        top.addView(text("DFS  APP SNITCH", 16, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(text("LOCAL MONITOR", 10, green, true).apply { setPadding(8, 0, 12, 0) })
        top.addView(text("☰", 24, Color.WHITE, true).apply { setOnClickListener { showMenu() } })
        root.addView(top)

        val body = LinearLayout(this).apply {
            orientation = if (resources.configuration.smallestScreenWidthDp >= 600) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
        }
        val left = buildAppsPanel()
        val right = buildActivityPanel()
        if (body.orientation == LinearLayout.HORIZONTAL) {
            body.addView(left, LinearLayout.LayoutParams(0, -1, 0.39f))
            body.addView(space(8, 1))
            body.addView(right, LinearLayout.LayoutParams(0, -1, 0.61f))
        } else {
            body.addView(left, LinearLayout.LayoutParams(-1, 0, 1f))
            body.addView(space(1, 8))
            body.addView(right, LinearLayout.LayoutParams(-1, 0, 1.15f))
        }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        updateTrafficSummary()
    }

    private fun buildAppsPanel(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(panel); setPadding(10, 10, 10, 10) }
        val secure = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(8, 8, 8, 16) }
        secure.addView(text("⬟", 48, green, true))
        secure.addView(text("LOCAL TRAFFIC METER", 13, Color.WHITE, true))
        statusText = text("Reading per-app counters supported by Android", 10, muted, false).apply { setPadding(0, 4, 0, 0) }
        secure.addView(statusText)
        box.addView(secure)
        val search = EditText(this).apply {
            hint = "⌕  SEARCH APPLICATIONS"; setHintTextColor(muted); setTextColor(Color.WHITE); textSize = 12f
            setSingleLine(true); setPadding(10, 2, 10, 2); setBackgroundColor(rowColor)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { filter = s?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""; populateApps() }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        box.addView(search, LinearLayout.LayoutParams(-1, 44))
        box.addView(text("${apps.size} APPS  ·  INSTALLED", 10, muted, true).apply { setPadding(4, 10, 4, 8) })
        val scroll = ScrollView(this)
        appList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(appList)
        box.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        populateApps()
        return box
    }

    private fun populateApps() {
        if (!::appList.isInitialized) return
        appList.removeAllViews()
        appTrafficLabels.clear()
        val visible = apps.filter {
            packageManager.getApplicationLabel(it).toString().lowercase(Locale.ROOT).contains(filter) ||
                it.packageName.lowercase(Locale.ROOT).contains(filter)
        }
        visible.forEach { app ->
            val rx = TrafficStats.getUidRxBytes(app.uid)
            val tx = TrafficStats.getUidTxBytes(app.uid)
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(7, 8, 7, 8); setBackgroundColor(rowColor) }
            val icon = ImageView(this).apply { setImageDrawable(packageManager.getApplicationIcon(app)); scaleType = ImageView.ScaleType.FIT_CENTER }
            row.addView(icon, LinearLayout.LayoutParams(34, 34))
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(10, 0, 4, 0) }
            info.addView(text(packageManager.getApplicationLabel(app).toString(), 13, Color.WHITE, true))
            info.addView(text(app.packageName, 9, muted, false).apply { setPadding(0, 3, 0, 0) })
            val trafficLabel = text("↓ ${formatCounter(rx)}   ↑ ${formatCounter(tx)}", 10, green, true).apply { setPadding(0, 4, 0, 0) }
            appTrafficLabels.getOrPut(app.uid) { mutableListOf() }.add(trafficLabel)
            info.addView(trafficLabel)
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = 4
            appList.addView(row, lp)
            row.setOnClickListener {
                val currentRx = TrafficStats.getUidRxBytes(app.uid)
                val currentTx = TrafficStats.getUidTxBytes(app.uid)
                AlertDialog.Builder(this).setTitle(packageManager.getApplicationLabel(app))
                    .setMessage("Package: ${app.packageName}\nUID: ${app.uid}\nReceived since boot: ${formatCounter(currentRx)}\nSent since boot: ${formatCounter(currentTx)}\n\nThese are Android per-UID byte counters, not packet/IP inspection.")
                    .setPositiveButton("OK", null).show()
            }
        }
        if (visible.isEmpty()) appList.addView(text("No matching apps", 12, muted, false).apply { setPadding(8, 18, 8, 18) })
    }

    private fun buildActivityPanel(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(8, 0, 0, 0) }
        val title = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        title.addView(text("Network Activity", 13, muted, true), LinearLayout.LayoutParams(0, 42, 1f))
        title.addView(text("ANDROID UID COUNTERS", 10, green, true))
        box.addView(title)
        val stats = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(panel); setPadding(14, 14, 14, 14) }
        stats.addView(text("VISIBLE APP TRAFFIC TOTAL", 10, muted, true))
        totalText = text("↓ --   ↑ --", 22, Color.WHITE, true).apply { setPadding(0, 8, 0, 0) }
        stats.addView(totalText)
        stats.addView(text("Updates while this screen is open · totals since device boot", 10, muted, false).apply { setPadding(0, 6, 0, 0) })
        box.addView(stats)
        box.addView(text("WHAT THIS BUILD CAN SEE", 10, muted, true).apply { setPadding(0, 18, 0, 8) })
        val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(panel); setPadding(14, 14, 14, 14) }
        listOf(
            "Per-app received/sent byte counters when Android exposes them",
            "Installed app names, package IDs and UIDs",
            "Live refresh every 2 seconds while the dashboard is open"
        ).forEach { details.addView(text("✓  $it", 11, Color.WHITE, false).apply { setPadding(0, 5, 0, 5) }) }
        box.addView(details)
        box.addView(text("NOT AVAILABLE YET", 10, muted, true).apply { setPadding(0, 18, 0, 8) })
        box.addView(text("Remote IPs · ports · DNS domains · TLS handshake metadata · packet history · background VPN capture", 11, muted, false).apply {
            setBackgroundColor(panel); setPadding(14, 14, 14, 14)
        })
        box.addView(text("No IPs or connection records are invented. A safe VPN forwarding engine is required before packet capture is enabled.", 10, green, false).apply { setPadding(2, 12, 2, 0) })
        return box
    }

    private fun updateTrafficSummary() {
        if (!::totalText.isInitialized) return
        var rxTotal = 0L
        var txTotal = 0L
        var available = 0
        apps.map { it.uid }.distinct().forEach { uid ->
            val rx = TrafficStats.getUidRxBytes(uid)
            val tx = TrafficStats.getUidTxBytes(uid)
            if (rx >= 0 && tx >= 0) { rxTotal += rx; txTotal += tx; available++ }
        }
        totalText.text = "↓ ${formatBytes(rxTotal)}     ↑ ${formatBytes(txTotal)}"
        statusText.text = if (available > 0) "Live counters available for $available app UIDs" else "This Android device does not expose per-app counters"
    }

    private fun updateAppTrafficLabels() {
        appTrafficLabels.forEach { (uid, labels) ->
            val rx = TrafficStats.getUidRxBytes(uid)
            val tx = TrafficStats.getUidTxBytes(uid)
            val value = "↓ ${formatCounter(rx)}   ↑ ${formatCounter(tx)}"
            labels.forEach { it.text = value }
        }
    }

    private fun formatCounter(bytes: Long): String = if (bytes < 0L) "Unavailable" else formatBytes(bytes)

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024L * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }

    private fun showMenu() {
        val items = arrayOf("Telegram channel", "RedDragon website", "WhatsApp community 1", "WhatsApp community 2", "WhatsApp community 3", "WhatsApp community 4")
        val urls = arrayOf(
            "https://t.me/darknessfreenetsquad", "https://reddragonrsa.com",
            "https://chat.whatsapp.com/LAYeal0enJn8qo39PvPDZ5?s=cl&p=a&iam=22",
            "https://chat.whatsapp.com/IfmZ0SJCwJJHPcsxmYBNN7?s=cl&p=a&iam=2",
            "https://chat.whatsapp.com/BtkAmqWA5tE4F1yBH7X2Nq?s=cl&p=a&iam=2",
            "https://chat.whatsapp.com/LhkbBzOrPtmB17BL4SZKeO?s=cl&p=a&iam=2"
        )
        AlertDialog.Builder(this).setTitle("DFS COMMUNITY").setItems(items) { _, which ->
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urls[which])))
        }.setNegativeButton("CLOSE", null).show()
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply { text = value; textSize = size.toFloat(); setTextColor(color); typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL) }

    private fun space(w: Int, h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(w, h) }
}
