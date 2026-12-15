package com.dfs.appsnitch

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val green = Color.rgb(92, 220, 128)
    private val muted = Color.rgb(145, 150, 148)
    private val black = Color.rgb(0, 0, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = black
        window.navigationBarColor = black
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(black)
            setPadding(20, 22, 20, 12)
        }
        root.addView(label("APP SNITCH", 25, green, true))
        root.addView(label("NETWORK CONNECTION MONITOR", 10, muted, false).apply { setPadding(0, 4, 0, 18) })
        root.addView(label("APPLICATIONS", 12, green, true))
        root.addView(label("Installed applications on this device", 11, muted, false).apply { setPadding(0, 5, 0, 14) })

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }

        apps.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 10, 0, 10)
            }
            val icon = TextView(this).apply {
                text = "●"
                textSize = 18f
                setTextColor(green)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(38, 42)
            }
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            details.addView(label(packageManager.getApplicationLabel(app).toString(), 14, Color.WHITE, true))
            details.addView(label(app.packageName, 10, muted, false).apply { setPadding(0, 3, 0, 0) })
            row.addView(icon)
            details.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            row.addView(details)
            row.addView(label("›", 22, green, false))
            list.addView(row)
            val line = View(this).apply { setBackgroundColor(Color.rgb(35, 38, 36)) }
            list.addView(line, LinearLayout.LayoutParams(-1, 1))
        }
        root.addView(label("${apps.size} APPLICATIONS FOUND", 10, muted, false).apply { setPadding(0, 12, 0, 0) })
        root.addView(label("DFS TECH  •  CONNECTION CAPTURE NOT YET ENABLED", 9, muted, false).apply { setPadding(0, 8, 0, 0) })
        setContentView(root)
    }

    private fun label(textValue: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = textValue
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("monospace", Typeface.NORMAL)
        }
}
