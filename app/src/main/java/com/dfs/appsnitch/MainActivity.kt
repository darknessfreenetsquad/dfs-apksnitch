package com.dfs.appsnitch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.setPadding

class MainActivity : Activity() {
    private val bg = Color.rgb(15, 16, 16)
    private val panel = Color.rgb(25, 26, 26)
    private val rowColor = Color.rgb(31, 32, 32)
    private val green = Color.rgb(0, 224, 100)
    private val muted = Color.rgb(145, 151, 148)
    private lateinit var appList: LinearLayout
    private lateinit var apps: List<ApplicationInfo>
    private var filter = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        apps = packageManager.getInstalledApplications(0)
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 10, 16, 10)
            setBackgroundColor(Color.rgb(18, 19, 19))
        }
        top.addView(text("◉", 23, green, true).apply { setPadding(0, 0, 14, 0) })
        top.addView(text("DFS  APP SNITCH", 16, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(text("NETWORK ACTIVITY", 10, muted, true).apply { setPadding(8, 0, 12, 0) })
        top.addView(text("☰", 24, Color.WHITE, true).apply {
            setOnClickListener { showMenu() }
        })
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
    }

    private fun buildAppsPanel(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(panel)
            setPadding(10, 10, 10, 10)
        }
        val secure = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 16)
        }
        secure.addView(text("⬟", 54, green, true))
        secure.addView(text("MONITOR READY", 13, Color.WHITE, true))
        secure.addView(text("Traffic capture is not active", 10, muted, false).apply { setPadding(0, 4, 0, 0) })
        box.addView(secure)
        val search = EditText(this).apply {
            hint = "⌕  SEARCH APPLICATIONS"
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            textSize = 12f
            singleLine = true
            setPadding(10, 2, 10, 2)
            setBackgroundColor(rowColor)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    filter = s?.toString()?.trim()?.lowercase() ?: ""
                    populateApps()
                }
                override fun afterTextChanged(s: Editable?) {}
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
        val visible = apps.filter {
            packageManager.getApplicationLabel(it).toString().lowercase().contains(filter) ||
                it.packageName.lowercase().contains(filter)
        }
        visible.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(7, 8, 7, 8)
                setBackgroundColor(rowColor)
            }
            val icon = ImageView(this).apply {
                setImageDrawable(packageManager.getApplicationIcon(app))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(icon, LinearLayout.LayoutParams(34, 34))
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(10, 0, 4, 0)
            }
            info.addView(text(packageManager.getApplicationLabel(app).toString(), 13, Color.WHITE, true))
            info.addView(text(app.packageName, 9, muted, false).apply { setPadding(0, 3, 0, 0) })
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("—", 17, muted, false))
            row.setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle(packageManager.getApplicationLabel(app))
                    .setMessage("Package: ${app.packageName}\n\nNo live connection records are available yet. Traffic capture has not been implemented.")
                    .setPositiveButton("OK", null)
                    .show()
            }
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.bottomMargin = 4
            appList.addView(row, lp)
        }
        if (visible.isEmpty()) appList.addView(text("No matching apps", 12, muted, false).apply { setPadding(8, 18, 8, 18) })
    }

    private fun buildActivityPanel(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(8, 0, 0, 0)
        }
        val title = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        title.addView(text("Network Activity", 13, muted, true), LinearLayout.LayoutParams(0, 42, 1f))
        title.addView(text("ⓘ", 18, muted, false).apply { setPadding(8, 0, 8, 0) })
        title.addView(text("LIVE MONITOR", 10, green, true))
        box.addView(title)
        val charts = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(panel)
            setPadding(8, 8, 8, 8)
        }
        charts.addView(chart("CONNECTIONS"), LinearLayout.LayoutParams(0, 142, 1f))
        charts.addView(space(8, 1))
        charts.addView(chart("DATA USAGE"), LinearLayout.LayoutParams(0, 142, 1f))
        box.addView(charts)
        box.addView(text("0 Results of 0 total connections", 12, Color.WHITE, true).apply { setPadding(0, 18, 0, 12) })
        val empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(panel)
            setPadding(12, 18, 12, 18)
        }
        empty.addView(text("◌", 36, green, true))
        empty.addView(text("WAITING FOR NETWORK CAPTURE", 12, Color.WHITE, true).apply { setPadding(0, 8, 0, 0) })
        empty.addView(text("No connection data is being fabricated.\nEnable the capture engine in a future build to see live IPs, ports, domains and TLS metadata here.", 10, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        })
        box.addView(empty, LinearLayout.LayoutParams(-1, 0, 1f))
        box.addView(text("CONNECTION DETAILS  ·  SELECT A REAL RECORD TO INSPECT", 9, muted, true).apply { setPadding(0, 12, 0, 8) })
        return box
    }

    private fun chart(label: String): View = object : View(this) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            p.color = muted
            p.textSize = 10f
            p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            canvas.drawText(label, 8f, 16f, p)
            p.color = Color.rgb(48, 52, 50)
            p.strokeWidth = 1f
            for (i in 1..3) canvas.drawLine(8f, h * i / 4f, w - 8f, h * i / 4f, p)
            p.color = green
            p.textSize = 9f
            p.typeface = Typeface.DEFAULT
            canvas.drawText("No captured samples", 8f, h - 10f, p)
        }
    }

    private fun showMenu() {
        val items = arrayOf(
            "Telegram channel",
            "RedDragon website",
            "WhatsApp community 1",
            "WhatsApp community 2",
            "WhatsApp community 3",
            "WhatsApp community 4"
        )
        val urls = arrayOf(
            "https://t.me/darknessfreenetsquad",
            "https://reddragonrsa.com",
            "https://chat.whatsapp.com/LAYeal0enJn8qo39PvPDZ5?s=cl&p=a&iam=22",
            "https://chat.whatsapp.com/IfmZ0SJCwJJHPcsxmYBNN7?s=cl&p=a&iam=2",
            "https://chat.whatsapp.com/BtkAmqWA5tE4F1yBH7X2Nq?s=cl&p=a&iam=2",
            "https://chat.whatsapp.com/LhkbBzOrPtmB17BL4SZKeO?s=cl&p=a&iam=2"
        )
        AlertDialog.Builder(this)
            .setTitle("DFS COMMUNITY")
            .setItems(items) { _, which ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urls[which])))
            }
            .setNegativeButton("CLOSE", null)
            .show()
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        }

    private fun space(w: Int, h: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(w, h)
    }
}
