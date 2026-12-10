package com.vvtool.vitremote

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.google.firebase.FirebaseApp
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import java.util.UUID

/**
 * Firebase-only transport for AppPilot's four features.
 * The original vitRemote local HTTPS/PIN server is not modified by this class.
 * This intentionally uses no Firebase Authentication; database rules must therefore
 * be configured with care (see admin/README.md).
 */
class AppPilotFirebaseBridge(
    private val context: Context,
    private val executeCommand: (String, String, (Boolean, String) -> Unit) -> Unit
) {
    companion object {
        const val DATABASE_URL = "https://waw24444-80291-default-rtdb.firebaseio.com/"
        private const val PREFS = "apppilot_cloud"
        private const val DEVICE_ID_KEY = "device_id"
    }

    private val main = Handler(Looper.getMainLooper())
    private val databaseRoot: DatabaseReference by lazy { FirebaseDatabase.getInstance(DATABASE_URL).reference }
    private val root: DatabaseReference by lazy { databaseRoot.child("apppilot") }
    private val id: String by lazy {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sp.getString(DEVICE_ID_KEY, null) ?: UUID.randomUUID().toString().also {
            sp.edit().putString(DEVICE_ID_KEY, it).apply()
        }
    }
    private val deviceRef by lazy { root.child("devices").child(id) }
    private val commandRef by lazy { root.child("commands").child(id) }
    private val resultRef by lazy { root.child("results").child(id) }

    private var started = false
    private var commandListener: ChildEventListener? = null
    private var targetListener: ValueEventListener? = null
    private var websiteListener: ValueEventListener? = null
    private var connectionListener: ValueEventListener? = null
    private var feature4Listener: ValueEventListener? = null
    private val heartbeat = object : Runnable {
        override fun run() {
            if (!started) return
            deviceRef.updateChildren(mapOf(
                "online" to true,
                "lastSeen" to ServerValue.TIMESTAMP,
                "accessibilityEnabled" to true,
                "appVersion" to (try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (_: Exception) { "" })
            ))
            main.postDelayed(this, 20_000)
        }
    }

    fun start() {
        if (started) return
        started = true
        try {
            FirebaseApp.initializeApp(context)
            publishDevice()
            listenTargets()
            listenWebsites()
            listenFeature4()
            listenCommands()
            listenConnection()
            main.removeCallbacks(heartbeat)
            main.post(heartbeat)
        } catch (e: Exception) {
            started = false
            throw e
        }
    }

    fun setPhysicalBlockEnabled(enabled: Boolean) {
        if (started) deviceRef.child("feature4Enabled").setValue(enabled)
    }

    fun reportPhysicalBlockStatus(status: String) {
        if (started) deviceRef.child("feature4Status").setValue(status)
    }

    fun syncTargetsFromPhone() {
        if (!started) return
        deviceRef.child("targets").setValue(mapOf(
            "feature1" to AppPilotPrefs.detectionTarget(context),
            "feature2" to AppPilotPrefs.automationTarget(context),
            "feature3" to AppPilotPrefs.remoteTarget(context),
            "feature4" to AppPilotPrefs.physicalBlockTarget(context)
        ))
    }

    fun stop() {
        if (!started) return
        started = false
        main.removeCallbacks(heartbeat)
        commandListener?.let { commandRef.removeEventListener(it) }
        targetListener?.let { deviceRef.child("targets").removeEventListener(it) }
        websiteListener?.let { deviceRef.child("websites").removeEventListener(it) }
        feature4Listener?.let { deviceRef.child("feature4Enabled").removeEventListener(it) }
        connectionListener?.let { databaseRoot.child(".info/connected").removeEventListener(it) }
        deviceRef.updateChildren(mapOf("online" to false, "lastSeen" to ServerValue.TIMESTAMP))
        commandListener = null
        targetListener = null
        websiteListener = null
        feature4Listener = null
        connectionListener = null
    }

    private fun publishDevice() {
        val installed = queryInstalledApps()
        val targets = mapOf(
            "feature1" to AppPilotPrefs.detectionTarget(context),
            "feature2" to AppPilotPrefs.automationTarget(context),
            "feature3" to AppPilotPrefs.remoteTarget(context),
            "feature4" to AppPilotPrefs.physicalBlockTarget(context)
        )
        deviceRef.updateChildren(mapOf(
            "deviceId" to id,
            "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "manufacturer" to Build.MANUFACTURER,
            "model" to Build.MODEL,
            "androidVersion" to Build.VERSION.RELEASE,
            "packageName" to context.packageName,
            "online" to true,
            "accessibilityEnabled" to true,
            "lastSeen" to ServerValue.TIMESTAMP
        ))
        deviceRef.child("targets").get().addOnSuccessListener { existing ->
            if (!existing.exists()) deviceRef.child("targets").setValue(targets)
            else if (!existing.child("feature4").exists()) deviceRef.child("targets/feature4").setValue(targets["feature4"])
        }
        deviceRef.child("feature4Enabled").get().addOnSuccessListener { existing ->
            if (!existing.exists()) deviceRef.child("feature4Enabled").setValue(false)
        }
        deviceRef.child("installedApps").setValue(installed)
        deviceRef.child("status").setValue("AppPilot connected — Accessibility enabled")
    }

    @Suppress("DEPRECATION")
    private fun queryInstalledApps(): List<Map<String, String>> {
        return context.packageManager.getInstalledApplications(0)
            .mapNotNull { info ->
                val pkg = info.packageName
                if (pkg == context.packageName) return@mapNotNull null
                val label = try { info.loadLabel(context.packageManager).toString() } catch (_: Exception) { pkg }
                mapOf("packageName" to pkg, "label" to label)
            }
            .distinctBy { it["packageName"] }
            .sortedBy { it["label"]?.lowercase().orEmpty() }
    }

    private fun listenTargets() {
        targetListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                snapshot.child("feature1").getValue(String::class.java)?.let { AppPilotPrefs.setDetectionTarget(context, it) }
                snapshot.child("feature2").getValue(String::class.java)?.let { AppPilotPrefs.setAutomationTarget(context, it) }
                snapshot.child("feature3").getValue(String::class.java)?.let { AppPilotPrefs.setRemoteTarget(context, it) }
                snapshot.child("feature4").getValue(String::class.java)?.let { AppPilotPrefs.setPhysicalBlockTarget(context, it); RemoteService.instance?.refreshPhysicalBlock() }
            }
            override fun onCancelled(error: DatabaseError) { setStatus("Target sync error: ${error.message}") }
        }
        deviceRef.child("targets").addValueEventListener(targetListener!!)
    }



    private fun listenWebsites() {
        websiteListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                for (entry in snapshot.children) {
                    val pkg = (entry.key ?: continue).replace(",", ".")
                    val url = entry.getValue(String::class.java)?.trim().orEmpty()
                    if (url.startsWith("https://") || url.startsWith("http://")) AppPilotPrefs.setWebsiteOverride(context, pkg, url)
                    else AppPilotPrefs.clearWebsiteOverride(context, pkg)
                }
            }
            override fun onCancelled(error: DatabaseError) { setStatus("Website sync error: ${error.message}") }
        }
        deviceRef.child("websites").addValueEventListener(websiteListener!!)
    }

    private fun listenFeature4() {
        feature4Listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val enabled = snapshot.getValue(Boolean::class.java) == true
                if (enabled && AppPilotPrefs.physicalBlockRecoveryOverride(context)) return
                if (!enabled) AppPilotPrefs.clearPhysicalBlockRecoveryOverride(context)
                AppPilotPrefs.setPhysicalBlockEnabled(context, enabled)
                RemoteService.instance?.refreshPhysicalBlock()
            }
            override fun onCancelled(error: DatabaseError) { setStatus("Feature 4 control sync error: ${error.message}") }
        }
        deviceRef.child("feature4Enabled").addValueEventListener(feature4Listener!!)
    }

    private fun listenCommands() {
        commandListener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) = receiveCommand(snapshot)
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) { setStatus("Command listener error: ${error.message}") }
        }
        commandRef.addChildEventListener(commandListener!!)
    }

    private fun receiveCommand(snapshot: DataSnapshot) {
        val commandId = snapshot.key ?: return
        val command = snapshot.child("command").getValue(String::class.java)?.trim()?.uppercase().orEmpty()
        val argument = snapshot.child("argument").getValue(String::class.java).orEmpty()
        if (command !in setOf("OPEN", "CLOSE", "FIND", "TAP", "SCROLL", "WAIT", "SCRAPE", "TYPE", "BACK", "HOME", "RECENTS", "NOTIFICATIONS", "QUICK_SETTINGS", "SWIPE", "LONG_PRESS")) {
            finishCommand(commandId, false, "Unsupported command: $command")
            return
        }
        val created = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L
        if (created > 0 && System.currentTimeMillis() - created > 10 * 60 * 1000L) {
            finishCommand(commandId, false, "Command expired before device received it")
            return
        }
        setStatus("Executing $command")
        main.post {
            executeCommand(command, argument) { ok, message ->
                finishCommand(commandId, ok, message)
            }
        }
    }

    private fun finishCommand(commandId: String, ok: Boolean, message: String) {
        resultRef.child(commandId).setValue(mapOf(
            "commandId" to commandId,
            "ok" to ok,
            "message" to message,
            "completedAt" to ServerValue.TIMESTAMP
        ))
        commandRef.child(commandId).removeValue()
        setStatus(if (ok) "Last command succeeded" else "Last command failed: $message")
    }

    private fun listenConnection() {
        connectionListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) == true
                deviceRef.updateChildren(mapOf("online" to connected, "lastSeen" to ServerValue.TIMESTAMP))
            }
            override fun onCancelled(error: DatabaseError) { setStatus("Firebase connection error: ${error.message}") }
        }
        databaseRoot.child(".info/connected").addValueEventListener(connectionListener!!)
    }

    private fun setStatus(message: String) {
        deviceRef.updateChildren(mapOf("status" to message, "lastSeen" to ServerValue.TIMESTAMP))
    }
}
