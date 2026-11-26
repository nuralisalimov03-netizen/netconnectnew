package com.example.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.example.model.AppIconStyle

/**
 * Switches Android home-screen launcher icon dynamically using <activity-alias> entries
 * in AndroidManifest.xml without disturbing .MainActivity deep-links or activity launch.
 */
object AppIconManager {
  private const val TAG = "AppIconManager"
  private const val PREFS_NAME = "netconnect_icon_prefs"
  private const val KEY_ACTIVE_ICON = "active_icon_style"

  private fun aliasClassName(style: AppIconStyle): String =
    when (style) {
      AppIconStyle.DEFAULT -> "com.example.LauncherDefault"
      AppIconStyle.GTA_6 -> "com.example.LauncherGta6"
      AppIconStyle.NEW_YEAR -> "com.example.LauncherNewYear"
      AppIconStyle.EASTER -> "com.example.LauncherEaster"
      AppIconStyle.GAMING -> "com.example.LauncherGaming"
    }

  fun getLastAppliedIcon(context: Context): AppIconStyle {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return AppIconStyle.safeValueOf(prefs.getString(KEY_ACTIVE_ICON, AppIconStyle.DEFAULT.name))
  }

  fun applyIconStyle(context: Context, targetStyle: AppIconStyle): Boolean {
    val appContext = context.applicationContext
    val pm = appContext.packageManager
    val pkg = appContext.packageName
    val targetAlias = aliasClassName(targetStyle)
    val targetComponent = ComponentName(pkg, targetAlias)

    // Check if target component is already active and no conflicting alias is enabled
    val currentState = pm.getComponentEnabledSetting(targetComponent)
    val isTargetActive =
      currentState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
        (targetStyle == AppIconStyle.DEFAULT && currentState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
    val allOtherDisabled =
      AppIconStyle.entries
        .filter { it != targetStyle }
        .all { other ->
          val state = pm.getComponentEnabledSetting(ComponentName(pkg, aliasClassName(other)))
          state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            (other != AppIconStyle.DEFAULT && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }
    if (isTargetActive && allOtherDisabled) {
      appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ACTIVE_ICON, targetStyle.name)
        .apply()
      return false
    }

    return try {
      // Enable target alias first so launcher never sees 0 active icons
      pm.setComponentEnabledSetting(
        targetComponent,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
      )
      AppIconStyle.entries
        .filter { it != targetStyle }
        .forEach { other ->
          pm.setComponentEnabledSetting(
            ComponentName(pkg, aliasClassName(other)),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
          )
        }
      appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ACTIVE_ICON, targetStyle.name)
        .apply()
      true
    } catch (e: Exception) {
      Log.w(TAG, "Failed to switch launcher icon to $targetStyle: ${e.message}")
      false
    }
  }
}
