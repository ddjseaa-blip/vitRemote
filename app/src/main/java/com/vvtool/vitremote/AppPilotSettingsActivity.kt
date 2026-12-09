package com.vvtool.vitremote

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class AppPilotSettingsActivity : Activity() {
    private data class AppChoice(val label: String, val pkg: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 36, 32, 28)
        }
        root.addView(TextView(this).apply {
            text = "AppPilot — separate app targets"
            textSize = 22f
        })
        root.addView(TextView(this).apply {
            text = "Choose a different installed app for each feature. These selections are saved independently. Feature 4 blocks physical touch only while its selected app is in the foreground. Hold Volume Up + Volume Down together to immediately release the shield."
            textSize = 14f
            setPadding(0, 12, 0, 20)
        })

        @Suppress("DEPRECATION")
        val apps = packageManager.getInstalledApplications(0).mapNotNull { info ->
            val pkg = info.packageName
            if (pkg == packageName) null else {
                val label = try { info.loadLabel(packageManager).toString() } catch (_: Exception) { pkg }
                AppChoice("$label  ($pkg)", pkg)
            }
        }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }

        val labels = listOf("— Select an installed app —") + apps.map { it.label }
        fun selector(title: String, saved: String): Spinner {
            root.addView(TextView(this).apply {
                text = title
                textSize = 16f
                setPadding(0, 12, 0, 6)
            })
            val spinner = Spinner(this)
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
            val index = apps.indexOfFirst { it.pkg == saved }
            spinner.setSelection(if (index >= 0) index + 1 else 0)
            root.addView(spinner, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            return spinner
        }

        val detection = selector("1. Feature 1 — Detect app and open native AppPilot Activity", AppPilotPrefs.detectionTarget(this))
        val automation = selector("2. Feature 2 — Automation target (FIND / TAP / SCROLL / WAIT / SCRAPE)", AppPilotPrefs.automationTarget(this))
        val remote = selector("3. Feature 3 — Remote OPEN target (CLOSE returns Home)", AppPilotPrefs.remoteTarget(this))
        val physical = selector("4. Feature 4 — Physical Control Block target", AppPilotPrefs.physicalBlockTarget(this))

        root.addView(Button(this).apply {
            text = "Save all four selections"
            setOnClickListener {
                fun selected(spinner: Spinner): String? {
                    val i = spinner.selectedItemPosition - 1
                    return apps.getOrNull(i)?.pkg
                }
                val a = selected(detection)
                val b = selected(automation)
                val c = selected(remote)
                val d = selected(physical)
                if (a == null || b == null || c == null) {
                    Toast.makeText(this@AppPilotSettingsActivity, "Please select an app for Features 1, 2 and 3", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                AppPilotPrefs.setDetectionTarget(this@AppPilotSettingsActivity, a)
                AppPilotPrefs.setAutomationTarget(this@AppPilotSettingsActivity, b)
                AppPilotPrefs.setRemoteTarget(this@AppPilotSettingsActivity, c)
                AppPilotPrefs.setPhysicalBlockTarget(this@AppPilotSettingsActivity, d ?: "")
                RemoteService.instance?.syncAppPilotTargetsToFirebase()
                RemoteService.instance?.refreshPhysicalBlock()
                Toast.makeText(this@AppPilotSettingsActivity, "All four app targets saved separately", Toast.LENGTH_LONG).show()
                finish()
            }
        })
        root.addView(Button(this).apply {
            text = "Open AppPilot Activity for testing"
            setOnClickListener { startActivity(Intent(this@AppPilotSettingsActivity, AppPilotActivity::class.java)) }
        })
        root.addView(Button(this).apply { text = "Back"; setOnClickListener { finish() } })
        setContentView(root)
    }
}
