package com.vvtool.vitremote

import android.content.Context

/**
 * Each AppPilot feature has its own package selection. These values are stored
 * locally on this device and are not shared between the three features.
 */
object AppPilotPrefs {
    private const val FILE = "apppilot_settings"
    private const val DETECT = "detect_target_package"
    private const val AUTOMATION = "automation_target_package"
    private const val REMOTE = "remote_target_package"

    fun detectionTarget(context: Context): String = get(context, DETECT)
    fun automationTarget(context: Context): String = get(context, AUTOMATION)
    fun remoteTarget(context: Context): String = get(context, REMOTE)

    fun setDetectionTarget(context: Context, value: String) = put(context, DETECT, value)
    fun setAutomationTarget(context: Context, value: String) = put(context, AUTOMATION, value)
    fun setRemoteTarget(context: Context, value: String) = put(context, REMOTE, value)

    // Backward-compatible alias for older callers.
    fun target(context: Context): String = detectionTarget(context)
    fun setTarget(context: Context, value: String) = setDetectionTarget(context, value)

    private fun get(context: Context, key: String): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(key, "") ?: ""

    private fun put(context: Context, key: String, value: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(key, value).apply()
    }
}
