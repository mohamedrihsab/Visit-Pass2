package com.example.util

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Google Play-compliant helper for Kiosk Home Launcher toggling,
 * immersive system bar hiding, and Android Screen Pinning / Lock Task Mode
 * (which blocks the Notification Panel / Quick Settings shade, Home, and Recents).
 */
object KioskLockHelper {
    private const val TAG = "KioskLockHelper"
    private const val LAUNCHER_ALIAS_CLASS = "com.example.KioskLauncherAlias"

    private fun launcherComponent(context: Context): ComponentName {
        return ComponentName(context.packageName, LAUNCHER_ALIAS_CLASS)
    }

    /**
     * Returns true if the Kiosk Home Launcher activity-alias is currently enabled.
     */
    fun isLauncherAliasEnabled(context: Context): Boolean {
        return try {
            val state = context.packageManager.getComponentEnabledSetting(launcherComponent(context))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query launcher alias state: ${e.message}")
            false
        }
    }

    /**
     * Returns true if this app is currently set as the device's default Home Launcher.
     */
    fun isDefaultLauncher(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfo = context.packageManager.resolveActivity(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            val currentHomePkg = resolveInfo?.activityInfo?.packageName
            !currentHomePkg.isNullOrBlank() && currentHomePkg == context.packageName
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve default launcher: ${e.message}")
            false
        }
    }

    /**
     * Enables or disables the app's HOME launcher capability.
     * When disabled while set as default launcher, Android automatically reverts to the system launcher.
     */
    fun setLauncherEnabled(context: Context, enabled: Boolean): Boolean {
        return try {
            val newState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            context.packageManager.setComponentEnabledSetting(
                launcherComponent(context),
                newState,
                PackageManager.DONT_KILL_APP
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set launcher enabled=$enabled: ${e.message}")
            false
        }
    }

    /**
     * Opens Android's Default Home App settings screen (or Home chooser fallback)
     * so the Admin can select or change the default device launcher.
     */
    fun openHomeAppChooser(context: Context): Boolean {
        val homeSettingsIntent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(homeSettingsIntent)
            true
        } catch (_: Exception) {
            try {
                val chooser = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(chooser, "Select Home Launcher").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open Home app chooser: ${e.message}")
                false
            }
        }
    }

    /**
     * Opens Android Security Settings so the Admin can enable OS-level App/Screen Pinning
     * if it is turned off on the device.
     */
    fun openSecuritySettings(context: Context): Boolean {
        return try {
            context.startActivity(
                Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open Security settings: ${e.message}")
                false
            }
        }
    }

    /**
     * Returns true if Android Lock Task / Screen Pinning mode is currently active.
     */
    fun isLockTaskActive(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Hides or restores the system status bar (notification bar) and navigation bar
     * using AndroidX WindowInsetsControllerCompat.
     */
    fun applySystemBarsLock(activity: Activity, lock: Boolean) {
        try {
            val window = activity.window ?: return
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (lock) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(
                    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
                )
            } else {
                controller.show(
                    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to apply system bars lock=$lock: ${e.message}")
        }
    }

    /**
     * Engages Android Screen Pinning / Lock Task Mode so the Notification Panel,
     * Quick Settings shade, Home button, and Recents screen are disabled at the OS level.
     */
    fun startKioskLockTask(activity: Activity): Boolean {
        return try {
            if (!isLockTaskActive(activity)) {
                activity.startLockTask()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start Lock Task Mode: ${e.message}")
            false
        }
    }

    /**
     * Releases Android Screen Pinning / Lock Task Mode when exiting Kiosk Mode.
     */
    fun stopKioskLockTask(activity: Activity): Boolean {
        return try {
            if (isLockTaskActive(activity)) {
                activity.stopLockTask()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to stop Lock Task Mode: ${e.message}")
            false
        }
    }
}
