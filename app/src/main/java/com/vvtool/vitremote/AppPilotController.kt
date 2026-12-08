package com.vvtool.vitremote

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.UUID
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Independent AppPilot Firebase channel. It does not alter the original vitRemote WebSocket. */
class AppPilotController(private val service: RemoteService) {
    companion object {
        private const val DB_URL = "https://waw24444-80291-default-rtdb.firebaseio.com/"
        // Feature 2 package allow-list is intentionally source controlled. Change and rebuild.
        const val SUPPORTED_AUTOMATION_PACKAGE = "com.example.android"
    }

    private val ui = Handler(Looper.getMainLooper())
    private val prefs = service.getSharedPreferences("apppilot", 0)
    private val deviceId = prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("device_id", it).apply()
    }
    private val db: DatabaseReference = FirebaseDatabase.getInstance(DB_URL).reference
    private val deviceRef = db.child("appPilot").child("devices").child(deviceId)
    private var configListener: ValueEventListener? = null
    private var commandListener: ValueEventListener? = null
    private var connectionListener: ValueEventListener? = null
    private var selectedPackage = ""
    private var lastCommandId = prefs.getString("last_command_id", "").orEmpty()
    private var automation: List<String> = emptyList()
    private var automationIndex = 0
    private var lastScrape = ""
    private var foundNode: AccessibilityNodeInfo? = null
    private var foundBounds: Rect? = null
    private var lastScrapeItems: List<Map<String, Any>> = emptyList()
    private var currentAutomationPackage = ""
    private var webActivityOpen = false
    private var suppressReturnDetection = false

    init {
        registerDevice()
        listenConfig()
        listenCommands()
        listenConnection()
    }

    private fun registerDevice() {
        val pm = service.packageManager
        val apps = try {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0).mapNotNull { ai ->
                val launch = pm.getLaunchIntentForPackage(ai.packageName) ?: return@mapNotNull null
                mapOf("packageName" to ai.packageName, "name" to pm.getApplicationLabel(ai).toString())
            }
        } catch (_: Exception) { emptyList() }
        val info = mapOf(
            "deviceId" to deviceId,
            "deviceName" to "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
            "model" to android.os.Build.MODEL,
            "android" to android.os.Build.VERSION.RELEASE,
            "packageName" to service.packageName,
            "connected" to true,
            "lastSeen" to System.currentTimeMillis(),
            "installedApps" to apps
        )
        deviceRef.updateChildren(info)
        deviceRef.child("connected").onDisconnect().setValue(false)
        ui.post(object : Runnable {
            override fun run() {
                deviceRef.child("connected").setValue(true)
                deviceRef.child("lastSeen").setValue(System.currentTimeMillis())
                ui.postDelayed(this, 30_000)
            }
        })
    }

    private fun listenConfig() {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                selectedPackage = snapshot.child("selectedPackage").getValue(String::class.java).orEmpty()
            }
            override fun onCancelled(error: DatabaseError) { report("config_error", error.message) }
        }
        configListener = listener
        deviceRef.child("config").addValueEventListener(listener)
    }

    private fun listenConnection() {
        val ref = db.child(".info").child("connected")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val online = snapshot.getValue(Boolean::class.javaObjectType) == true
                if (!online && automation.isNotEmpty()) {
                    automation = emptyList()
                    report("automation_paused", "Firebase connection lost; automation stopped safely")
                }
                if (online) {
                    deviceRef.child("connected").setValue(true)
                    deviceRef.child("lastSeen").setValue(System.currentTimeMillis())
                }
            }
            override fun onCancelled(error: DatabaseError) { }
        }
        connectionListener = listener
        ref.addValueEventListener(listener)
    }

    private fun listenCommands() {
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val id = s.child("id").getValue(String::class.java).orEmpty()
                if (id.isBlank() || id == lastCommandId) return
                lastCommandId = id
                prefs.edit().putString("last_command_id", id).apply()
                val type = s.child("type").getValue(String::class.java).orEmpty()
                val pkg = s.child("packageName").getValue(String::class.java).orEmpty()
                when (type) {
                    "OPEN_APP" -> openApp(pkg)
                    "CLOSE_APP" -> closeApp(pkg)
                    "START_AUTOMATION" -> {
                        val script = s.child("script").getValue(String::class.java).orEmpty()
                        startAutomation(pkg, script)
                    }
                    "PAUSE_AUTOMATION" -> { automation = emptyList(); report("paused", "Automation paused") }
                    "STOP_AUTOMATION" -> { automation = emptyList(); report("stopped", "Automation stopped") }
                    "OPEN_WEB_ACTIVITY" -> openWebActivity(pkg)
                    else -> report("error", "Unknown command: $type")
                }
                deviceRef.child("commandResult").setValue(mapOf("id" to id, "type" to type, "status" to "received", "time" to System.currentTimeMillis()))
            }
            override fun onCancelled(error: DatabaseError) { report("command_error", error.message) }
        }
        commandListener = listener
        deviceRef.child("command").addValueEventListener(listener)
    }

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == service.packageName) return
        if (suppressReturnDetection) {
            if (pkg == selectedPackage) return
            suppressReturnDetection = false
        }
        if (selectedPackage.isNotBlank() && pkg == selectedPackage && !webActivityOpen) openWebActivity(pkg)
    }

    private fun openWebActivity(returnPackage: String) {
        if (webActivityOpen || returnPackage.isBlank()) return
        webActivityOpen = true
        suppressReturnDetection = false
        try {
            val i = Intent(service, AppPilotWebActivity::class.java)
                .putExtra(AppPilotWebActivity.EXTRA_RETURN_PACKAGE, returnPackage)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            service.startActivity(i)
            report("web_activity_opened", returnPackage)
        } catch (e: Exception) {
            webActivityOpen = false
            report("web_activity_error", e.message ?: "Could not open web activity")
        }
    }

    private fun openApp(pkg: String) {
        if (pkg.isBlank() || !isInstalled(pkg)) return report("open_failed", "App is not installed: $pkg")
        val launch = service.packageManager.getLaunchIntentForPackage(pkg)
            ?: return report("open_failed", "No launch activity for $pkg")
        try {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            service.startActivity(launch)
            report("open_requested", pkg)
        } catch (e: Exception) { report("open_failed", e.message ?: "Launch blocked by Android") }
    }

    private fun closeApp(pkg: String) {
        val active = service.rootInActiveWindow?.packageName?.toString()
        if (pkg.isBlank() || active != pkg) return report("close_skipped", "Selected app is not foreground; no app was closed")
        // Standard Android apps cannot force-stop another app. Home safely leaves it.
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        report("close_requested", "Left $pkg using Home; Android does not allow ordinary apps to force-stop it")
    }

    private fun isInstalled(pkg: String): Boolean = try {
        service.packageManager.getPackageInfo(pkg, 0); true
    } catch (_: Exception) { false }

    private fun startAutomation(pkg: String, script: String) {
        if (pkg != SUPPORTED_AUTOMATION_PACKAGE) {
            report("automation_rejected", "Feature 2 package must match source constant: $SUPPORTED_AUTOMATION_PACKAGE")
            return
        }
        if (!isInstalled(pkg)) return report("automation_error", "Supported app is not installed")
        currentAutomationPackage = pkg
        val needsLaunch = service.rootInActiveWindow?.packageName?.toString() != pkg
        if (needsLaunch) openApp(pkg)
        automation = script.lines().map { it.trim() }.filter { it.isNotBlank() }
        automationIndex = 0
        if (needsLaunch) ui.postDelayed({ runNextStep() }, 1800) else runNextStep()
    }

    private fun runNextStep() {
        if (automation.isNotEmpty()) {
            val foreground = service.rootInActiveWindow?.packageName?.toString()
            if (foreground != currentAutomationPackage) {
                automation = emptyList()
                report("automation_paused", "Supported app is no longer in the foreground")
                return
            }
        }
        if (automationIndex >= automation.size) { automation = emptyList(); report("automation_complete", "Command sequence completed"); return }
        val line = automation[automationIndex++]
        val cmd = line.substringBefore(':').trim().uppercase()
        val arg = line.substringAfter(':', "").trim()
        when (cmd) {
            "SCRAPE" -> scrapeVisibleText { runNextStep() }
            "FIND" -> {
                foundNode = findText(service.rootInActiveWindow, arg)
                foundBounds = lastScrapeItems.firstOrNull { it["text"].toString().contains(arg, true) }?.let {
                    Rect((it["left"] as Number).toInt(), (it["top"] as Number).toInt(),
                        (it["right"] as Number).toInt(), (it["bottom"] as Number).toInt())
                }
                if (foundNode == null && foundBounds == null) report("find_not_found", arg)
                else report("find_found", arg)
                runNextStep()
            }
            "TAP" -> {
                val n = foundNode ?: findText(service.rootInActiveWindow, arg)
                val r = foundBounds ?: n?.let { Rect().also { rect -> it.getBoundsInScreen(rect) } }
                if (n != null || r != null) {
                    val clicked = n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                    if (!clicked && r != null) service.tapAt(r.centerX().toFloat(), r.centerY().toFloat())
                    report("tap_attempted", arg)
                } else report("tap_failed", "Target disappeared or was not found: $arg")
                foundNode = null
                foundBounds = null
                ui.postDelayed({ runNextStep() }, 300)
            }
            "SCROLL" -> {
                val root = service.rootInActiveWindow
                val action = if (arg.equals("UP", true) || arg.equals("LEFT", true)) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                val ok = scrollNode(root, action)
                report(if (ok) "scroll_done" else "scroll_failed", arg)
                ui.postDelayed({ runNextStep() }, 350)
            }
            "WAIT" -> {
                if (arg.startsWith("TEXT=", true)) waitForText(arg.substringAfter('=').trim(), SystemClock.elapsedRealtime() + 60_000)
                else {
                    val ms = (arg.removeSuffix("s").toFloatOrNull()?.times(1000)?.toLong() ?: 1000L).coerceIn(0, 60_000)
                    ui.postDelayed({ runNextStep() }, ms)
                }
            }
            else -> { report("automation_error", "Unknown step: $line"); runNextStep() }
        }
    }

    private fun scrapeVisibleText(onComplete: () -> Unit) {
        val capture = CaptureService.instance
        if (capture == null) {
            scrapeAccessibilityFallback("Screen capture permission is not active; used accessibility text", onComplete)
            return
        }
        capture.captureStill { bitmap ->
            if (bitmap == null) {
                scrapeAccessibilityFallback("Screenshot unavailable; used accessibility text", onComplete)
                return@captureStill
            }
            try {
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { result ->
                        val items = ArrayList<Map<String, Any>>()
                        result.textBlocks.forEach { block ->
                            val box = block.boundingBox
                            if (box != null && block.text.isNotBlank()) items += mapOf(
                                "text" to block.text.take(500), "left" to box.left, "top" to box.top,
                                "right" to box.right, "bottom" to box.bottom
                            )
                        }
                        lastScrapeItems = items
                        lastScrape = items.joinToString("\n") { it["text"].toString() }
                        deviceRef.child("scrape").setValue(mapOf("text" to lastScrape, "items" to items,
                            "time" to System.currentTimeMillis(), "method" to "MediaProjection + ML Kit OCR"))
                        report("scrape_complete", "OCR found ${items.size} text blocks")
                        bitmap.recycle(); recognizer.close()
                        onComplete()
                    }
                    .addOnFailureListener { e ->
                        bitmap.recycle(); recognizer.close()
                        scrapeAccessibilityFallback("OCR failed: ${e.message}", onComplete)
                    }
            } catch (e: Exception) {
                bitmap.recycle()
                scrapeAccessibilityFallback("OCR error: ${e.message}", onComplete)
            }
        }
    }

    private fun scrapeAccessibilityFallback(reason: String, onComplete: () -> Unit) {
        val root = service.rootInActiveWindow
        if (root == null) { report("scrape_empty", "No accessible active window"); onComplete(); return }
        val items = ArrayList<Map<String, Any>>()
        collectNodes(root, items)
        lastScrapeItems = items
        lastScrape = items.joinToString("\n") { it["text"].toString() }
        deviceRef.child("scrape").setValue(mapOf("text" to lastScrape, "items" to items,
            "time" to System.currentTimeMillis(), "method" to "Accessibility fallback"))
        report("scrape_complete", "$reason; collected ${items.size} accessible text elements")
        onComplete()
    }

    private fun waitForText(text: String, deadline: Long) {
        if (automation.isEmpty()) return
        val found = findText(service.rootInActiveWindow, text) != null ||
            lastScrapeItems.any { it["text"].toString().contains(text, true) }
        if (found) runNextStep()
        else if (SystemClock.elapsedRealtime() >= deadline) {
            report("wait_timeout", "Text not detected before timeout: $text")
            runNextStep()
        } else ui.postDelayed({ waitForText(text, deadline) }, 500)
    }

    private fun scrollNode(node: AccessibilityNodeInfo?, action: Int): Boolean {
        if (node == null) return false
        if (node.isScrollable && node.performAction(action)) return true
        for (i in 0 until node.childCount) if (scrollNode(node.getChild(i), action)) return true
        return false
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, out: MutableList<Map<String, Any>>) {
        if (node == null || out.size >= 400) return
        val text = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
        if (text.isNotBlank()) {
            val r = Rect(); node.getBoundsInScreen(r)
            out += mapOf("text" to text.take(500), "left" to r.left, "top" to r.top, "right" to r.right, "bottom" to r.bottom)
        }
        for (i in 0 until node.childCount) collectNodes(node.getChild(i), out)
    }

    private fun findText(node: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (node == null || text.isBlank()) return null
        val own = (node.text ?: node.contentDescription)?.toString().orEmpty()
        if (own.contains(text, ignoreCase = true)) return AccessibilityNodeInfo.obtain(node)
        for (i in 0 until node.childCount) findText(node.getChild(i), text)?.let { return it }
        return null
    }

    private fun report(status: String, message: String) {
        deviceRef.child("lastResult").setValue(mapOf("status" to status, "message" to message, "time" to System.currentTimeMillis()))
    }

    fun onWebActivityClosed() { webActivityOpen = false; suppressReturnDetection = true }

    fun destroy() {
        configListener?.let { deviceRef.child("config").removeEventListener(it) }
        commandListener?.let { deviceRef.child("command").removeEventListener(it) }
        connectionListener?.let { db.child(".info").child("connected").removeEventListener(it) }
        deviceRef.child("connected").setValue(false)
        ui.removeCallbacksAndMessages(null)
    }
}
