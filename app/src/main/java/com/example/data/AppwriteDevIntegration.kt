package com.example.data

import android.util.Log
import com.example.BuildConfig
import io.appwrite.Client
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.google.gson.JsonParser
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Isolated, temporary Development-only Appwrite integration.
 *
 * Reads `BuildConfig.APPWRITE_DEV_API_KEY` injected via the Secrets Gradle Plugin
 * (configured in the AI Studio Secrets panel — never hardcoded in source files).
 *
 * Purpose during development:
 * 1. Auto-provision and repair Appwrite TablesDB (`sait_visitor_db`) tables, columns,
 *    indexes, and table permissions so anonymous Touchless QR web portal submissions
 *    (`create("any")` on `visitors`, `read("any")` on `public_portal`) and signed-in
 *    admin/kiosk reads/writes work seamlessly.
 * 2. Allow dev-mode TablesDB operations alongside Google/Email OAuth testing.
 *
 * Removal before production:
 * Clear `APPWRITE_DEV_API_KEY` from AI Studio Secrets and `.env.example` (or delete this file).
 * When unset or set to the default placeholder, [isEnabled] returns `false` and the app
 * runs in strict production Appwrite user-session mode.
 */
object AppwriteDevIntegration {
    private const val TAG = "AppwriteDevIntegration"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    const val DEV_USER_ID = "dev_kiosk_admin"
    const val DEV_USER_EMAIL = "dev@appwrite.local"
    const val DEV_USER_NAME = "Appwrite Dev Integration"

    val devUser: AppwriteUser = AppwriteUser(
        uid = DEV_USER_ID,
        email = DEV_USER_EMAIL,
        displayName = DEV_USER_NAME
    )

    private val adminHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    internal fun isValidDevApiKey(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 20) return false
        val upper = trimmed.uppercase()
        if (upper.startsWith("APPWRITE_DEV_API_KEY_DEFAULT") ||
            upper.startsWith("YOUR_") ||
            upper.startsWith("MY_") ||
            upper.startsWith("REPLACE_") ||
            upper.startsWith("<") ||
            upper.contains("PLACEHOLDER") ||
            upper.contains("DEFAULT_VALUE")
        ) {
            return false
        }
        return true
    }

    private fun resolveDevApiKey(): String {
        val candidate = try {
            BuildConfig.APPWRITE_DEV_API_KEY
        } catch (_: Throwable) {
            ""
        }
        return if (isValidDevApiKey(candidate)) candidate.trim() else ""
    }

    val isEnabled: Boolean
        get() = resolveDevApiKey().isNotEmpty()

    fun applyDevAuthHeader(client: Client): Boolean {
        val key = resolveDevApiKey()
        if (key.isEmpty()) return false
        client.addHeader("X-Appwrite-Key", key)
        return true
    }

    private data class ColumnSpec(
        val key: String,
        val isInteger: Boolean = false,
        val size: Int = 64
    )

    private data class IndexSpec(
        val key: String,
        val column: String
    )

    private data class TableSpec(
        val tableId: String,
        val name: String,
        val permissions: List<String>,
        val columns: List<ColumnSpec>,
        val indexes: List<IndexSpec> = emptyList()
    )

    private val requiredTables: List<TableSpec> = listOf(
        TableSpec(
            tableId = AppwriteService.TABLE_VISITORS,
            name = "Visitors",
            permissions = listOf(
                "create(\"any\")",
                "read(\"users\")",
                "create(\"users\")",
                "update(\"users\")",
                "delete(\"users\")"
            ),
            columns = listOf(
                ColumnSpec("passNumber", size = 64),
                ColumnSpec("branchName", size = 128),
                ColumnSpec("branchCode", size = 64),
                ColumnSpec("fullName", size = 128),
                ColumnSpec("mobileNumber", size = 64),
                ColumnSpec("companyName", size = 128),
                ColumnSpec("visitType", size = 64),
                ColumnSpec("department", size = 96),
                ColumnSpec("purpose", size = 180),
                ColumnSpec("personToMeet", size = 128),
                ColumnSpec("email", size = 180),
                ColumnSpec("status", size = 32),
                ColumnSpec("checkInFormattedTime", size = 64),
                ColumnSpec("checkOutFormattedTime", size = 64),
                ColumnSpec("userId", size = 64),
                ColumnSpec("timestamp", isInteger = true)
            ),
            indexes = listOf(
                IndexSpec("idx_userId", "userId"),
                IndexSpec("idx_timestamp", "timestamp"),
                IndexSpec("idx_passNumber", "passNumber")
            )
        ),
        TableSpec(
            tableId = AppwriteService.TABLE_PUBLIC_PORTAL,
            name = "Public Portal",
            permissions = listOf(
                "read(\"any\")",
                "create(\"users\")",
                "update(\"users\")",
                "delete(\"users\")"
            ),
            columns = listOf(
                ColumnSpec("tenantId", size = 64),
                ColumnSpec("branchesJson", size = 65535),
                ColumnSpec("visitPurposesJson", size = 8192),
                ColumnSpec("updatedAtMs", isInteger = true)
            )
        ),
        TableSpec(
            tableId = AppwriteService.TABLE_ORG_SETTINGS,
            name = "Organization Settings",
            permissions = listOf(
                "read(\"users\")",
                "create(\"users\")",
                "update(\"users\")",
                "delete(\"users\")"
            ),
            columns = listOf(
                ColumnSpec("tenantId", size = 64),
                ColumnSpec("branchesJson", size = 65535),
                ColumnSpec("departmentEmailsJson", size = 32768),
                ColumnSpec("visitPurposesJson", size = 8192),
                ColumnSpec("activeBranchName", size = 128),
                ColumnSpec("adminPin", size = 16),
                ColumnSpec("receptionistPin", size = 16),
                ColumnSpec("autoResetSeconds", isInteger = true),
                ColumnSpec("screenTimeoutMinutes", isInteger = true),
                ColumnSpec("updatedByEmail", size = 180),
                ColumnSpec("smtpConfigEncrypted", size = 16384),
                ColumnSpec("updatedAtMs", isInteger = true)
            )
        ),
        TableSpec(
            tableId = AppwriteService.TABLE_EMAIL_LOGS,
            name = "Email Logs",
            permissions = listOf(
                "read(\"users\")",
                "create(\"users\")",
                "update(\"users\")",
                "delete(\"users\")"
            ),
            columns = listOf(
                ColumnSpec("tenantId", size = 64),
                ColumnSpec("passNumber", size = 64),
                ColumnSpec("branchName", size = 128),
                ColumnSpec("department", size = 96),
                ColumnSpec("recipientsJson", size = 2048),
                ColumnSpec("subject", size = 255),
                ColumnSpec("body", size = 16384),
                ColumnSpec("status", size = 32),
                ColumnSpec("timestamp", isInteger = true)
            )
        )
    )

    private fun executeAdminJson(
        method: String,
        url: String,
        projectId: String,
        apiKey: String,
        body: JSONObject? = null
    ): Pair<Int, String> {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("X-Appwrite-Project", projectId)
            .header("X-Appwrite-Key", apiKey)
            .header("Content-Type", "application/json")

        val requestBody = body?.toString()?.toRequestBody(JSON_MEDIA_TYPE)
        when (method.uppercase()) {
            "POST" -> reqBuilder.post(requestBody ?: "{}".toRequestBody(JSON_MEDIA_TYPE))
            "PUT" -> reqBuilder.put(requestBody ?: "{}".toRequestBody(JSON_MEDIA_TYPE))
            "PATCH" -> reqBuilder.patch(requestBody ?: "{}".toRequestBody(JSON_MEDIA_TYPE))
            else -> reqBuilder.get()
        }

        adminHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            return resp.code to (resp.body?.string().orEmpty())
        }
    }

    data class DevProvisionResult(
        val databaseId: String,
        val summary: String
    )

    internal fun pickExistingDatabaseId(listResponseBody: String, preferredDatabaseId: String): String? {
        val trimmed = listResponseBody.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val root = JsonParser.parseString(trimmed).asJsonObject
            val arr = root.getAsJsonArray("databases") ?: return null
            var firstId: String? = null
            for (el in arr) {
                if (!el.isJsonObject) continue
                val id = el.asJsonObject.get("\$id")?.asString?.trim().orEmpty()
                if (id.isBlank()) continue
                if (id.equals(preferredDatabaseId, ignoreCase = true)) {
                    return id
                }
                if (firstId == null) {
                    firstId = id
                }
            }
            firstId
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Idempotently ensures a single Appwrite TablesDB database (reusing the project's existing
     * Free-plan database if one already exists — never creating a second database), plus all 4
     * required tables, table-level permissions (including anonymous QR submission on `visitors`
     * and anonymous QR lookup on `public_portal`), `rowSecurity = false`, columns, and indexes.
     */
    suspend fun ensureDatabaseTablesAndPermissions(
        endpoint: String,
        projectId: String,
        preferredDatabaseId: String = AppwriteService.DATABASE_ID
    ): Result<DevProvisionResult> = withContext(Dispatchers.IO) {
        val apiKey = resolveDevApiKey()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("APPWRITE_DEV_API_KEY is not configured in Secrets.")
            )
        }
        val base = endpoint.trim().trimEnd('/')
        val proj = projectId.trim()
        val desiredDbId = preferredDatabaseId.trim().ifBlank { AppwriteService.DATABASE_ID }
        if (!base.startsWith("https://", ignoreCase = true) || proj.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Invalid Appwrite HTTPS endpoint or Project ID.")
            )
        }

        try {
            // 1. Check existing databases FIRST so we NEVER try to create a 2nd database on Appwrite Free plan
            var targetDbId: String? = null
            val (listCode, listResp) = executeAdminJson(
                method = "GET",
                url = "$base/tablesdb",
                projectId = proj,
                apiKey = apiKey
            )
            if (listCode in 200..299) {
                targetDbId = pickExistingDatabaseId(listResp, desiredDbId)
            } else {
                // Direct existence check fallback if listing is restricted
                val (getCode, _) = executeAdminJson(
                    method = "GET",
                    url = "$base/tablesdb/$desiredDbId",
                    projectId = proj,
                    apiKey = apiKey
                )
                if (getCode in 200..299) {
                    targetDbId = desiredDbId
                }
            }

            // Only create a database if the project currently has 0 databases
            if (targetDbId.isNullOrBlank()) {
                val dbPayload = JSONObject().apply {
                    put("databaseId", desiredDbId)
                    put("name", AppwriteService.DATABASE_NAME)
                    put("enabled", true)
                }
                val (dbCode, dbResp) = executeAdminJson(
                    method = "POST",
                    url = "$base/tablesdb",
                    projectId = proj,
                    apiKey = apiKey,
                    body = dbPayload
                )
                if (dbCode in setOf(200, 201, 202, 409)) {
                    targetDbId = desiredDbId
                } else {
                    val (_, errMsg) = AppwriteService.parseAppwriteErrorMessage(dbResp, dbCode)
                    return@withContext Result.failure(
                        IllegalStateException("Appwrite database check failed (HTTP $dbCode): $errMsg")
                    )
                }
            }

            val activeDbId = targetDbId
            var tablesVerified = 0
            var columnsCreated = 0

            // 2. Ensure each table exists inside the single active database with rowSecurity = false
            for (table in requiredTables) {
                val permsArray = JSONArray(table.permissions)
                val createTablePayload = JSONObject().apply {
                    put("tableId", table.tableId)
                    put("name", table.name)
                    put("permissions", permsArray)
                    put("rowSecurity", false)
                    put("enabled", true)
                }
                val (tCode, tResp) = executeAdminJson(
                    method = "POST",
                    url = "$base/tablesdb/$activeDbId/tables",
                    projectId = proj,
                    apiKey = apiKey,
                    body = createTablePayload
                )
                if (tCode == 409) {
                    // Existing table: sync permissions & rowSecurity = false so web QR entries can be read/logged
                    val updatePayload = JSONObject().apply {
                        put("name", table.name)
                        put("permissions", permsArray)
                        put("rowSecurity", false)
                        put("enabled", true)
                    }
                    val (uCode, uResp) = executeAdminJson(
                        method = "PUT",
                        url = "$base/tablesdb/$activeDbId/tables/${table.tableId}",
                        projectId = proj,
                        apiKey = apiKey,
                        body = updatePayload
                    )
                    if (uCode == 405) {
                        executeAdminJson(
                            method = "PATCH",
                            url = "$base/tablesdb/$activeDbId/tables/${table.tableId}",
                            projectId = proj,
                            apiKey = apiKey,
                            body = updatePayload
                        )
                    } else if (uCode !in 200..299) {
                        Log.w(TAG, "Table update notice (${table.tableId}): HTTP $uCode")
                        if (uCode == 401 || uCode == 403) {
                            val (_, errMsg) = AppwriteService.parseAppwriteErrorMessage(uResp, uCode)
                            return@withContext Result.failure(
                                IllegalStateException("Appwrite dev key lacks table write scope (HTTP $uCode): $errMsg")
                            )
                        }
                    }
                } else if (tCode !in 200..299) {
                    val (_, errMsg) = AppwriteService.parseAppwriteErrorMessage(tResp, tCode)
                    return@withContext Result.failure(
                        IllegalStateException("Appwrite table '${table.tableId}' setup failed (HTTP $tCode): $errMsg")
                    )
                }
                tablesVerified++

                // 3. Ensure all required columns exist
                var createdInThisTable = false
                for (col in table.columns) {
                    val colUrl = if (col.isInteger) {
                        "$base/tablesdb/$activeDbId/tables/${table.tableId}/columns/integer"
                    } else {
                        "$base/tablesdb/$activeDbId/tables/${table.tableId}/columns/string"
                    }
                    val colBody = JSONObject().apply {
                        put("key", col.key)
                        put("required", false)
                        put("array", false)
                        if (!col.isInteger) {
                            put("size", col.size)
                        }
                    }
                    val (cCode, _) = executeAdminJson(
                        method = "POST",
                        url = colUrl,
                        projectId = proj,
                        apiKey = apiKey,
                        body = colBody
                    )
                    if (cCode in 200..299) {
                        columnsCreated++
                        createdInThisTable = true
                    }
                }

                // 4. Ensure indexes exist (wait briefly if columns were just created asynchronously)
                if (table.indexes.isNotEmpty()) {
                    if (createdInThisTable) {
                        delay(900L)
                    }
                    for (idx in table.indexes) {
                        val idxPayload = JSONObject().apply {
                            put("key", idx.key)
                            put("type", "key")
                            put("columns", JSONArray(listOf(idx.column)))
                        }
                        val (iCode, _) = executeAdminJson(
                            method = "POST",
                            url = "$base/tablesdb/$activeDbId/tables/${table.tableId}/indexes",
                            projectId = proj,
                            apiKey = apiKey,
                            body = idxPayload
                        )
                        if (iCode == 400) {
                            // Fallback for Appwrite versions expecting "attributes" instead of "columns"
                            val legacyIdxPayload = JSONObject().apply {
                                put("key", idx.key)
                                put("type", "key")
                                put("attributes", JSONArray(listOf(idx.column)))
                            }
                            executeAdminJson(
                                method = "POST",
                                url = "$base/tablesdb/$activeDbId/tables/${table.tableId}/indexes",
                                projectId = proj,
                                apiKey = apiKey,
                                body = legacyIdxPayload
                            )
                        }
                    }
                }
            }

            val summary = if (columnsCreated > 0) {
                "Using database '$activeDbId' ($tablesVerified tables verified, $columnsCreated new columns, QR permissions applied)."
            } else {
                "Using database '$activeDbId' ($tablesVerified tables & QR permissions verified)."
            }
            Result.success(DevProvisionResult(databaseId = activeDbId, summary = summary))
        } catch (e: Exception) {
            Log.e(TAG, "Appwrite dev provisioning failed", e)
            Result.failure(e)
        }
    }
}
