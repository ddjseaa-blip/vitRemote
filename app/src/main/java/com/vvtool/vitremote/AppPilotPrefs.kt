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
    private const val PHYSICAL_BLOCK = "physical_block_target_package"
    private const val PHYSICAL_BLOCK_ENABLED = "physical_block_enabled"
    private const val PHYSICAL_BLOCK_RECOVERY = "physical_block_recovery_override"

    fun detectionTarget(context: Context): String = get(context, DETECT)
    fun automationTarget(context: Context): String = get(context, AUTOMATION)
    fun remoteTarget(context: Context): String = get(context, REMOTE)
    fun physicalBlockTarget(context: Context): String = get(context, PHYSICAL_BLOCK)
    fun physicalBlockEnabled(context: Context): Boolean = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(PHYSICAL_BLOCK_ENABLED, false)
    fun physicalBlockRecoveryOverride(context: Context): Boolean = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(PHYSICAL_BLOCK_RECOVERY, false)

    fun setDetectionTarget(context: Context, value: String) = put(context, DETECT, value)
    fun setAutomationTarget(context: Context, value: String) = put(context, AUTOMATION, value)
    fun setRemoteTarget(context: Context, value: String) = put(context, REMOTE, value)
    fun setPhysicalBlockTarget(context: Context, value: String) = put(context, PHYSICAL_BLOCK, value)
    fun setPhysicalBlockEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(PHYSICAL_BLOCK_ENABLED, enabled)
            .putBoolean(PHYSICAL_BLOCK_RECOVERY, false)
            .apply()
    }
    fun setPhysicalBlockRecoveryOff(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(PHYSICAL_BLOCK_ENABLED, false)
            .putBoolean(PHYSICAL_BLOCK_RECOVERY, true)
            .apply()
    }
    fun clearPhysicalBlockRecoveryOverride(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(PHYSICAL_BLOCK_RECOVERY, false).apply()
    }

    // Backward-compatible alias for older callers.
    fun target(context: Context): String = detectionTarget(context)
    fun setTarget(context: Context, value: String) = setDetectionTarget(context, value)

    private fun get(context: Context, key: String): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(key, "") ?: ""

    private fun put(context: Context, key: String, value: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(key, value).apply()
    }
}
