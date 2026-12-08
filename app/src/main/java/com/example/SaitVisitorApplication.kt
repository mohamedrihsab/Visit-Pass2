package com.example

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import io.appwrite.views.CallbackActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide bridge that intercepts [CallbackActivity] before Appwrite's internal
 * WebAuthComponent can fail on OAuth2 token callbacks (`?userId=...&secret=...`)
 * and forwards the redirect URI directly to [MainActivity].
 */
object AppwriteOAuthCallbackBridge {
    private val _pendingCallbackUri = MutableStateFlow<Uri?>(null)
    val pendingCallbackUri: StateFlow<Uri?> = _pendingCallbackUri.asStateFlow()

    @Volatile
    private var lastDispatchedRawUri: String? = null

    @Volatile
    private var installed = false

    fun dispatchCallbackUri(uri: Uri?): Boolean {
        val raw = uri?.toString()?.trim().orEmpty()
        if (raw.isBlank() || !raw.startsWith("appwrite-callback-", ignoreCase = true)) {
            return false
        }
        synchronized(this) {
            if (raw == lastDispatchedRawUri && _pendingCallbackUri.value?.toString() == raw) {
                return false
            }
            lastDispatchedRawUri = raw
            _pendingCallbackUri.value = uri
            return true
        }
    }

    fun consumePendingCallbackUri(): Uri? {
        synchronized(this) {
            val current = _pendingCallbackUri.value
            _pendingCallbackUri.value = null
            return current
        }
    }

    fun clearLastDispatchedOnNewSignInAttempt() {
        synchronized(this) {
            lastDispatchedRawUri = null
            _pendingCallbackUri.value = null
        }
    }

    fun install(application: Application) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                    val data = activity.intent?.data
                    val isAppwriteScheme = data?.scheme?.startsWith("appwrite-callback-", ignoreCase = true) == true
                    if (activity is CallbackActivity || (activity !is MainActivity && isAppwriteScheme)) {
                        if (data != null && isAppwriteScheme) {
                            // Clear CallbackActivity's intent data before CallbackActivity.onCreate invokes
                            // WebAuthComponent.onCallback(), which otherwise throws "Authentication cookie missing!"
                            // on OAuth2 token flow callbacks (?userId=...&secret=...).
                            activity.intent = Intent()
                            dispatchCallbackUri(data)

                            val resumeIntent = Intent(activity, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                                this.data = data
                            }
                            try {
                                activity.startActivity(resumeIntent)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }

                override fun onActivityStarted(activity: Activity) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivityStopped(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            })
        }
    }
}

class SaitVisitorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppwriteOAuthCallbackBridge.install(this)
    }
}
