package com.dfs.appsnitch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {
    private enum class Screen(val title: String, val icon: String) {
        APPS("Apps", "▦"),
        LIVE("Live", "◉"),
        SERVERS("Servers", "◈"),
        COUNTRIES("Countries", "◎"),
        SETTINGS("Settings", "⚙")
    }

    private val ink = Color.rgb(8, 10, 20)
    private val white = Color.rgb(248, 248, 255)
    private val muted = Color.rgb(183, 190, 211)
    private val violet = Color.rgb(162, 130, 255)
    private val cyan = Color.rgb(88, 218, 255)
    private val glass = Color.argb(218, 13, 17, 34)
    private val glassRow = Color.argb(218, 21, 26, 48)

    private lateinit var pageHost: FrameLayout
    private lateinit var apps: List<ApplicationInfo>
    private var currentScreen = Screen.APPS
    private var selectedApp: ApplicationInfo? = null
    private var selectedDetailTab = "OVERVIEW"
    private var selectedProtocol = "ALL"
    private var appSearch = ""
    private var totalTrafficText: TextView? = null
    private var monitorStatusText: TextView? = null
    private var selectedRxText: TextView? = null
    private var selectedTxText: TextView? = null
    private val appTrafficLabels = mutableMapOf<Int, MutableList<TextView>>()
    private val handler = Handler(Looper.getMainLooper())

    private val sampler = object : Runnable {
        override fun run() {
            if (!isFinishing) {
                updateTrafficSummary()
                updateAppTrafficLabels()
                updateSelectedAppCounters()
                handler.postDelayed(this, 2000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = ink
        window.navigationBarColor = ink
        apps = packageManager.getInstalledApplications(0)
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase(Locale.ROOT) }
        renderShell()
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

    private fun renderShell() {
        val frame = FrameLayout(this)
        val wallpaper = ImageView(this).apply {
            setImageResource(R.drawable.gojo_wallpaper)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Gojo wallpaper"
        }
        frame.addView(wallpaper, FrameLayout.LayoutParams(-1, -1))
        frame.addView(View(this).apply { setBackgroundColor(Color.argb(166, 4, 7, 19)) }, FrameLayout.LayoutParams(-1, -1))

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }
        shell.addView(buildToolbar())
        pageHost = FrameLayout(this)
        shell.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(buildBottomNavigation())
        frame.addView(shell, FrameLayout.LayoutParams(-1, -1))
        setContentView(frame)
        showCurrentPage()
    }

    private fun buildToolbar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(14), dp(8))
            setBackgroundColor(Color.argb(205, 7, 10, 23))
        }
        val app = selectedApp
        if (app != null) {
            bar.addView(text("‹", 30, white, false).apply {
                gravity = Gravity.CENTER
                setOnClickListener { selectedApp = null; showCurrentPage(); updateToolbar() }
            }, LinearLayout.LayoutParams(dp(38), dp(42)))
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = app?.let { packageManager.getApplicationLabel(it).toString() } ?: "DFS SNITCH"
        brand.addView(text(title, 17, white, true))
        brand.addView(text(if (app != null) itPackage(app) else "LOCAL APP MONITOR", 9, cyan, true).apply { setPadding(0, dp(2), 0, 0) })
        bar.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(text("☰", 23, white, true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Open app menu"
            setOnClickListener { showMenu() }
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        return bar
    }

    private fun updateToolbar() {
        // Rebuild the shell so the app-detail back button and title match the current screen.
        renderShell()
    }

    private fun buildBottomNavigation(): View {
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(7))
            setBackgroundColor(Color.argb(232, 7, 10, 23))
        }
        Screen.entries.forEach { screen ->
            val active = screen == currentScreen && selectedApp == null
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(3), dp(2), dp(2))
                setOnClickListener {
                    selectedApp = null
                    currentScreen = screen
                    if (screen == Screen.LIVE) selectedProtocol = "ALL"
                    showCurrentPage()
                    updateToolbar()
                }
            }
            item.addView(text(screen.icon, 20, if (active) cyan else muted, true).apply { gravity = Gravity.CENTER })
            item.addView(text(screen.title, 9, if (active) white else muted, active).apply { gravity = Gravity.CENTER })
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return nav
    }

    private fun showCurrentPage() {
        if (!::pageHost.isInitialized) return
        pageHost.removeAllViews()
        totalTrafficText = null
        monitorStatusText = null
        selectedRxText = null
        selectedTxText = null
        appTrafficLabels.clear()
        val content = selectedApp?.let { buildAppDetails(it) } ?: when (currentScreen) {
            Screen.APPS -> buildAppsPage()
            Screen.LIVE -> buildConnectionsPage()
            Screen.SERVERS -> buildEmptyPage("Servers", "Captured remote servers will appear here.")
            Screen.COUNTRIES -> buildEmptyPage("Countries", "Country information will appear here when real connection records are available.")
            Screen.SETTINGS -> buildSettingsPage()
        }
        pageHost.addView(content, FrameLayout.LayoutParams(-1, -1))
        updateTrafficSummary()
    }

    private fun buildAppsPage(): View {
        val scroll = ScrollView(this).apply { clipToPadding = false; isVerticalScrollBarEnabled = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(18))
        }

        val hero = card()
        hero.addView(text("YOUR APPS. YOUR CONNECTIONS.", 11, cyan, true))
        hero.addView(text("See which apps are active on your device.", 19, white, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        hero.addView(text("This build currently reads Android app byte counters. Live IP, DNS and protocol capture is not connected yet.", 12, muted, false))
        totalTrafficText = text("↓ --     ↑ --", 22, white, true).apply { setPadding(0, dp(12), 0, dp(3)) }
        hero.addView(totalTrafficText)
        monitorStatusText = text("Checking Android counters…", 10, cyan, true).apply { setPadding(0, dp(3), 0, 0) }
        hero.addView(monitorStatusText)
        content.addView(hero, marginParams(-1, -2, bottom = 14))

        val search = EditText(this).apply {
            hint = "Search apps or package names"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = rounded(Color.argb(224, 17, 22, 42), Color.argb(90, 162, 130, 255))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    appSearch = s?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""
                    rebuildAppRows()
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        content.addView(search, marginParams(-1, dp(48), bottom = 13))
        content.addView(text("INSTALLED APPS  ·  ${apps.size}", 10, muted, true).apply { setPadding(dp(2), 0, 0, dp(8)) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        appListContainer = list
        content.addView(list, LinearLayout.LayoutParams(-1, -2))
        populateAppRows()
        scroll.addView(content)
        return scroll
    }

    private var appListContainer: LinearLayout? = null

    private fun rebuildAppRows() {
        populateAppRows()
    }

    private fun populateAppRows() {
        val list = appListContainer ?: return
        list.removeAllViews()
        appTrafficLabels.clear()
        val matching = apps.filter { app ->
            packageManager.getApplicationLabel(app).toString().lowercase(Locale.ROOT).contains(appSearch) ||
                app.packageName.lowercase(Locale.ROOT).contains(appSearch)
        }
        matching.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(11), dp(10), dp(11), dp(10))
                background = rounded(glassRow, Color.argb(55, 185, 180, 255))
                setOnClickListener {
                    selectedApp = app
                    selectedDetailTab = "OVERVIEW"
                    updateToolbar()
                    showCurrentPage()
                }
            }
            val icon = ImageView(this).apply {
                setImageDrawable(packageManager.getApplicationIcon(app))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, dp(4), 0) }
            details.addView(text(packageManager.getApplicationLabel(app).toString(), 14, white, true))
            details.addView(text(app.packageName, 9, muted, false).apply { setPadding(0, dp(3), 0, 0) })
            val counters = text("↓ ${formatCounter(TrafficStats.getUidRxBytes(app.uid))}   ↑ ${formatCounter(TrafficStats.getUidTxBytes(app.uid))}", 10, cyan, true).apply { setPadding(0, dp(5), 0, 0) }
            appTrafficLabels.getOrPut(app.uid) { mutableListOf() }.add(counters)
            details.addView(counters)
            row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("›", 25, violet, true).apply { gravity = Gravity.CENTER })
            list.addView(row, marginParams(-1, -2, bottom = 7))
        }
        if (matching.isEmpty()) list.addView(card().apply { addView(text("No matching apps", 13, muted, false)) })
    }

    private fun buildConnectionsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(12)) }
        content.addView(text("LIVE CONNECTIONS", 11, cyan, true))
        content.addView(text("Filter real connection records by protocol.", 18, white, true).apply { setPadding(0, dp(5), 0, dp(12)) })

        val chipsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("ALL", "HTTP", "HTTPS", "TLS", "SSL", "DNS", "OTHER").forEach { protocol ->
            chips.addView(protocolChip(protocol), marginParams(-2, dp(38), end = 7))
        }
        chipsScroll.addView(chips)
        content.addView(chipsScroll, marginParams(-1, dp(44), bottom = 14))

        val info = card()
        info.addView(text("CAPTURE STATUS", 10, violet, true))
        info.addView(text("No packet/VPN capture engine is connected in this build.", 14, white, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        info.addView(text("The list is intentionally empty instead of showing invented IPs, DNS requests, or TLS states. The current APK only reads per-UID byte counters.", 12, muted, false))
        content.addView(info, marginParams(-1, -2, bottom = 14))

        val empty = card().apply {
            gravity = Gravity.CENTER
            addView(text("⌁", 38, violet, true).apply { gravity = Gravity.CENTER })
            addView(text("No captured ${selectedProtocol.lowercase(Locale.ROOT)} connections", 15, white, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(5), 0, dp(5)) })
            addView(text("When a real local capture engine is added, matching app connections will appear here with remote IP, port, DNS/TLS metadata and timestamps where visible.", 11, muted, false).apply { gravity = Gravity.CENTER })
        }
        content.addView(empty, LinearLayout.LayoutParams(-1, 0, 1f))
        return content
    }

    private fun protocolChip(protocol: String): View {
        val active = protocol == selectedProtocol
        return text(protocol, 11, if (active) ink else white, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, dp(14), 0)
            background = rounded(if (active) cyan else Color.argb(215, 22, 27, 50), if (active) cyan else Color.argb(90, 160, 145, 255))
            setOnClickListener { selectedProtocol = protocol; showCurrentPage() }
        }
    }

    private fun buildEmptyPage(title: String, detail: String): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(16), dp(14), dp(14)) }
        content.addView(text(title.uppercase(Locale.ROOT), 11, cyan, true))
        content.addView(text(detail, 18, white, true).apply { setPadding(0, dp(6), 0, dp(13)) })
        val panel = card()
        panel.gravity = Gravity.CENTER
        panel.addView(text("No connection records yet", 15, white, true).apply { gravity = Gravity.CENTER })
        panel.addView(text("This section will populate from captured traffic. This build has no packet capture engine, so it has no real server or country data to show.", 12, muted, false).apply { gravity = Gravity.CENTER; setPadding(0, dp(7), 0, 0) })
        content.addView(panel, LinearLayout.LayoutParams(-1, dp(210)))
        scroll.addView(content)
        return scroll
    }

    private fun buildSettingsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(16), dp(14), dp(12)) }
        content.addView(text("SETTINGS", 11, cyan, true))
        content.addView(text("Personalize your monitor", 19, white, true).apply { setPadding(0, dp(5), 0, dp(14)) })
        val appearance = card()
        appearance.addView(text("APPEARANCE", 10, violet, true))
        appearance.addView(text("Gojo wallpaper is active", 15, white, true).apply { setPadding(0, dp(7), 0, dp(3)) })
        appearance.addView(text("Your supplied image is used as the app background with a dark overlay for readable text.", 12, muted, false))
        content.addView(appearance, marginParams(-1, -2, bottom = 10))

        val capture = card()
        capture.addView(text("NETWORK MONITORING", 10, violet, true))
        capture.addView(text("Capture engine: not installed", 15, white, true).apply { setPadding(0, dp(7), 0, dp(3)) })
        capture.addView(text("Live connection capture requires an Android VpnService packet-forwarder and the Android VPN consent dialog. No traffic is intercepted by this build.", 12, muted, false))
        content.addView(capture, marginParams(-1, -2, bottom = 10))

        val privacy = card()
        privacy.addView(text("PRIVACY", 10, violet, true))
        privacy.addView(text("Current data stays on this device", 15, white, true).apply { setPadding(0, dp(7), 0, dp(3)) })
        privacy.addView(text("The app reads Android per-UID traffic counters. It does not collect remote addresses or decrypt HTTPS.", 12, muted, false))
        content.addView(privacy)
        return content
    }

    private fun buildAppDetails(app: ApplicationInfo): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(16)) }
        val hero = card()
        val icon = ImageView(this).apply { setImageDrawable(packageManager.getApplicationIcon(app)); scaleType = ImageView.ScaleType.FIT_CENTER }
        hero.addView(icon, LinearLayout.LayoutParams(dp(54), dp(54)))
        hero.addView(text(packageManager.getApplicationLabel(app).toString(), 19, white, true).apply { setPadding(0, dp(7), 0, dp(3)) })
        hero.addView(text(app.packageName, 10, cyan, false))
        content.addView(hero, marginParams(-1, -2, bottom = 12))

        val tabScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("OVERVIEW", "CONNECTIONS", "SERVERS", "PERMISSIONS").forEach { tab ->
            val active = tab == selectedDetailTab
            tabs.addView(text(tab, 10, if (active) ink else white, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(12), dp(13), dp(12))
                background = rounded(if (active) violet else Color.argb(205, 15, 20, 40), Color.argb(100, 160, 145, 255))
                setOnClickListener { selectedDetailTab = tab; showCurrentPage() }
            }, marginParams(-2, dp(42), end = 6))
        }
        tabScroll.addView(tabs)
        content.addView(tabScroll, marginParams(-1, dp(48), bottom = 12))

        when (selectedDetailTab) {
            "OVERVIEW" -> {
                val stats = card()
                stats.addView(text("ANDROID TRAFFIC COUNTERS", 10, violet, true))
                selectedRxText = text("Received since boot: ${formatCounter(TrafficStats.getUidRxBytes(app.uid))}", 13, white, true).apply { setPadding(0, dp(9), 0, dp(5)) }
                selectedTxText = text("Sent since boot: ${formatCounter(TrafficStats.getUidTxBytes(app.uid))}", 13, white, true)
                stats.addView(selectedRxText)
                stats.addView(selectedTxText)
                stats.addView(text("These are byte totals, not individual IP/port connection records.", 11, muted, false).apply { setPadding(0, dp(9), 0, 0) })
                content.addView(stats, marginParams(-1, -2, bottom = 10))
                content.addView(captureUnavailableCard())
            }
            "CONNECTIONS" -> content.addView(captureUnavailableCard())
            "SERVERS" -> content.addView(buildEmptyPage("Servers", "No per-app server records are captured yet."))
            "PERMISSIONS" -> content.addView(buildPermissions(app))
        }
        scroll.addView(content)
        return scroll
    }

    private fun buildPermissions(app: ApplicationInfo): View {
        val panel = card()
        panel.addView(text("REQUESTED PERMISSIONS", 10, violet, true))
        val names = try {
            packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (names.isEmpty()) {
            panel.addView(text("No requested permissions listed.", 12, muted, false).apply { setPadding(0, dp(8), 0, 0) })
        } else {
            names.forEach { permission ->
                panel.addView(text("•  ${permission.substringAfterLast('.')}", 12, white, false).apply { setPadding(0, dp(8), 0, 0) })
            }
        }
        return panel
    }

    private fun captureUnavailableCard(): View {
        val panel = card()
        panel.addView(text("CONNECTION DETAILS NOT AVAILABLE", 10, violet, true))
        panel.addView(text("No real IP, port, DNS or TLS events are being captured in this build.", 14, white, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        panel.addView(text("This app currently reads Android UID byte counters only. The list will show real events only after a safe, user-approved VPN capture engine is added.", 12, muted, false))
        return panel
    }

    private fun updateTrafficSummary() {
        var rxTotal = 0L
        var txTotal = 0L
        var available = 0
        apps.map { it.uid }.distinct().forEach { uid ->
            val rx = TrafficStats.getUidRxBytes(uid)
            val tx = TrafficStats.getUidTxBytes(uid)
            if (rx >= 0L && tx >= 0L) {
                rxTotal += rx
                txTotal += tx
                available++
            }
        }
        totalTrafficText?.text = "↓ ${formatBytes(rxTotal)}     ↑ ${formatBytes(txTotal)}"
        monitorStatusText?.text = if (available > 0) {
            "Counters available for $available app UIDs · no IP capture"
        } else {
            "This Android device does not expose per-app counters"
        }
    }

    private fun updateAppTrafficLabels() {
        appTrafficLabels.forEach { (uid, labels) ->
            val value = "↓ ${formatCounter(TrafficStats.getUidRxBytes(uid))}   ↑ ${formatCounter(TrafficStats.getUidTxBytes(uid))}"
            labels.forEach { it.text = value }
        }
    }

    private fun updateSelectedAppCounters() {
        val app = selectedApp ?: return
        selectedRxText?.text = "Received since boot: ${formatCounter(TrafficStats.getUidRxBytes(app.uid))}"
        selectedTxText?.text = "Sent since boot: ${formatCounter(TrafficStats.getUidTxBytes(app.uid))}"
    }

    private fun showMenu() {
        val items = arrayOf("Apps", "Live connections", "Servers", "Countries", "Settings", "Open selected app settings")
        AlertDialog.Builder(this)
            .setTitle("DFS SNITCH MENU")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> navigate(Screen.APPS)
                    1 -> navigate(Screen.LIVE)
                    2 -> navigate(Screen.SERVERS)
                    3 -> navigate(Screen.COUNTRIES)
                    4 -> navigate(Screen.SETTINGS)
                    5 -> selectedApp?.let { app ->
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")))
                    } ?: AlertDialog.Builder(this).setMessage("Open an app from the Apps screen first.").setPositiveButton("OK", null).show()
                }
            }
            .setNegativeButton("CLOSE", null)
            .show()
    }

    private fun navigate(screen: Screen) {
        selectedApp = null
        currentScreen = screen
        showCurrentPage()
        updateToolbar()
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(14))
        background = rounded(glass, Color.argb(74, 178, 160, 255))
    }

    private fun rounded(fill: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = true
        }

    private fun marginParams(width: Int, height: Int, start: Int = 0, top: Int = 0, end: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(width, height).apply { setMargins(dp(start), dp(top), dp(end), dp(bottom)) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun itPackage(app: ApplicationInfo): String = app.packageName

    private fun formatCounter(bytes: Long): String = if (bytes < 0L) "Unavailable" else formatBytes(bytes)

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024L * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }
}
