package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import com.example.AppwriteOAuthCallbackBridge
import com.example.BuildConfig
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.appwrite.Client
import io.appwrite.ID
import io.appwrite.Query
import io.appwrite.enums.OAuthProvider
import io.appwrite.exceptions.AppwriteException
import io.appwrite.services.Account
import io.appwrite.services.TablesDB
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class AppwriteUser(
    val uid: String,
    val email: String,
    val displayName: String? = null
)

data class RemoteVisitorRecord(
    val entity: VisitorEntity,
    val remoteRowId: String,
    val kioskSessionId: String
)

sealed class AppwriteOAuthCallback {
    data class Success(
        val userId: String,
        val secret: String,
        val cookieKey: String? = null
    ) : AppwriteOAuthCallback()
    data class Failure(val message: String) : AppwriteOAuthCallback()
    data object Ignored : AppwriteOAuthCallback()
}

class AppwriteService(
    private val context: Context?,
    private val prefs: KioskPreferences = KioskPreferences(requireNotNull(context))
) {
    constructor(prefs: KioskPreferences) : this(null, prefs)

    private val TAG = "AppwriteService"
    private val gson = Gson()
    private val authMutex = Mutex()

    @Volatile
    private var lastConsumedOAuthSecret: String? = null

    class ProviderDisabledException(message: String) : IllegalStateException(message)

    companion object {
        private const val APPWRITE_SDK_COOKIE_PREFS = "myCookie"
        const val DATABASE_ID = "sait_visitor_db"
        const val DATABASE_NAME = "SAIT Visitor Pass DB"

        const val TABLE_VISITORS = "visitors"
        const val TABLE_ORG_SETTINGS = "org_settings"
        const val TABLE_PUBLIC_PORTAL = "public_portal"
        const val TABLE_EMAIL_LOGS = "email_logs"

        /**
         * Appwrite row IDs must be <= 36 chars, contain only [a-zA-Z0-9._-],
         * and not start with a special character.
         */
        internal fun toSafeRowId(raw: String, fallbackPrefix: String = "VIS"): String {
            val cleaned = raw.trim()
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .dropWhile { !it.isLetterOrDigit() }
            if (cleaned.isEmpty()) {
                return "${fallbackPrefix}_${System.currentTimeMillis()}".take(36)
            }
            if (cleaned.length <= 36) {
                return cleaned
            }
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            return "id_${digest.take(33)}"
        }

        fun buildGoogleOAuthCallbackRedirectUri(endpoint: String, projectId: String): String? {
            val cleanEndpoint = endpoint.trim().trimEnd('/')
            val cleanProject = projectId.trim()
            if (!cleanEndpoint.startsWith("https://", ignoreCase = true) || cleanProject.isBlank()) {
                return null
            }
            return "$cleanEndpoint/account/sessions/oauth2/callback/google/$cleanProject"
        }

        fun parseAppwriteErrorMessage(rawBody: String?, httpCode: Int = 0): Pair<String?, String> {
            val trimmed = rawBody?.trim().orEmpty()
            var errorType: String? = null
            var errorMsg: String? = null
            if (trimmed.startsWith("{")) {
                try {
                    val obj = JSONObject(trimmed)
                    errorType = obj.optString("type").takeIf { it.isNotBlank() }
                    errorMsg = obj.optString("message").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                }
            }
            if (errorType == "project_provider_disabled" || httpCode == 412) {
                return "project_provider_disabled" to (
                    "Error 412: Google OAuth2 is disabled in Appwrite Console (project_provider_disabled). Enable Google under Auth → Settings → OAuth2 Providers."
                )
            }
            return errorType to (errorMsg ?: "Appwrite OAuth2 error (HTTP $httpCode).")
        }

        fun buildGoogleOAuthUrl(endpoint: String, projectId: String): String? {
            val cleanEndpoint = endpoint.trim().trimEnd('/')
            val cleanProject = projectId.trim()
            if (!cleanEndpoint.startsWith("https://", ignoreCase = true) || cleanProject.isBlank()) {
                return null
            }
            val baseUrl = "$cleanEndpoint/account/tokens/oauth2/google".toHttpUrlOrNull() ?: return null
            if (!baseUrl.isHttps || baseUrl.host.isBlank()) return null
            val callbackBase = "appwrite-callback-$cleanProject"
            return baseUrl.newBuilder()
                .addQueryParameter("project", cleanProject)
                .addQueryParameter("success", "$callbackBase://auth/success")
                .addQueryParameter("failure", "$callbackBase://auth/failure")
                .build()
                .toString()
        }

        fun parseOAuthCallback(rawUri: String?, expectedProjectId: String): AppwriteOAuthCallback {
            val trimmed = rawUri?.trim().orEmpty()
            if (trimmed.isBlank()) return AppwriteOAuthCallback.Ignored
            val cleanProject = expectedProjectId.trim()
            if (cleanProject.isBlank()) return AppwriteOAuthCallback.Ignored
            val expectedScheme = "appwrite-callback-$cleanProject"
            val schemeDelimiterIdx = trimmed.indexOf("://")
            if (schemeDelimiterIdx <= 0) return AppwriteOAuthCallback.Ignored
            val actualScheme = trimmed.substring(0, schemeDelimiterIdx)
            if (!actualScheme.equals(expectedScheme, ignoreCase = true)) {
                return AppwriteOAuthCallback.Ignored
            }

            // Temporarily map custom scheme to https:// so RFC-3986 query parsing works cleanly on JVM & Android
            val normalizedHttp = "https://${trimmed.substring(schemeDelimiterIdx + 3)}"
                .toHttpUrlOrNull()
                ?: return AppwriteOAuthCallback.Failure("Invalid Google sign-in callback URI.")

            val errorParam = normalizedHttp.queryParameter("error")?.trim()
                ?: normalizedHttp.queryParameter("error_description")?.trim()
            if (!errorParam.isNullOrBlank()) {
                return AppwriteOAuthCallback.Failure(errorParam.take(180))
            }
            if (normalizedHttp.encodedPath.contains("failure", ignoreCase = true)) {
                return AppwriteOAuthCallback.Failure("Google sign-in was cancelled or declined.")
            }

            val tokenUserId = normalizedHttp.queryParameter("userId")?.trim().orEmpty()
                .ifBlank { normalizedHttp.queryParameter("tokenId")?.trim().orEmpty() }
            val cookieKey = normalizedHttp.queryParameter("key")?.trim().orEmpty().ifBlank { null }
            val userId = tokenUserId.ifBlank { cookieKey.orEmpty() }
            val secret = normalizedHttp.queryParameter("secret")?.trim().orEmpty()
            if (userId.isBlank() || secret.isBlank()) {
                return AppwriteOAuthCallback.Failure("Missing Appwrite OAuth credentials in callback.")
            }
            return AppwriteOAuthCallback.Success(
                userId = userId,
                secret = secret,
                cookieKey = if (tokenUserId.isBlank()) cookieKey else null
            )
        }
    }

    private fun resolveEndpoint(): String {
        val custom = prefs.customAppwriteEndpoint
        return if (custom.startsWith("https://", ignoreCase = true)) {
            custom.trimEnd('/')
        } else {
            BuildConfig.APPWRITE_ENDPOINT.trim().ifBlank { "https://fra.cloud.appwrite.io/v1" }
        }
    }

    private fun resolveProjectId(): String {
        val custom = prefs.customAppwriteProjectId
        return custom.ifBlank {
            BuildConfig.APPWRITE_PROJECT_ID.trim().ifBlank { "6b140a240030e4499891" }
        }
    }

    private fun resolveDatabaseId(): String {
        return prefs.customAppwriteDatabaseId.ifBlank { DATABASE_ID }
    }

    @Volatile
    private var runtimeEndpoint: String = resolveEndpoint()

    @Volatile
    private var runtimeProjectId: String = resolveProjectId()

    @Volatile
    private var runtimeDatabaseId: String = resolveDatabaseId()

    val endpoint: String
        get() = runtimeEndpoint

    val projectId: String
        get() = runtimeProjectId

    val databaseId: String
        get() = runtimeDatabaseId

    private val sharedConnectionPool: ConnectionPool by lazy {
        ConnectionPool(5, 5, TimeUnit.MINUTES)
    }

    private fun loadPersistedCookies(): List<Cookie> {
        val raw = prefs.appwriteSessionCookiesJson
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val now = System.currentTimeMillis()
            val list = mutableListOf<Cookie>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val expiresAt = obj.optLong("expiresAt", 0L)
                if (expiresAt <= now) continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val value = obj.optString("value")
                val domain = obj.optString("domain").takeIf { it.isNotBlank() } ?: continue
                val path = obj.optString("path", "/")
                val builder = Cookie.Builder()
                    .name(name)
                    .value(value)
                    .expiresAt(expiresAt)
                    .path(path)
                if (obj.optBoolean("hostOnly", false)) {
                    builder.hostOnlyDomain(domain)
                } else {
                    builder.domain(domain)
                }
                if (obj.optBoolean("secure", true)) builder.secure()
                if (obj.optBoolean("httpOnly", true)) builder.httpOnly()
                list.add(builder.build())
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCookiesLocked(cookies: List<Cookie>) {
        if (cookies.isEmpty()) {
            prefs.appwriteSessionCookiesJson = ""
            return
        }
        try {
            val arr = JSONArray()
            for (c in cookies) {
                arr.put(
                    JSONObject().apply {
                        put("name", c.name)
                        put("value", c.value)
                        put("expiresAt", c.expiresAt)
                        put("domain", c.domain)
                        put("path", c.path)
                        put("secure", c.secure)
                        put("httpOnly", c.httpOnly)
                        put("hostOnly", c.hostOnly)
                    }
                )
            }
            prefs.appwriteSessionCookiesJson = arr.toString()
        } catch (_: Exception) {
        }
    }

    private val sessionCookieJar = object : CookieJar {
        private val lock = Any()
        private val cookieStore: MutableList<Cookie> = loadPersistedCookies().toMutableList()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            synchronized(lock) {
                val now = System.currentTimeMillis()
                for (cookie in cookies) {
                    cookieStore.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
                    if (cookie.expiresAt > now && cookie.value.isNotBlank()) {
                        cookieStore.add(cookie)
                    }
                }
                persistCookiesLocked(cookieStore)
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            synchronized(lock) {
                val removed = cookieStore.removeAll { it.expiresAt <= now }
                if (removed) persistCookiesLocked(cookieStore)
                return cookieStore.filter { it.matches(url) }
            }
        }

        fun clear() {
            synchronized(lock) {
                cookieStore.clear()
                prefs.appwriteSessionCookiesJson = ""
            }
        }

        fun cookieHeaderFor(url: HttpUrl): String? {
            val matching = loadForRequest(url)
            return if (matching.isEmpty()) null else matching.joinToString("; ") { "${it.name}=${it.value}" }
        }
    }

    private fun buildSessionClient(appContext: Context): Client = Client(appContext.applicationContext)
        .setEndpoint(runtimeEndpoint)
        .setProject(runtimeProjectId)
        .apply {
            val savedSecret = prefs.appwriteSessionSecret
            if (savedSecret.isNotBlank()) {
                setSession(savedSecret)
            }
        }

    // Separate development-only client carrying X-Appwrite-Key exclusively for TablesDB operations
    // so Account OAuth2/Email session endpoints on sessionClient are never affected.
    private fun buildDevTablesClient(appContext: Context): Client? {
        if (!AppwriteDevIntegration.isEnabled) return null
        val client = Client(appContext.applicationContext)
            .setEndpoint(runtimeEndpoint)
            .setProject(runtimeProjectId)
        return if (AppwriteDevIntegration.applyDevAuthHeader(client)) client else null
    }

    // Primary user-session client for Appwrite Account login (Google OAuth / Email) & TablesDB operations
    @Volatile
    private var sessionClient: Client? = context?.let { buildSessionClient(it) }

    @Volatile
    private var sessionTablesDB: TablesDB? = sessionClient?.let { TablesDB(it) }

    @Volatile
    private var devTablesDB: TablesDB? = context?.let { buildDevTablesClient(it) }?.let { TablesDB(it) }

    @Volatile
    private var accountService: Account? = sessionClient?.let { Account(it) }

    private val tablesDB: TablesDB
        get() = devTablesDB ?: sessionTablesDB ?: throw IllegalStateException("Appwrite Client requires Android Context.")

    private val account: Account
        get() = accountService ?: throw IllegalStateException("Appwrite Account requires Android Context.")

    val isDevIntegrationActive: Boolean
        get() = AppwriteDevIntegration.isEnabled

    private val _lastSyncDiagnostic = MutableStateFlow<String?>(null)
    val lastSyncDiagnostic: StateFlow<String?> = _lastSyncDiagnostic.asStateFlow()

    @Volatile
    private var devUserManuallySignedOut = false

    @Volatile
    private var hasAutoProvisionedDevSchema = false

    fun reloadRuntimeConfig() {
        runtimeEndpoint = resolveEndpoint()
        runtimeProjectId = resolveProjectId()
        runtimeDatabaseId = resolveDatabaseId()
        hasAutoProvisionedDevSchema = false
        val rebuilt = context?.let { buildSessionClient(it) }
        sessionClient = rebuilt
        sessionTablesDB = rebuilt?.let { TablesDB(it) }
        devTablesDB = context?.let { buildDevTablesClient(it) }?.let { TablesDB(it) }
        accountService = rebuilt?.let { Account(it) }
    }

    private fun syncClientSessionCookiesAndHeaders(explicitSecret: String = "") {
        val client = sessionClient ?: return
        val clientCookies = try {
            client.getCookies(runtimeEndpoint)
        } catch (_: Exception) {
            emptyList()
        }
        if (clientCookies.isNotEmpty()) {
            runtimeEndpoint.toHttpUrlOrNull()?.let { httpUrl ->
                sessionCookieJar.saveFromResponse(httpUrl, clientCookies)
            }
        }
        val cookieSecret = clientCookies.firstOrNull {
            it.name.equals("a_session_$runtimeProjectId", ignoreCase = true) ||
                it.name.startsWith("a_session_", ignoreCase = true)
        }?.value?.trim().orEmpty()
        val resolvedSecret = explicitSecret.trim().ifBlank { cookieSecret }
        if (resolvedSecret.isNotBlank()) {
            prefs.appwriteSessionSecret = resolvedSecret
            client.setSession(resolvedSecret)
        }
    }

    @Volatile
    private var signedInAccountUser: AppwriteUser? = null

    val currentUser: AppwriteUser?
        get() = signedInAccountUser

    val currentUserId: String?
        get() = signedInAccountUser?.uid

    val isAuthenticated: Boolean
        get() = signedInAccountUser != null

    private var syncPollJob: Job? = null
    private var orgPollJob: Job? = null
    private var realtimeWebSocket: WebSocket? = null

    @Volatile
    private var isRealtimeSocketConnected = false

    private val wsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }

    private val preflightHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    suspend fun provisionDevTablesAndPermissions(force: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        if (!AppwriteDevIntegration.isEnabled) {
            return@withContext Result.failure(
                IllegalStateException("Development Appwrite API key is not configured.")
            )
        }
        if (!force && hasAutoProvisionedDevSchema) {
            return@withContext Result.success("Using Appwrite database '$runtimeDatabaseId' (tables & QR permissions verified).")
        }
        val result = AppwriteDevIntegration.ensureDatabaseTablesAndPermissions(
            endpoint = runtimeEndpoint,
            projectId = runtimeProjectId,
            preferredDatabaseId = runtimeDatabaseId
        )
        result.fold(
            onSuccess = { provisioned ->
                if (provisioned.databaseId.isNotBlank() && provisioned.databaseId != runtimeDatabaseId) {
                    runtimeDatabaseId = provisioned.databaseId
                    prefs.customAppwriteDatabaseId = provisioned.databaseId
                }
                hasAutoProvisionedDevSchema = true
                _lastSyncDiagnostic.value = null
                Result.success(provisioned.summary)
            },
            onFailure = { err ->
                _lastSyncDiagnostic.value = err.message ?: "Appwrite dev schema provisioning failed."
                Result.failure(err)
            }
        )
    }

    suspend fun pingServer(): Result<String> = withContext(Dispatchers.IO) {
        val client = sessionClient
            ?: return@withContext Result.failure(IllegalStateException("Appwrite Client requires Android Context."))
        try {
            val response = client.ping()
            Log.d(TAG, "Appwrite ping succeeded: $response")
            Result.success(response)
        } catch (e: Exception) {
            Log.w(TAG, "Appwrite startup ping notice: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun activateDevIntegrationSession(): AppwriteUser? = withContext(Dispatchers.IO) {
        authMutex.withLock {
            if (!AppwriteDevIntegration.isEnabled) return@withLock null
            devUserManuallySignedOut = false
            val devUser = AppwriteDevIntegration.devUser
            signedInAccountUser = devUser
            devUser
        }
    }

    suspend fun restoreSession(): AppwriteUser? = withContext(Dispatchers.IO) {
        authMutex.withLock {
            val acc = accountService
            if (acc != null) {
                try {
                    val user = acc.get()
                    syncClientSessionCookiesAndHeaders()
                    val mapped = AppwriteUser(
                        uid = user.id,
                        email = user.email,
                        displayName = user.name.ifBlank { user.email }
                    )
                    devUserManuallySignedOut = false
                    signedInAccountUser = mapped
                    return@withLock mapped
                } catch (_: Exception) {
                }
            }
            if (AppwriteDevIntegration.isEnabled && !devUserManuallySignedOut) {
                val devUser = AppwriteDevIntegration.devUser
                signedInAccountUser = devUser
                return@withLock devUser
            }
            signedInAccountUser = null
            null
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<AppwriteUser> = withContext(Dispatchers.IO) {
        authMutex.withLock {
            try {
                try {
                    account.deleteSession("current")
                } catch (_: Exception) {
                }
                sessionClient?.setSession("")
                val session = account.createEmailPasswordSession(
                    email = email.trim(),
                    password = password
                )
                syncClientSessionCookiesAndHeaders(session.secret)
                val user = account.get()
                val mapped = AppwriteUser(
                    uid = user.id,
                    email = user.email,
                    displayName = user.name.ifBlank { user.email }
                )
                signedInAccountUser = mapped
                Result.success(mapped)
            } catch (e: Exception) {
                Log.e(TAG, "Appwrite email sign-in failed", e)
                Result.failure(e)
            }
        }
    }

    suspend fun registerWithEmail(name: String, email: String, password: String): Result<AppwriteUser> = withContext(Dispatchers.IO) {
        try {
            account.create(
                userId = ID.unique(),
                email = email.trim(),
                password = password,
                name = name.trim().ifBlank { "SAIT Admin" }
            )
            signInWithEmail(email, password)
        } catch (e: Exception) {
            Log.e(TAG, "Appwrite account creation failed", e)
            Result.failure(e)
        }
    }

    fun buildGoogleOAuthLoginUrl(): Result<String> {
        val url = buildGoogleOAuthUrl(runtimeEndpoint, runtimeProjectId)
            ?: return Result.failure(IllegalStateException("Appwrite HTTPS endpoint or Project ID is invalid."))
        return Result.success(url)
    }

    /**
     * Checks Appwrite's OAuth2 token endpoint without following redirects to catch Error 412
     * (project_provider_disabled) cleanly in-app before opening Chrome Custom Tabs.
     */
    suspend fun checkGoogleProviderReady(): Result<Unit> = withContext(Dispatchers.IO) {
        val authUrl = buildGoogleOAuthUrl(runtimeEndpoint, runtimeProjectId)
            ?: return@withContext Result.failure(IllegalStateException("Appwrite HTTPS endpoint or Project ID is invalid."))
        try {
            val req = Request.Builder().url(authUrl).get().build()
            preflightHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 412) {
                    val (_, msg) = parseAppwriteErrorMessage(resp.body?.string(), 412)
                    return@withContext Result.failure(ProviderDisabledException(msg))
                }
                if (resp.code >= 400) {
                    val (errType, msg) = parseAppwriteErrorMessage(resp.body?.string(), resp.code)
                    return@withContext if (errType == "project_provider_disabled") {
                        Result.failure(ProviderDisabledException(msg))
                    } else {
                        Result.failure(IllegalStateException(msg))
                    }
                }
            }
        } catch (_: Exception) {
            // Fail open on transient network timeouts so the browser/Custom Tab flow can still proceed.
        }
        Result.success(Unit)
    }

    /**
     * Initiates the Appwrite Android SDK OAuth2 token flow:
     * Calls Account.createOAuth2Token (which launches Custom Tabs for OAuthProvider.GOOGLE).
     * When the browser redirects back to appwrite-callback-<projectId>://auth/success?userId=...&secret=...,
     * [AppwriteOAuthCallbackBridge] intercepts CallbackActivity and delivers the URI to
     * [completeOAuthSession], which calls account.createSession(userId, secret) and account.get().
     */
    suspend fun startGoogleOAuth2TokenFlow(activity: ComponentActivity): Result<Unit> {
        AppwriteOAuthCallbackBridge.clearLastDispatchedOnNewSignInAttempt()
        val preflight = checkGoogleProviderReady()
        if (preflight.isFailure) {
            return Result.failure(preflight.exceptionOrNull() ?: IllegalStateException("Google sign-in unavailable."))
        }

        val callbackBase = "appwrite-callback-$runtimeProjectId"
        val successUrl = "$callbackBase://auth/success"
        val failureUrl = "$callbackBase://auth/failure"

        return try {
            account.createOAuth2Token(
                activity = activity,
                provider = OAuthProvider.GOOGLE,
                success = successUrl,
                failure = failureUrl
            )
            Result.success(Unit)
        } catch (e: AppwriteException) {
            val msg = e.message.orEmpty()
            if (e.code == 412 || e.type == "project_provider_disabled" || msg.contains("project_provider_disabled", ignoreCase = true)) {
                Result.failure(
                    ProviderDisabledException(
                        "Error 412: Google OAuth2 is disabled in Appwrite Console (project_provider_disabled). Enable Google under Auth → Settings → OAuth2 Providers."
                    )
                )
            } else if (msg.contains("Authentication cookie missing", ignoreCase = true)) {
                // Handled by completeOAuthSession(userId, secret) via AppwriteOAuthCallbackBridge
                Result.success(Unit)
            } else {
                Result.failure(e)
            }
        } catch (e: IllegalStateException) {
            // WebAuthComponent.onResume prematurely throws IllegalStateException("User cancelled login")
            // 200ms after launching Chrome Custom Tabs while the user is still signing in inside the browser.
            if (e.message?.contains("User cancelled login", ignoreCase = true) == true) {
                Result.success(Unit)
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            // Fallback to launching browser directly if WebAuthComponent failed to launch
            val fallbackUrl = buildGoogleOAuthUrl(runtimeEndpoint, runtimeProjectId)
            if (fallbackUrl != null) {
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
                    Result.success(Unit)
                } catch (err: Exception) {
                    Result.failure(err)
                }
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun completeOAuthSession(
        userId: String,
        secret: String,
        cookieKey: String? = null
    ): Result<AppwriteUser> = withContext(Dispatchers.IO) {
        authMutex.withLock {
            try {
                val cleanUserId = userId.trim()
                val cleanSecret = secret.trim()
                if (cleanUserId.isBlank() || cleanSecret.isBlank()) {
                    return@withLock Result.failure(IllegalArgumentException("Invalid Google OAuth session callback."))
                }

                // Prevent duplicate consumption of one-time Appwrite OAuth2 tokens
                val existingUser = signedInAccountUser
                if (cleanSecret == lastConsumedOAuthSecret && existingUser != null) {
                    return@withLock Result.success(existingUser)
                }

                try {
                    account.deleteSession("current")
                } catch (_: Exception) {
                }
                sessionClient?.setSession("")

                if (!cookieKey.isNullOrBlank()) {
                    val endpointHttpUrl = runtimeEndpoint.toHttpUrlOrNull()
                    if (endpointHttpUrl != null) {
                        val cookie = Cookie.Builder()
                            .name(cookieKey.trim())
                            .value(cleanSecret)
                            .domain(endpointHttpUrl.host)
                            .path("/")
                            .httpOnly()
                            .apply { if (endpointHttpUrl.isHttps) secure() }
                            .build()
                        sessionClient?.getHttpClient()?.cookieJar?.saveFromResponse(endpointHttpUrl, listOf(cookie))
                        sessionCookieJar.saveFromResponse(endpointHttpUrl, listOf(cookie))
                    }
                    syncClientSessionCookiesAndHeaders(cleanSecret)
                } else {
                    val session = account.createSession(
                        userId = cleanUserId,
                        secret = cleanSecret
                    )
                    syncClientSessionCookiesAndHeaders(session.secret)
                }

                val user = account.get()
                val mapped = AppwriteUser(
                    uid = user.id,
                    email = user.email,
                    displayName = user.name.ifBlank { user.email }
                )
                lastConsumedOAuthSecret = cleanSecret
                signedInAccountUser = mapped
                Result.success(mapped)
            } catch (e: Exception) {
                Log.e(TAG, "Appwrite Google OAuth sign-in failed", e)
                Result.failure(e)
            }
        }
    }

    suspend fun signOutAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        authMutex.withLock {
            try {
                accountService?.deleteSession("current")
            } catch (_: Exception) {
            }
            lastConsumedOAuthSecret = null
            devUserManuallySignedOut = true
            signedInAccountUser = null
            _lastSyncDiagnostic.value = null
            prefs.clearAppwriteSessionAuth()
            sessionCookieJar.clear()
            try {
                context?.applicationContext
                    ?.getSharedPreferences(APPWRITE_SDK_COOKIE_PREFS, Context.MODE_PRIVATE)
                    ?.edit()
                    ?.clear()
                    ?.apply()
            } catch (_: Exception) {
            }
            val rebuilt = context?.let { buildSessionClient(it) }
            sessionClient = rebuilt
            sessionTablesDB = rebuilt?.let { TablesDB(it) }
            devTablesDB = context?.let { buildDevTablesClient(it) }?.let { TablesDB(it) }
            accountService = rebuilt?.let { Account(it) }
            Result.success(Unit)
        }
    }

    suspend fun testSessionTablesDbConnection(): Result<String> = withContext(Dispatchers.IO) {
        if (signedInAccountUser == null) {
            return@withContext Result.failure(IllegalStateException("Please sign in with your Appwrite account first."))
        }
        try {
            val res = tablesDB.listRows(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_VISITORS,
                queries = listOf(Query.limit(1))
            )
            Result.success("Appwrite session verified (${res.total} cloud visitor record(s)).")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun buildVisitorCloudPayload(visitor: VisitorEntity, uid: String): HashMap<String, Any?> {
        val payload = hashMapOf<String, Any?>(
            "passNumber" to visitor.passNumber.take(64),
            "branchName" to visitor.branchName.take(120),
            "branchCode" to visitor.branchCode.take(40),
            "fullName" to visitor.fullName.take(120),
            "mobileNumber" to visitor.mobileNumber.take(40),
            "companyName" to visitor.companyName.take(120),
            "visitType" to visitor.visitType.take(40),
            "department" to visitor.department.take(80),
            "purpose" to visitor.purpose.take(150),
            "personToMeet" to visitor.personToMeet.take(120),
            "email" to visitor.email.take(160),
            "status" to visitor.status.take(32),
            "checkInFormattedTime" to visitor.checkInFormattedTime.take(64),
            "userId" to uid.take(64),
            "timestamp" to visitor.timestamp
        )
        val cleanCheckOut = visitor.checkOutFormattedTime?.trim().orEmpty()
        if (cleanCheckOut.isNotBlank()) {
            payload["checkOutFormattedTime"] = cleanCheckOut.take(64)
        }
        return payload
    }

    private suspend fun writeVisitorRowResilient(rowId: String, initialPayload: HashMap<String, Any?>) {
        val payload = HashMap(initialPayload)
        var attempts = 0
        while (attempts < 4) {
            attempts++
            try {
                try {
                    tablesDB.upsertRow(
                        databaseId = runtimeDatabaseId,
                        tableId = TABLE_VISITORS,
                        rowId = rowId,
                        data = payload
                    )
                } catch (upsertErr: AppwriteException) {
                    if (upsertErr.code == 401 || upsertErr.code == 403 || upsertErr.code == 405) {
                        // Fallback when table permissions allow create or update individually
                        try {
                            tablesDB.createRow(
                                databaseId = runtimeDatabaseId,
                                tableId = TABLE_VISITORS,
                                rowId = rowId,
                                data = payload
                            )
                        } catch (createErr: AppwriteException) {
                            if (createErr.code == 409) {
                                tablesDB.updateRow(
                                    databaseId = runtimeDatabaseId,
                                    tableId = TABLE_VISITORS,
                                    rowId = rowId,
                                    data = payload
                                )
                            } else {
                                throw createErr
                            }
                        }
                    } else {
                        throw upsertErr
                    }
                }
                return
            } catch (e: AppwriteException) {
                // If an optional column is missing from a manually-created table, strip that column and retry
                val unknownColMatch = Regex(
                    """Unknown (?:attribute|column):\s*"?([A-Za-z0-9_]+)"?""",
                    RegexOption.IGNORE_CASE
                ).find(e.message.orEmpty())
                val unknownKey = unknownColMatch?.groupValues?.getOrNull(1)
                if (e.code == 400 && !unknownKey.isNullOrBlank() && payload.containsKey(unknownKey)) {
                    payload.remove(unknownKey)
                    continue
                }
                throw e
            }
        }
    }

    suspend fun saveVisitorToCloud(visitor: VisitorEntity): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Result.failure(
            IllegalStateException("Sign in to your Appwrite account in Admin Dashboard to sync.")
        )
        try {
            val rawDocId = if (visitor.passNumber.isNotBlank()) visitor.passNumber else "VIS_${visitor.id}_${visitor.timestamp}"
            val rowId = toSafeRowId(rawDocId)
            val payload = buildVisitorCloudPayload(visitor, uid)

            writeVisitorRowResilient(rowId, payload)
            _lastSyncDiagnostic.value = null
            Log.d(TAG, "Visitor synced to Appwrite TablesDB: $rowId (db=$runtimeDatabaseId)")
            Result.success(rowId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save visitor to Appwrite", e)
            _lastSyncDiagnostic.value = "Cloud visitor save failed: ${e.message ?: "Appwrite error"}"
            Result.failure(e)
        }
    }

    suspend fun deleteVisitorFromCloud(visitor: VisitorEntity): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthenticated) return@withContext Result.failure(IllegalStateException("Not configured"))
        try {
            val rawDocId = if (visitor.passNumber.isNotBlank()) visitor.passNumber else "VIS_${visitor.id}_${visitor.timestamp}"
            val rowId = toSafeRowId(rawDocId)
            try {
                tablesDB.deleteRow(databaseId = runtimeDatabaseId, tableId = TABLE_VISITORS, rowId = rowId)
            } catch (e: AppwriteException) {
                if (e.code != 404) throw e
            }

            if (visitor.passNumber.isNotBlank()) {
                try {
                    val matching = tablesDB.listRows(
                        databaseId = runtimeDatabaseId,
                        tableId = TABLE_VISITORS,
                        queries = listOf(Query.equal("passNumber", visitor.passNumber), Query.limit(25))
                    )
                    for (row in matching.rows) {
                        if (row.id != rowId) {
                            try {
                                tablesDB.deleteRow(databaseId = runtimeDatabaseId, tableId = TABLE_VISITORS, rowId = row.id)
                            } catch (_: Exception) {}
                        }
                    }
                } catch (_: Exception) {}
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete visitor from Appwrite", e)
            Result.failure(e)
        }
    }

    suspend fun deleteObsoletePassDocument(obsoletePassOrDocId: String) = withContext(Dispatchers.IO) {
        if (!isAuthenticated || obsoletePassOrDocId.isBlank()) return@withContext
        try {
            val safeId = toSafeRowId(obsoletePassOrDocId)
            tablesDB.deleteRow(databaseId = runtimeDatabaseId, tableId = TABLE_VISITORS, rowId = safeId)
        } catch (_: Exception) {
        }
    }

    suspend fun deduplicateRemoteVisitors() = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext
        try {
            val rows = listAllVisitorRows(uid)
            val grouped = rows.groupBy { data ->
                val name = (data["fullName"] as? String ?: "").trim().lowercase()
                val mobile = (data["mobileNumber"] as? String ?: "").trim()
                val ts = (data["timestamp"] as? Number)?.toLong() ?: 0L
                "$name|$mobile|$ts"
            }
            for ((_, group) in grouped) {
                if (group.size > 1) {
                    val sorted = group.sortedBy { data ->
                        val p = (data["passNumber"] as? String) ?: (data["\$id"] as? String) ?: ""
                        val seq = p.takeLast(4).toIntOrNull() ?: 9999
                        if (seq in 1..999) seq else 10000 + seq
                    }
                    for (dup in sorted.drop(1)) {
                        val rowId = dup["\$id"] as? String ?: continue
                        try {
                            tablesDB.deleteRow(databaseId = runtimeDatabaseId, tableId = TABLE_VISITORS, rowId = rowId)
                        } catch (_: Exception) {}
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Remote deduplication note: ${e.message}")
        }
    }

    suspend fun clearAllVisitorsFromCloud(): Result<Int> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Result.failure(
            IllegalStateException("Sign in to Appwrite before clearing database logs.")
        )
        try {
            val rows = if (devTablesDB != null) {
                fetchRowsPaged(emptyList())
            } else {
                listAllVisitorRows(uid)
            }
            var deletedCount = 0
            var failedCount = 0
            var firstFailure: Exception? = null
            for (row in rows) {
                val rowId = row["\$id"] as? String ?: continue
                try {
                    tablesDB.deleteRow(
                        databaseId = runtimeDatabaseId,
                        tableId = TABLE_VISITORS,
                        rowId = rowId
                    )
                    deletedCount++
                } catch (e: AppwriteException) {
                    if (e.code != 404) {
                        failedCount++
                        if (firstFailure == null) firstFailure = e
                    }
                } catch (e: Exception) {
                    failedCount++
                    if (firstFailure == null) firstFailure = e
                }
            }
            if (failedCount > 0) {
                val msg = firstFailure?.message ?: "Appwrite denied deleting $failedCount row(s). Check Delete permission on 'visitors'."
                _lastSyncDiagnostic.value = "Clear database logs failed: $msg"
                return@withContext Result.failure(IllegalStateException(msg))
            }
            _lastSyncDiagnostic.value = null
            Result.success(deletedCount)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear all visitors from Appwrite", e)
            _lastSyncDiagnostic.value = "Clear database logs failed: ${e.message ?: "Appwrite error"}"
            Result.failure(e)
        }
    }

    suspend fun updateCheckOutInCloud(passNumber: String, checkOutTime: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthenticated) return@withContext Result.failure(IllegalStateException("Not configured"))
        try {
            val rowId = toSafeRowId(passNumber)
            tablesDB.updateRow(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_VISITORS,
                rowId = rowId,
                data = mapOf(
                    "status" to "CHECKED_OUT",
                    "checkOutFormattedTime" to checkOutTime.take(64)
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update checkout in Appwrite", e)
            Result.failure(e)
        }
    }

    internal fun buildPublicBranchesPayload(
        branches: List<Branch>,
        activeBranchId: String?,
        activeQrSession: String?,
        nowMs: Long
    ): List<Map<String, Any?>> {
        val cleanQrSession = activeQrSession?.trim().orEmpty()
        return branches.map { b ->
            val isActiveQrBranch = activeBranchId != null && b.id == activeBranchId && cleanQrSession.isNotBlank()
            mapOf(
                "id" to b.id,
                "name" to b.name,
                "shortCode" to b.shortCode,
                "city" to b.city,
                "subtitle" to b.subtitle,
                "countryCode" to b.countryCode,
                "facilityLocation" to b.facilityLocation,
                "departments" to b.defaultDepartments,
                "safetyGuidelines" to b.safetyGuidelines,
                "safetyHelpline" to b.safetyHelpline,
                "safetyContactName" to b.safetyContactName,
                "emergencyExitDrawingUri" to b.emergencyExitDrawingUri,
                "activeQrSession" to if (isActiveQrBranch) cleanQrSession else "",
                "activeQrUpdatedAtMs" to if (isActiveQrBranch) nowMs else 0L
            )
        }
    }

    suspend fun publishActiveQrSession(
        branches: List<Branch>,
        activeBranchId: String,
        activeQrSession: String,
        visitPurposes: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Result.failure(
            IllegalStateException("Appwrite is not configured yet.")
        )
        try {
            val nowMs = System.currentTimeMillis()
            val tenantRowId = toSafeRowId(uid, "ORG")
            val purposesJson = gson.toJson(visitPurposes.ifEmpty { BranchRegistry.DEFAULT_VISIT_PURPOSES })
            val publicBranches = buildPublicBranchesPayload(
                branches = branches,
                activeBranchId = activeBranchId,
                activeQrSession = activeQrSession,
                nowMs = nowMs
            )
            val publicPayload = mapOf(
                "tenantId" to uid.take(64),
                "branchesJson" to gson.toJson(publicBranches),
                "visitPurposesJson" to purposesJson,
                "updatedAtMs" to nowMs
            )
            tablesDB.upsertRow(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_PUBLIC_PORTAL,
                rowId = tenantRowId,
                data = publicPayload
            )
            _lastSyncDiagnostic.value = null
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to publish active QR session to Appwrite: ${e.message}")
            _lastSyncDiagnostic.value = "QR portal publish failed: ${e.message ?: "Appwrite error"}"
            Result.failure(e)
        }
    }

    suspend fun fetchActiveQrSessionFromCloud(preferredBranchId: String? = null): String? = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext null
        try {
            val tenantRowId = toSafeRowId(uid, "ORG")
            val row = tablesDB.getRow(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_PUBLIC_PORTAL,
                rowId = tenantRowId
            )
            val branchesJson = row.data["branchesJson"] as? String ?: return@withContext null
            val arr = JSONArray(branchesJson)
            var fallbackSession: String? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val session = obj.optString("activeQrSession").trim()
                if (session.isBlank()) continue
                if (!preferredBranchId.isNullOrBlank() && obj.optString("id").equals(preferredBranchId, ignoreCase = true)) {
                    return@withContext session
                }
                if (fallbackSession == null) {
                    fallbackSession = session
                }
            }
            fallbackSession
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveOrganizationConfig(
        branches: List<Branch>,
        departmentEmails: Map<String, String>,
        activeBranchName: String? = null,
        adminPin: String? = null,
        receptionistPin: String? = null,
        autoResetSeconds: Int? = null,
        themeMode: String? = null,
        encryptedSmtpBlob: String? = null,
        visitPurposes: List<String>? = null,
        screenTimeoutMinutes: Int? = null,
        activeBranchId: String? = null,
        activeQrSession: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Result.failure(
            IllegalStateException("Appwrite is not configured yet.")
        )
        try {
            val branchesJson = BranchRegistry.branchesToJson(branches)
            val emailsJson = gson.toJson(departmentEmails)
            val purposesJson = gson.toJson(visitPurposes ?: BranchRegistry.DEFAULT_VISIT_PURPOSES)
            val nowMs = System.currentTimeMillis()

            val privatePayload = hashMapOf<String, Any?>(
                "tenantId" to uid.take(64),
                "branchesJson" to branchesJson,
                "departmentEmailsJson" to emailsJson,
                "visitPurposesJson" to purposesJson,
                "activeBranchName" to activeBranchName?.take(120),
                "adminPin" to adminPin?.take(16),
                "receptionistPin" to receptionistPin?.take(16),
                "autoResetSeconds" to autoResetSeconds,
                "screenTimeoutMinutes" to screenTimeoutMinutes,
                "updatedByEmail" to (signedInAccountUser?.email ?: ""),
                "updatedAtMs" to nowMs
            )
            if (!encryptedSmtpBlob.isNullOrBlank()) {
                privatePayload["smtpConfigEncrypted"] = encryptedSmtpBlob
            }

            val tenantRowId = toSafeRowId(uid, "ORG")
            tablesDB.upsertRow(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_ORG_SETTINGS,
                rowId = tenantRowId,
                data = privatePayload
            )

            val resolvedActiveId = activeBranchId ?: branches.find {
                activeBranchName != null && it.name.equals(activeBranchName, ignoreCase = true)
            }?.id
            // Public lobby-only record (never contains PINs, emails, or SMTP credentials)
            val publicBranches = buildPublicBranchesPayload(
                branches = branches,
                activeBranchId = resolvedActiveId,
                activeQrSession = activeQrSession,
                nowMs = nowMs
            )
            val publicPayload = mapOf(
                "tenantId" to uid.take(64),
                "branchesJson" to gson.toJson(publicBranches),
                "visitPurposesJson" to purposesJson,
                "updatedAtMs" to nowMs
            )
            tablesDB.upsertRow(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_PUBLIC_PORTAL,
                rowId = tenantRowId,
                data = publicPayload
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save organization config to Appwrite", e)
            Result.failure(e)
        }
    }

    suspend fun recordEmailNotification(
        visitorPassNumber: String,
        branchName: String,
        department: String,
        recipients: List<String>,
        subject: String,
        body: String,
        htmlBody: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Result.failure(
            IllegalStateException("Appwrite is not configured yet.")
        )
        try {
            val boundedRecipients = recipients.map { it.trim() }.filter { it.contains("@") }.distinct().take(10)
            val logPayload = mapOf(
                "tenantId" to uid.take(64),
                "passNumber" to visitorPassNumber.take(64),
                "branchName" to branchName.take(120),
                "department" to department.take(80),
                "recipientsJson" to gson.toJson(boundedRecipients),
                "subject" to subject.trim().take(255),
                "body" to body.take(16384),
                "status" to "DISPATCHED",
                "timestamp" to System.currentTimeMillis()
            )
            tablesDB.createRow(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_EMAIL_LOGS,
                rowId = ID.unique(),
                data = logPayload
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Email log not saved to Appwrite: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun fetchRowsPaged(baseQueries: List<String>): List<Map<String, Any?>> {
        val collected = mutableListOf<Map<String, Any?>>()
        var cursor: String? = null
        while (true) {
            val queries = mutableListOf(Query.limit(100))
            queries.addAll(baseQueries)
            if (cursor != null) {
                queries.add(Query.cursorAfter(cursor))
            }
            val result = tablesDB.listRows(
                databaseId = runtimeDatabaseId,
                tableId = TABLE_VISITORS,
                queries = queries
            )
            if (result.rows.isEmpty()) break
            for (row in result.rows) {
                val mutable = row.data.toMutableMap()
                mutable["\$id"] = row.id
                collected.add(mutable)
            }
            if (result.rows.size < 100) break
            cursor = result.rows.last().id
        }
        return collected
    }

    private suspend fun listAllVisitorRows(uid: String): List<Map<String, Any?>> {
        return try {
            fetchRowsPaged(listOf(Query.orderDesc("timestamp"), Query.equal("userId", uid)))
        } catch (e: AppwriteException) {
            if (e.code != 400) throw e
            // Fallback when timestamp/userId indexes are still building or absent in TablesDB
            try {
                fetchRowsPaged(listOf(Query.equal("userId", uid)))
                    .sortedByDescending { (it["timestamp"] as? Number)?.toLong() ?: 0L }
            } catch (inner: AppwriteException) {
                if (inner.code != 400) throw inner
                fetchRowsPaged(emptyList())
                    .filter { (it["userId"] as? String)?.trim() == uid }
                    .sortedByDescending { (it["timestamp"] as? Number)?.toLong() ?: 0L }
            }
        }
    }

    internal fun parseVisitorRow(data: Map<String, Any?>): RemoteVisitorRecord? {
        val fullName = (data["fullName"] as? String)?.trim() ?: return null
        if (fullName.isBlank()) return null
        val rowId = (data["\$id"] as? String) ?: ""
        val passNumber = (data["passNumber"] as? String)?.ifBlank { rowId } ?: rowId
        val branchName = (data["branchName"] as? String) ?: "Sait FZCO - Dubai"
        val branchCode = (data["branchCode"] as? String) ?: "SAIT-DXB"
        val mobileNumber = (data["mobileNumber"] as? String) ?: ""
        val companyName = (data["companyName"] as? String) ?: ""
        val rawVisitType = (data["visitType"] as? String) ?: "Walk-In"
        val explicitSession = (data["kioskSessionId"] as? String)?.trim().orEmpty()
        val passSession = if (passNumber.startsWith("WEB-REG-KS-", ignoreCase = true)) {
            passNumber.substring("WEB-REG-".length).trim()
        } else {
            ""
        }
        val rowIdSession = if (rowId.startsWith("KS-", ignoreCase = true)) rowId.trim() else ""
        val kioskSessionId = explicitSession.ifBlank { passSession }.ifBlank { rowIdSession }
        val isQrEntry = rawVisitType.contains("(QR)", ignoreCase = true) ||
            passNumber.startsWith("WEB-REG-", ignoreCase = true) ||
            kioskSessionId.isNotBlank()
        val visitType = if (isQrEntry && !rawVisitType.contains("(QR)", ignoreCase = true)) {
            "${rawVisitType.trim()} (QR)"
        } else {
            rawVisitType
        }
        val department = (data["department"] as? String) ?: "PROJECTS"
        val purpose = (data["purpose"] as? String) ?: "Meeting"
        val personToMeet = (data["personToMeet"] as? String) ?: ""
        val email = (data["email"] as? String) ?: ""
        val status = (data["status"] as? String) ?: "CHECKED_IN"
        val checkInTime = (data["checkInFormattedTime"] as? String) ?: ""
        val checkOutTime = data["checkOutFormattedTime"] as? String
        val timestamp = (data["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()

        val entity = VisitorEntity(
            id = 0,
            passNumber = passNumber,
            branchName = branchName,
            branchCode = branchCode,
            fullName = fullName,
            mobileNumber = mobileNumber,
            companyName = companyName,
            visitType = visitType,
            department = department,
            purpose = purpose,
            personToMeet = personToMeet,
            email = email,
            timestamp = timestamp,
            checkInFormattedTime = checkInTime,
            checkOutFormattedTime = checkOutTime,
            status = status,
            isSyncedToGoogleForm = true
        )
        return RemoteVisitorRecord(
            entity = entity,
            remoteRowId = rowId,
            kioskSessionId = kioskSessionId
        )
    }

    private val immediateSyncTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun triggerImmediateSync() {
        immediateSyncTrigger.tryEmit(Unit)
    }

    fun startRealtimeMultiDeviceSync(
        scope: CoroutineScope,
        getActiveTouchlessSession: (() -> String)? = null,
        onVisitorDeleted: (suspend (String) -> Unit)? = null,
        onVisitorUpsert: suspend (RemoteVisitorRecord) -> Unit
    ) {
        syncPollJob?.cancel()
        isRealtimeSocketConnected = false
        realtimeWebSocket?.close(1000, "Restarting sync")
        realtimeWebSocket = null

        val uid = currentUserId ?: return

        val knownPassNumbers = mutableSetOf<String>()
        val syncPullMutex = Mutex()

        suspend fun pullLatestOnce() {
            syncPullMutex.withLock {
                try {
                    val rows = listAllVisitorRows(uid)
                    val seenRowIds = mutableSetOf<String>()
                    val remotePasses = mutableSetOf<String>()
                    for (data in rows) {
                        val parsed = parseVisitorRow(data) ?: continue
                        if (parsed.remoteRowId.isNotBlank()) seenRowIds.add(parsed.remoteRowId)
                        remotePasses.add(parsed.entity.passNumber)
                        onVisitorUpsert(parsed)
                    }

                    // Direct deterministic lookup for the active QR session row so web submissions
                    // are picked up even if TablesDB query indexes lag or userId index isn't ready.
                    val activeSession = getActiveTouchlessSession?.invoke()?.trim().orEmpty()
                    var directPermissionError: String? = null
                    if (activeSession.isNotBlank()) {
                        val expectedRowId = toSafeRowId(activeSession)
                        if (expectedRowId !in seenRowIds) {
                            try {
                                val directRow = tablesDB.getRow(
                                    databaseId = runtimeDatabaseId,
                                    tableId = TABLE_VISITORS,
                                    rowId = expectedRowId
                                )
                                val mutable = directRow.data.toMutableMap()
                                mutable["\$id"] = directRow.id
                                parseVisitorRow(mutable)?.let { parsed ->
                                    remotePasses.add(parsed.entity.passNumber)
                                    onVisitorUpsert(parsed)
                                }
                            } catch (directErr: AppwriteException) {
                                if (directErr.code == 401 || directErr.code == 403) {
                                    directPermissionError =
                                        "Appwrite blocked reading QR check-in (HTTP ${directErr.code}). Disable Row Security on 'visitors' and allow Read/Update/Delete for Users."
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }

                    if (knownPassNumbers.isNotEmpty()) {
                        val deleted = knownPassNumbers - remotePasses
                        for (pass in deleted) {
                            onVisitorDeleted?.invoke(pass)
                        }
                    }
                    knownPassNumbers.clear()
                    knownPassNumbers.addAll(remotePasses)
                    _lastSyncDiagnostic.value = directPermissionError
                } catch (e: Exception) {
                    Log.w(TAG, "Visitor sync poll notice: ${e.message}")
                    _lastSyncDiagnostic.value = "Visitor sync paused: ${e.message ?: "Check Appwrite table permissions"}"
                }
            }
        }

        // Open WebSocket Realtime listener for instant session-based updates (strictly WSS/TLS)
        try {
            if (!endpoint.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("Refusing non-TLS realtime WebSocket endpoint.")
            }
            val wsBase = "wss://${endpoint.substring("https://".length).trimEnd('/')}"
            val visitorChannel = "databases.$runtimeDatabaseId.tables.$TABLE_VISITORS.rows"
            val wsUrl = "$wsBase/realtime?project=$projectId&channels[]=$visitorChannel"
            val reqBuilder = Request.Builder().url(wsUrl)
            endpoint.toHttpUrlOrNull()?.let { httpUrl ->
                sessionCookieJar.cookieHeaderFor(httpUrl)?.let { cookieHeader ->
                    reqBuilder.header("Cookie", cookieHeader)
                }
            }
            val secret = prefs.appwriteSessionSecret
            if (secret.isNotBlank()) {
                reqBuilder.header("X-Appwrite-Session", secret)
            }
            realtimeWebSocket = wsClient.newWebSocket(reqBuilder.build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    isRealtimeSocketConnected = true
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        val root = JSONObject(text)
                        if (root.optString("type") == "event") {
                            scope.launch(Dispatchers.IO) {
                                pullLatestOnce()
                            }
                        }
                    } catch (_: Exception) {
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    isRealtimeSocketConnected = false
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    isRealtimeSocketConnected = false
                }
            })
        } catch (e: Exception) {
            isRealtimeSocketConnected = false
            Log.w(TAG, "WebSocket realtime setup note: ${e.message}")
        }

        // Responsive sync loop: instant WebSocket push + immediate manual wake + 5s fallback poll
        syncPollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                pullLatestOnce()
                val pollIntervalMs = if (isRealtimeSocketConnected) 8_000L else 5_000L
                withTimeoutOrNull(pollIntervalMs) {
                    immediateSyncTrigger.first()
                }
            }
        }
    }

    fun startOrganizationConfigSync(
        scope: CoroutineScope,
        onSeedDefaults: (() -> Unit)? = null,
        onConfigUpdated: (
            branches: List<Branch>,
            departmentEmails: Map<String, String>,
            activeBranchName: String?,
            adminPin: String?,
            receptionistPin: String?,
            autoResetSeconds: Int?,
            themeMode: String?,
            legacyPlaintextSmtp: SmtpConfig?,
            encryptedSmtpBlob: String?,
            visitPurposes: List<String>?,
            screenTimeoutMinutes: Int?
        ) -> Unit
    ) {
        orgPollJob?.cancel()
        val uid = currentUserId ?: return
        val tenantRowId = toSafeRowId(uid, "ORG")
        var lastAppliedUpdatedMs = -1L

        orgPollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    val row = tablesDB.getRow(
                        databaseId = runtimeDatabaseId,
                        tableId = TABLE_ORG_SETTINGS,
                        rowId = tenantRowId
                    )
                    val data = row.data
                    val updatedAtMs = (data["updatedAtMs"] as? Number)?.toLong() ?: 0L
                    if (updatedAtMs != lastAppliedUpdatedMs) {
                        lastAppliedUpdatedMs = updatedAtMs
                        val branchesJson = data["branchesJson"] as? String
                        val parsedBranches = if (!branchesJson.isNullOrBlank()) {
                            BranchRegistry.branchesFromJson(branchesJson)
                        } else {
                            emptyList()
                        }

                        val emailsJson = data["departmentEmailsJson"] as? String
                        val parsedEmails: Map<String, String> = if (!emailsJson.isNullOrBlank()) {
                            try {
                                val type = object : TypeToken<Map<String, String>>() {}.type
                                gson.fromJson<Map<String, String>>(emailsJson, type) ?: emptyMap()
                            } catch (_: Exception) {
                                emptyMap()
                            }
                        } else {
                            emptyMap()
                        }

                        val purposesJson = data["visitPurposesJson"] as? String
                        val parsedPurposes: List<String>? = if (!purposesJson.isNullOrBlank()) {
                            try {
                                val type = object : TypeToken<List<String>>() {}.type
                                gson.fromJson<List<String>>(purposesJson, type)
                                    ?.map { it.trim() }
                                    ?.filter { it.isNotBlank() }
                                    ?.takeIf { it.isNotEmpty() }
                            } catch (_: Exception) {
                                null
                            }
                        } else {
                            null
                        }

                        val activeBranchName = data["activeBranchName"] as? String
                        val adminPin = data["adminPin"] as? String
                        val receptionistPin = data["receptionistPin"] as? String
                        val autoResetSeconds = (data["autoResetSeconds"] as? Number)?.toInt()
                        val screenTimeoutMinutes = (data["screenTimeoutMinutes"] as? Number)?.toInt()
                        val encryptedSmtpBlob = data["smtpConfigEncrypted"] as? String

                        if (parsedBranches.isNotEmpty()) {
                            withContext(Dispatchers.Main) {
                                onConfigUpdated(
                                    parsedBranches,
                                    parsedEmails,
                                    activeBranchName,
                                    adminPin,
                                    receptionistPin,
                                    autoResetSeconds,
                                    null,
                                    null,
                                    encryptedSmtpBlob,
                                    parsedPurposes,
                                    screenTimeoutMinutes
                                )
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                onSeedDefaults?.invoke()
                            }
                        }
                    }
                } catch (e: AppwriteException) {
                    if (e.code == 404 && lastAppliedUpdatedMs < 0L) {
                        lastAppliedUpdatedMs = 0L
                        withContext(Dispatchers.Main) {
                            onSeedDefaults?.invoke()
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Org config sync notice: ${e.message}")
                }
                delay(15_000L)
            }
        }
    }

    fun stopRealtimeSync() {
        syncPollJob?.cancel()
        syncPollJob = null
        orgPollJob?.cancel()
        orgPollJob = null
        isRealtimeSocketConnected = false
        realtimeWebSocket?.close(1000, "Stopped")
        realtimeWebSocket = null
    }
}
