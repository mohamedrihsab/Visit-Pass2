package com.example

import android.content.SharedPreferences
import com.example.data.AppwriteService
import com.example.data.Branch
import com.example.data.KioskPreferences
import com.example.data.VisitorDao
import com.example.data.VisitorEntity
import com.example.repository.VisitorRepository
import com.example.ui.RegistrationFormState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemorySharedPreferences : SharedPreferences {
  private val data = mutableMapOf<String, Any?>()

  override fun getAll(): MutableMap<String, *> = data.toMutableMap()
  override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
  @Suppress("UNCHECKED_CAST")
  override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
    (data[key] as? Set<String>)?.toMutableSet() ?: defValues
  override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
  override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
  override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
  override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
  override fun contains(key: String?): Boolean = data.containsKey(key)
  override fun edit(): SharedPreferences.Editor = EditorImpl()
  override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
  override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

  private inner class EditorImpl : SharedPreferences.Editor {
    private val edits = mutableMapOf<String, Any?>()
    private var clearFlag = false

    override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply { if (key != null) edits[key] = value }
    override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply { if (key != null) edits[key] = values?.toSet() }
    override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply { if (key != null) edits[key] = value }
    override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply { if (key != null) edits[key] = value }
    override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply { if (key != null) edits[key] = value }
    override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply { if (key != null) edits[key] = value }
    override fun remove(key: String?): SharedPreferences.Editor = apply { if (key != null) edits[key] = null }
    override fun clear(): SharedPreferences.Editor = apply { clearFlag = true }
    override fun commit(): Boolean { apply(); return true }
    override fun apply() {
      if (clearFlag) data.clear()
      for ((k, v) in edits) {
        if (v == null) data.remove(k) else data[k] = v
      }
    }
  }
}

class ExampleRobolectricTest {

  private fun createTestPrefs(): KioskPreferences = KioskPreferences(InMemorySharedPreferences())

  @Test
  fun testFormValidation() {
    val emptyForm = RegistrationFormState()
    assertFalse(emptyForm.isValid)

    val validForm = RegistrationFormState(
      fullName = "John Doe",
      mobileNumber = "0501234567",
      companyName = "Apex Engineering",
      visitType = "Appointment",
      department = "PROJECTS",
      purpose = "Meeting"
    )
    assertTrue(validForm.isValid)

    val otherPurposeWithoutText = validForm.copy(
      purpose = "Other",
      customPurpose = ""
    )
    assertFalse(otherPurposeWithoutText.isValid)

    val otherPurposeWithText = validForm.copy(
      purpose = "Other",
      customPurpose = "Vendor Audit"
    )
    assertTrue(otherPurposeWithText.isValid)
  }

  @Test
  fun testKioskPreferences() {
    val prefs = createTestPrefs()
    assertEquals("1234", prefs.adminPin)
    assertTrue(prefs.isKioskMode)

    prefs.adminPin = "9876"
    assertEquals("9876", prefs.adminPin)
    prefs.adminPin = "1234"
  }

  @Test
  fun testDynamicBranchesAndDepartments() {
    val prefs = createTestPrefs()
    val initialBranches = prefs.getBranches()
    assertTrue(initialBranches.isNotEmpty())
    assertEquals(6, initialBranches.size)

    val customBranch = Branch(
      id = "sait_shj",
      name = "SAIT Marine - Sharjah",
      shortCode = "SAIT-SHJ",
      city = "Sharjah",
      subtitle = "Marine Fabrication Yard",
      defaultDepartments = listOf("PROJECTS", "QHSE", "OPERATIONS")
    )

    val updatedList = initialBranches + customBranch
    prefs.saveBranches(updatedList)

    val reloaded = prefs.getBranches()
    assertEquals(7, reloaded.size)
    assertTrue(reloaded.any { it.shortCode == "SAIT-SHJ" })
  }

  @Test
  fun testDepartmentEmailsConfig() {
    val prefs = createTestPrefs()
    val emails = prefs.getDepartmentEmails()
    assertTrue(emails.isNotEmpty())

    val updatedMap = emails.toMutableMap()
    updatedMap["sait_dxb::QHSE"] = "qhse.lead@saitgroup.com, safety.officer@saitgroup.com"
    prefs.saveDepartmentEmails(updatedMap)

    val reloaded = prefs.getDepartmentEmails()
    assertEquals("qhse.lead@saitgroup.com, safety.officer@saitgroup.com", reloaded["sait_dxb::QHSE"])
  }

  @Test
  fun testCsvExportFormat() {
    val sample = VisitorEntity(
      id = 1,
      passNumber = "SAIT-VIS-1001",
      fullName = "Alice Smith",
      mobileNumber = "0501112233",
      companyName = "Global Logistics",
      visitType = "Walk-In",
      department = "SALES & MARKETING",
      purpose = "Material Delivery",
      checkInFormattedTime = "23 Oct 2026, 10:00 AM",
      status = "CHECKED_IN",
      isSyncedToGoogleForm = true
    )

    val line = "\"${sample.passNumber}\",\"${sample.fullName}\",\"${sample.mobileNumber}\""
    assertTrue(line.contains("SAIT-VIS-1001"))
    assertTrue(line.contains("Alice Smith"))
  }

  @Test
  fun testThemePreferences() {
    val prefs = createTestPrefs()

    assertEquals(KioskPreferences.THEME_LIGHT, prefs.themeMode)

    prefs.themeMode = KioskPreferences.THEME_DARK
    assertEquals(KioskPreferences.THEME_DARK, prefs.themeMode)

    prefs.themeMode = KioskPreferences.THEME_SYSTEM
    assertEquals(KioskPreferences.THEME_SYSTEM, prefs.themeMode)

    prefs.themeMode = KioskPreferences.THEME_LIGHT
  }

  @Test
  fun testSmtpConfigPersistence() {
    val prefs = createTestPrefs()

    val initialConfig = prefs.getSmtpConfig()
    assertFalse(initialConfig.enabled)

    val testConfig = com.example.data.SmtpConfig(
      enabled = true,
      host = "mail.saitgroup.com",
      port = 587,
      encryption = "STARTTLS",
      username = "kiosk@saitgroup.com",
      password = "secure_password_123",
      senderEmail = "no-reply@saitgroup.com",
      senderName = "SAIT Group Visitor Alerts",
      firebaseTriggerEnabled = true
    )

    prefs.saveSmtpConfig(testConfig)
    val reloaded = prefs.getSmtpConfig()

    assertTrue(reloaded.enabled)
    assertEquals("mail.saitgroup.com", reloaded.host)
    assertEquals(587, reloaded.port)
    assertEquals("STARTTLS", reloaded.encryption)
    assertEquals("kiosk@saitgroup.com", reloaded.username)
    assertEquals("secure_password_123", reloaded.password)
    assertEquals("no-reply@saitgroup.com", reloaded.senderEmail)
    assertEquals("SAIT Group Visitor Alerts", reloaded.senderName)
    assertTrue(reloaded.firebaseTriggerEnabled)
  }

  @Test
  fun testAppNotificationModel() {
    val notif = com.example.data.AppNotification(
      title = "SMTP Email Dispatched",
      message = "Alert sent to safety team",
      type = com.example.data.NotificationType.EMAIL_SENT,
      passNumber = "SAIT-VIS-1002"
    )

    assertEquals("SMTP Email Dispatched", notif.title)
    assertEquals("Alert sent to safety team", notif.message)
    assertEquals(com.example.data.NotificationType.EMAIL_SENT, notif.type)
    assertEquals("SAIT-VIS-1002", notif.passNumber)
    assertFalse(notif.isRead)

    val readNotif = notif.copy(isRead = true)
    assertTrue(readNotif.isRead)
  }

  @Test
  fun testSixDigitPinAndPassSequence() {
    val prefs = createTestPrefs()

    prefs.adminPin = "123456"
    prefs.receptionistPin = "654321"
    assertEquals("123456", prefs.adminPin)
    assertEquals("654321", prefs.receptionistPin)

    val seq1 = prefs.getNextSequence("SAIT", "DXB", "26")
    val seq2 = prefs.getNextSequence("SAIT", "DXB", "26")
    assertTrue(seq2 == seq1 + 1)
    val formatted = "SAIT-DXB-26" + seq1.toString().padStart(4, '0')
    assertTrue(formatted.matches(Regex("^SAIT-DXB-26\\d{4}$")))
  }

  @Test
  fun testBranchLogoAndSafetyInfoPersistence() {
    val prefs = createTestPrefs()
    val initialBranches = prefs.getBranches()

    val updatedBranches = initialBranches.map { branch ->
      if (branch.id == "sait_dxb") {
        branch.copy(
          logoUri = "content://media/picker/0/com.android.providers.media.photopicker/media/101",
          safetyGuidelines = "1. Mandatory safety shoes.\n2. Report to Assembly Point A.",
          safetyHelpline = "+971 4 888 9999",
          emergencyExitDrawingUri = "content://media/picker/0/com.android.providers.media.photopicker/media/102"
        )
      } else branch
    }
    prefs.saveBranches(updatedBranches)

    val reloaded = prefs.getBranches().first { it.id == "sait_dxb" }
    assertEquals("content://media/picker/0/com.android.providers.media.photopicker/media/101", reloaded.logoUri)
    assertEquals("1. Mandatory safety shoes.\n2. Report to Assembly Point A.", reloaded.safetyGuidelines)
    assertEquals("+971 4 888 9999", reloaded.safetyHelpline)
    assertEquals("content://media/picker/0/com.android.providers.media.photopicker/media/102", reloaded.emergencyExitDrawingUri)
  }

  @Test
  fun testCsvFormulaInjectionProtection() {
    val maliciousVisitor = VisitorEntity(
      id = 2,
      passNumber = "SAIT-DXB-260002",
      fullName = "=HYPERLINK(\"https://example.com\",\"Click\")",
      mobileNumber = "+971 50 123 4567",
      companyName = "+cmd|' /C calc'!A0",
      visitType = "Walk-In",
      department = "PROJECTS",
      purpose = "@SUM(1+1)",
      checkInFormattedTime = "04 Dec 2026, 10:15 AM",
      status = "CHECKED_IN",
      isSyncedToGoogleForm = true
    )

    val csv = com.example.util.GoogleDriveExportHelper.generateCsv(listOf(maliciousVisitor))
    assertTrue(csv.contains("\"'=HYPERLINK(\"\"https://example.com\"\",\"\"Click\"\")\""))
    assertTrue(csv.contains("\"'+cmd|' /C calc'!A0\""))
    assertTrue(csv.contains("\"'@SUM(1+1)\""))
    // Valid international phone numbers remain cleanly formatted without an extra apostrophe
    assertTrue(csv.contains("\"+971 50 123 4567\""))
  }

  @Test
  fun testSmtpDotStuffingPreventsDataSmuggling() {
    val payload = "Visitor note\n.\nMAIL FROM:<spoof@evil.com>\r\n.hidden\rline"
    val stuffed = com.example.network.SmtpMailer.dotStuffSmtpData(payload)
    assertEquals(
      "Visitor note\r\n..\r\nMAIL FROM:<spoof@evil.com>\r\n..hidden\r\nline",
      stuffed
    )
    assertFalse(stuffed.contains("\r\n.\r\n"))
  }

  @Test
  fun testSafeImageUriBlocksTraversalAndUnsafeSchemes() {
    val rootDir = java.io.File(System.getProperty("java.io.tmpdir"), "sait_test_files_${System.nanoTime()}")
    rootDir.mkdirs()
    try {
      val validLocal = java.io.File(rootDir, "logo_sait_dxb.png")
      assertEquals(
        validLocal.canonicalFile,
        com.example.util.SafeImageUri.resolveImageModel(validLocal.absolutePath, rootDir)
      )
      assertEquals(
        "https://example.com/logo.png",
        com.example.util.SafeImageUri.resolveImageModel("https://example.com/logo.png", rootDir)
      )
      assertEquals(
        "content://media/picker/0/media/101",
        com.example.util.SafeImageUri.resolveImageModel("content://media/picker/0/media/101", rootDir)
      )
      assertEquals(
        "data:image/png;base64,iVBORw0KGgo=",
        com.example.util.SafeImageUri.resolveImageModel("data:image/png;base64,iVBORw0KGgo=", rootDir)
      )

      // Blocked schemes and traversal attempts
      assertEquals(null, com.example.util.SafeImageUri.resolveImageModel("http://example.com/logo.png", rootDir))
      assertEquals(null, com.example.util.SafeImageUri.resolveImageModel("data:image/svg+xml;base64,PHN2Zz4=", rootDir))
      assertEquals(null, com.example.util.SafeImageUri.resolveImageModel("/etc/passwd", rootDir))
      assertEquals(null, com.example.util.SafeImageUri.resolveImageModel("file:///etc/passwd", rootDir))
      assertEquals(
        null,
        com.example.util.SafeImageUri.resolveImageModel("${rootDir.absolutePath}/../shared_prefs/secrets.xml", rootDir)
      )
      assertEquals(
        null,
        com.example.util.SafeImageUri.resolveImageModel("file://${rootDir.absolutePath}/%2e%2e/secrets.xml", rootDir)
      )
    } finally {
      rootDir.deleteRecursively()
    }
  }

  @Test
  fun testAppwriteRowIdSanitization() {
    assertEquals("SAIT-DXB-260001", com.example.data.AppwriteService.toSafeRowId("SAIT-DXB-260001"))
    val sanitized = com.example.data.AppwriteService.toSafeRowId("../../settings/organization")
    assertFalse(sanitized.contains("/"))
    assertFalse(sanitized.contains(".."))
    assertTrue(sanitized.first().isLetterOrDigit())
    val longId = com.example.data.AppwriteService.toSafeRowId("VERY_LONG_PASS_NUMBER_EXCEEDING_THIRTY_SIX_CHARACTERS_123456")
    assertTrue(longId.length <= 36)
  }

  @Test
  fun testCloudSmtpCipherZeroKnowledgeEncryption() {
    val original = com.example.data.SmtpConfig(
      enabled = true,
      host = "smtp.office365.com",
      port = 587,
      encryption = "STARTTLS",
      username = "visitor-alerts@saitgroup.com",
      password = "SuperSecretAppPassword!99",
      senderEmail = "no-reply@saitgroup.com",
      senderName = "SAIT Group Alerts",
      firebaseTriggerEnabled = true
    )

    val encrypted1 = com.example.util.CloudSmtpCipher.encryptSmtpConfig(original, "SaitIT#Sync2026!")
    val encrypted2 = com.example.util.CloudSmtpCipher.encryptSmtpConfig(original, "SaitIT#Sync2026!")

    assertTrue(com.example.util.CloudSmtpCipher.isEncryptedPayload(encrypted1))
    assertFalse(encrypted1 == encrypted2) // Random salt & IV produce unique ciphertext each save
    assertFalse(encrypted1.contains("SuperSecretAppPassword"))
    assertFalse(encrypted1.contains("smtp.office365.com"))

    val decrypted = com.example.util.CloudSmtpCipher.decryptSmtpConfig(encrypted1, "SaitIT#Sync2026!")
    assertEquals(original, decrypted)

    // Wrong passphrase or tampered payload fails GCM authentication cleanly
    assertEquals(null, com.example.util.CloudSmtpCipher.decryptSmtpConfig(encrypted1, "WrongPassphrase"))
    assertEquals(null, com.example.util.CloudSmtpCipher.decryptSmtpConfig(encrypted1 + "ff", "SaitIT#Sync2026!"))
  }

  @Test
  fun testInAppAppwriteConfigPersistenceAndReload() {
    val rawPrefs = InMemorySharedPreferences()
    // Simulate legacy stale key left over from an earlier version
    rawPrefs.edit().putString("key_appwrite_api_key", "legacy_key_should_be_cleared").apply()
    val prefs = KioskPreferences(rawPrefs)
    prefs.clearCustomAppwriteConfig()
    assertFalse(rawPrefs.contains("key_appwrite_api_key"))

    prefs.customAppwriteEndpoint = "https://cloud.appwrite.io/v1/"
    prefs.customAppwriteProjectId = "custom_proj_123"

    val service = AppwriteService(prefs)
    assertEquals("https://cloud.appwrite.io/v1", service.endpoint)
    assertEquals("custom_proj_123", service.projectId)
    assertFalse(service.isAuthenticated)
    assertTrue(prefs.customAppwriteEndpoint.isNotBlank())
    assertTrue(prefs.customAppwriteProjectId.isNotBlank())

    // Signing out of user account must NOT wipe custom server endpoint/project settings
    prefs.clearTenantLocalState()
    assertEquals("https://cloud.appwrite.io/v1/", prefs.customAppwriteEndpoint)
    assertEquals("custom_proj_123", prefs.customAppwriteProjectId)

    // Clearing custom config reverts cleanly
    prefs.clearCustomAppwriteConfig()
    service.reloadRuntimeConfig()
    assertTrue(prefs.customAppwriteEndpoint.isEmpty())
    assertTrue(prefs.customAppwriteProjectId.isEmpty())

    // Verify encrypted Appwrite login session persistence & sign-out cleanup
    prefs.appwriteSessionSecret = "sess_secret_abc"
    prefs.appwriteSessionCookiesJson = "[{\"name\":\"a_session\",\"value\":\"xyz\",\"expiresAt\":9999999999999,\"domain\":\"fra.cloud.appwrite.io\",\"path\":\"/\",\"secure\":true,\"httpOnly\":true,\"hostOnly\":true}]"
    assertEquals("sess_secret_abc", prefs.appwriteSessionSecret)
    assertTrue(prefs.appwriteSessionCookiesJson.contains("a_session"))

    prefs.clearAppwriteSessionAuth()
    assertEquals("", prefs.appwriteSessionSecret)
    assertEquals("", prefs.appwriteSessionCookiesJson)
  }

  @Test
  fun testUnauthenticatedWritesStrictlyBlocked() = runBlocking {
    val existingVisitor = VisitorEntity(
      id = 42L,
      passNumber = "SAIT-DXB-260001",
      fullName = "Existing Visitor",
      mobileNumber = "+971501112233",
      companyName = "SAIT Partner",
      visitType = "Walk-In",
      department = "PROJECTS",
      purpose = "Meeting",
      checkInFormattedTime = "05 Dec 2026, 09:00 AM",
      status = "CHECKED_IN",
      isSyncedToGoogleForm = true
    )

    var insertCalls = 0
    var markCheckedOutCalls = 0
    var deleteCalls = 0
    var clearAllCalls = 0

    val fakeDao = object : VisitorDao {
      override fun getAllVisitors(): Flow<List<VisitorEntity>> = flowOf(listOf(existingVisitor))
      override suspend fun getVisitorById(id: Long): VisitorEntity? = if (id == existingVisitor.id) existingVisitor else null
      override suspend fun getAllVisitorsOnce(): List<VisitorEntity> = listOf(existingVisitor)
      override suspend fun getVisitorByPassNumber(passNumber: String): VisitorEntity? =
        if (passNumber == existingVisitor.passNumber) existingVisitor else null
      override suspend fun findExistingVisitor(
        passNumber: String,
        timestamp: Long,
        fullName: String,
        mobileNumber: String
      ): VisitorEntity? = null
      override suspend fun deduplicateByIdentityAndTimestamp() {}
      override suspend fun deduplicateByPassNumber() {}
      override fun getVisitorsByStatus(status: String): Flow<List<VisitorEntity>> = flowOf(listOf(existingVisitor))
      override suspend fun getRecentPassNumbers(prefixPattern: String): List<String> = listOf(existingVisitor.passNumber)
      override suspend fun getUnsyncedVisitors(): List<VisitorEntity> = emptyList()
      override fun getUnsyncedCount(): Flow<Int> = flowOf(0)
      override fun getSyncedCount(): Flow<Int> = flowOf(1)
      override fun getActiveCount(): Flow<Int> = flowOf(1)
      override suspend fun insertVisitor(visitor: VisitorEntity): Long {
        insertCalls++
        return 99L
      }
      override suspend fun updateVisitor(visitor: VisitorEntity) {}
      override suspend fun markCheckedOut(id: Long, checkOutTime: String) {
        markCheckedOutCalls++
      }
      override suspend fun updateSyncStatus(id: Long, synced: Boolean) {}
      override suspend fun deleteVisitor(id: Long) {
        deleteCalls++
      }
      override suspend fun deleteVisitorByPassNumber(passNumber: String) {}
      override suspend fun clearAllVisitors() {
        clearAllCalls++
      }
    }

    val prefs = createTestPrefs()
    val service = AppwriteService(prefs)
    assertFalse(service.isAuthenticated)

    val repository = VisitorRepository(fakeDao, service, prefs)

    val registerResult = repository.registerVisitor(
      fullName = "Blocked Guest",
      mobileNumber = "+971509998877",
      companyName = "Test Co",
      visitType = "Walk-In",
      department = "PROJECTS",
      purpose = "Meeting",
      customPurpose = "",
      personToMeet = "Host"
    )
    assertTrue(registerResult.isFailure)
    assertEquals(0, insertCalls)

    assertFalse(repository.checkOutVisitor(existingVisitor.id))
    assertEquals(0, markCheckedOutCalls)

    assertFalse(repository.deleteVisitor(existingVisitor.id))
    assertEquals(0, deleteCalls)

    assertTrue(repository.clearAllVisitors().isFailure)
    assertEquals(0, clearAllCalls)
  }

  @Test
  fun testAppwriteGoogleOAuthUrlAndCallbackParsing() {
    val projectId = "6b140a240030e4499891"
    val validUrl = com.example.data.AppwriteService.buildGoogleOAuthUrl(
      endpoint = "https://fra.cloud.appwrite.io/v1/",
      projectId = projectId
    )
    assertTrue(validUrl != null)
    assertTrue(validUrl!!.startsWith("https://fra.cloud.appwrite.io/v1/account/tokens/oauth2/google?"))
    assertTrue(validUrl.contains("project=$projectId"))
    assertTrue(validUrl.contains("success=appwrite-callback-$projectId"))
    assertTrue(validUrl.contains("failure=appwrite-callback-$projectId"))

    // Reject insecure non-HTTPS endpoints or blank project IDs
    assertEquals(
      null,
      com.example.data.AppwriteService.buildGoogleOAuthUrl("http://fra.cloud.appwrite.io/v1", projectId)
    )
    assertEquals(
      null,
      com.example.data.AppwriteService.buildGoogleOAuthUrl("https://fra.cloud.appwrite.io/v1", "  ")
    )

    // Parse valid OAuth callback deep link
    val successParsed = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-$projectId://auth/success?userId=user_991&secret=oauth_tok_abc123",
      expectedProjectId = projectId
    )
    assertEquals(
      com.example.data.AppwriteOAuthCallback.Success("user_991", "oauth_tok_abc123"),
      successParsed
    )

    // Parse error & failure callbacks safely
    val errorParsed = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-$projectId://auth/failure?error=access_denied",
      expectedProjectId = projectId
    )
    assertEquals(
      com.example.data.AppwriteOAuthCallback.Failure("access_denied"),
      errorParsed
    )

    val cancelledParsed = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-$projectId://auth/failure",
      expectedProjectId = projectId
    )
    assertTrue(cancelledParsed is com.example.data.AppwriteOAuthCallback.Failure)

    // Missing secret or mismatched scheme must be rejected/ignored
    val missingSecret = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-$projectId://auth/success?userId=user_991",
      expectedProjectId = projectId
    )
    assertTrue(missingSecret is com.example.data.AppwriteOAuthCallback.Failure)

    val tokenIdParsed = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-$projectId://auth/success?tokenId=tok_772&secret=sec_882",
      expectedProjectId = projectId
    )
    assertEquals(
      com.example.data.AppwriteOAuthCallback.Success("tok_772", "sec_882", null),
      tokenIdParsed
    )

    val cookieKeyParsed = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-$projectId://auth/success?key=a_session_$projectId&secret=cookie_sec_991",
      expectedProjectId = projectId
    )
    assertEquals(
      com.example.data.AppwriteOAuthCallback.Success(
        userId = "a_session_$projectId",
        secret = "cookie_sec_991",
        cookieKey = "a_session_$projectId"
      ),
      cookieKeyParsed
    )

    val wrongProject = com.example.data.AppwriteService.parseOAuthCallback(
      rawUri = "appwrite-callback-otherproj://auth/success?userId=u1&secret=s1",
      expectedProjectId = projectId
    )
    assertEquals(com.example.data.AppwriteOAuthCallback.Ignored, wrongProject)
  }

  @Test
  fun testAppwriteError412ProviderDisabledParsingAndRedirectUri() {
    val redirectUri = com.example.data.AppwriteService.buildGoogleOAuthCallbackRedirectUri(
      endpoint = "https://fra.cloud.appwrite.io/v1/",
      projectId = "6b140a240030e4499891"
    )
    assertEquals(
      "https://fra.cloud.appwrite.io/v1/account/sessions/oauth2/callback/google/6b140a240030e4499891",
      redirectUri
    )

    val (errType, errMsg) = com.example.data.AppwriteService.parseAppwriteErrorMessage(
      rawBody = """{"message":"This provider is disabled. Please enable the provider from your Appwrite console to continue.","code":412,"type":"project_provider_disabled"}""",
      httpCode = 412
    )
    assertEquals("project_provider_disabled", errType)
    assertTrue(errMsg.contains("412"))
    assertTrue(errMsg.contains("project_provider_disabled"))
  }

  @Test
  fun testQrSessionConsumptionTrackingAndReset() {
    val prefs = createTestPrefs()
    val session = "KS-SAIT-DXB-T01-A93F12C84E0B"

    // Blank strings are never treated as valid consumed sessions
    assertFalse(prefs.isQrSessionConsumed(""))
    assertFalse(prefs.isQrSessionConsumed("   "))
    prefs.markQrSessionConsumed("   ")
    assertFalse(prefs.isQrSessionConsumed(""))

    // Consuming a session is case-insensitive and persists
    assertFalse(prefs.isQrSessionConsumed(session))
    prefs.markQrSessionConsumed("  ks-sait-dxb-t01-a93f12c84e0b ")
    assertTrue(prefs.isQrSessionConsumed(session))
    assertTrue(prefs.isQrSessionConsumed("ks-sait-dxb-t01-a93f12c84e0b"))

    // Signing out clears tenant-scoped consumed QR sessions
    prefs.clearTenantLocalState()
    assertFalse(prefs.isQrSessionConsumed(session))
  }

  @Test
  fun testQrSessionRowIdAndActivePublicPortalPayload() {
    val session = "KS-SAIT-DXB-T01-A93F12C84E0B"
    val rowId1 = AppwriteService.toSafeRowId(session)
    val rowId2 = AppwriteService.toSafeRowId(session)
    assertEquals(rowId1, rowId2)
    assertEquals(session, rowId1)
    assertTrue(rowId1.length <= 36)

    val prefs = createTestPrefs()
    val service = AppwriteService(prefs)
    val branches = prefs.getBranches()
    val payload = service.buildPublicBranchesPayload(
      branches = branches,
      activeBranchId = "sait_dxb",
      activeQrSession = session,
      nowMs = 1765190000000L
    )

    val activeBranch = payload.first { it["id"] == "sait_dxb" }
    assertEquals(session, activeBranch["activeQrSession"])
    assertEquals(1765190000000L, activeBranch["activeQrUpdatedAtMs"])

    val inactiveBranches = payload.filter { it["id"] != "sait_dxb" }
    assertTrue(inactiveBranches.isNotEmpty())
    assertTrue(inactiveBranches.all { (it["activeQrSession"] as? String).isNullOrEmpty() })
    assertTrue(inactiveBranches.all { (it["activeQrUpdatedAtMs"] as? Long) == 0L })
  }

  @Test
  fun testCurrentTouchlessSessionPersistenceAndWebRegRowParsing() {
    val prefs = createTestPrefs()
    val session = "KS-SAIT-DXB-T01-A93F12C84E0B"
    prefs.currentTouchlessSessionId = session
    assertEquals(session, prefs.currentTouchlessSessionId)

    val service = AppwriteService(prefs)
    val webRow = mapOf<String, Any?>(
      "\$id" to session,
      "passNumber" to "WEB-REG-$session",
      "fullName" to "Jane Visitor",
      "mobileNumber" to "+971501234567",
      "companyName" to "Acme Corp",
      "visitType" to "Walk-In (QR)",
      "department" to "PROJECTS",
      "purpose" to "Meeting",
      "timestamp" to 1765190000000L
    )
    val parsedWeb = service.parseVisitorRow(webRow)
    assertTrue(parsedWeb != null)
    assertEquals(session, parsedWeb!!.kioskSessionId)
    assertEquals("WEB-REG-$session", parsedWeb.entity.passNumber)

    val kioskRow = mapOf<String, Any?>(
      "\$id" to "SAIT-DXB-260001",
      "passNumber" to "SAIT-DXB-260001",
      "fullName" to "Kiosk Guest",
      "visitType" to "Walk-In",
      "timestamp" to 1765190001000L
    )
    val parsedKiosk = service.parseVisitorRow(kioskRow)
    assertTrue(parsedKiosk != null)
    assertEquals("", parsedKiosk!!.kioskSessionId)

    prefs.clearTenantLocalState()
    assertEquals("", prefs.currentTouchlessSessionId)
  }

  @Test
  fun testAppwriteDevIntegrationKeyValidation() {
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey(null))
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey(""))
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey("short_key"))
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey("APPWRITE_DEV_API_KEY_DEFAULT_VALUE"))
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey("YOUR_APPWRITE_API_KEY_HERE_12345"))
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey("MY_SECRET_KEY_PLACEHOLDER_12345"))
    assertFalse(com.example.data.AppwriteDevIntegration.isValidDevApiKey("REPLACE_WITH_REAL_API_KEY_12345"))
    assertTrue(com.example.data.AppwriteDevIntegration.isValidDevApiKey("standard_0123456789abcdef0123456789abcdef"))
  }

  @Test
  fun testCompactTouchlessQrPassNumberFitsAppwriteSchema() {
    val compactSession = "KS-DXB-T01-A93F12C8"
    val webPassNumber = "WEB-REG-$compactSession"
    assertTrue(compactSession.matches(Regex("^KS-[A-Z0-9-]+-T[A-Z0-9]+-[A-F0-9]{8,}$")))
    assertTrue(webPassNumber.length <= 32)
    assertTrue(AppwriteService.toSafeRowId(compactSession).length <= 36)

    val prefs = createTestPrefs()
    val service = AppwriteService(prefs)
    val parsed = service.parseVisitorRow(
      mapOf(
        "\$id" to AppwriteService.toSafeRowId(compactSession),
        "passNumber" to webPassNumber,
        "fullName" to "Compact QR Guest",
        "mobileNumber" to "+971501112233",
        "companyName" to "SAIT Partner",
        "visitType" to "Walk-In",
        "timestamp" to 1765190005000L
      )
    )
    assertTrue(parsed != null)
    assertEquals(compactSession, parsed!!.kioskSessionId)
    assertEquals("Walk-In (QR)", parsed.entity.visitType)
  }

  @Test
  fun testAppwriteDevReusesSingleExistingDatabase() {
    val existingCustomDbJson = """{"total":1,"databases":[{"${'$'}id":"existing_free_db_01","name":"Main DB"}]}"""
    assertEquals(
      "existing_free_db_01",
      com.example.data.AppwriteDevIntegration.pickExistingDatabaseId(existingCustomDbJson, AppwriteService.DATABASE_ID)
    )

    val matchingPreferredJson = """{"total":2,"databases":[{"${'$'}id":"other_db"},{"${'$'}id":"sait_visitor_db"}]}"""
    assertEquals(
      "sait_visitor_db",
      com.example.data.AppwriteDevIntegration.pickExistingDatabaseId(matchingPreferredJson, AppwriteService.DATABASE_ID)
    )

    val emptyListJson = """{"total":0,"databases":[]}"""
    assertEquals(
      null,
      com.example.data.AppwriteDevIntegration.pickExistingDatabaseId(emptyListJson, AppwriteService.DATABASE_ID)
    )
  }

  @Test
  fun testBuildVisitorCloudPayloadOmitsBlankCheckOutTime() {
    val prefs = createTestPrefs()
    val service = AppwriteService(prefs)

    val checkedInVisitor = VisitorEntity(
      id = 10L,
      passNumber = "SAIT-DXB-260005",
      fullName = "QR Portal Guest",
      mobileNumber = "+971501234567",
      companyName = "SAIT Partner",
      visitType = "Walk-In (QR)",
      department = "PROJECTS",
      purpose = "Meeting",
      checkInFormattedTime = "09 Dec 2026, 01:00 PM",
      checkOutFormattedTime = null,
      status = "CHECKED_IN",
      isSyncedToGoogleForm = false
    )
    val checkedInPayload = service.buildVisitorCloudPayload(checkedInVisitor, "user_123")
    assertFalse(checkedInPayload.containsKey("checkOutFormattedTime"))
    assertEquals("SAIT-DXB-260005", checkedInPayload["passNumber"])
    assertEquals("user_123", checkedInPayload["userId"])

    val checkedOutVisitor = checkedInVisitor.copy(
      checkOutFormattedTime = "09 Dec 2026, 02:30 PM",
      status = "CHECKED_OUT"
    )
    val checkedOutPayload = service.buildVisitorCloudPayload(checkedOutVisitor, "user_123")
    assertTrue(checkedOutPayload.containsKey("checkOutFormattedTime"))
    assertEquals("09 Dec 2026, 02:30 PM", checkedOutPayload["checkOutFormattedTime"])
  }

  @Test
  fun testUntrustedRemoteSubmissionClassificationBlocksSpoofing() {
    // Standard web QR submission must require live session verification
    assertTrue(
      com.example.ui.VisitorViewModel.isUntrustedOrQrRemoteSubmission(
        passNumber = "WEB-REG-KS-DXB-T01-A93F12C8",
        visitType = "Walk-In (QR)",
        kioskSessionId = "KS-DXB-T01-A93F12C8",
        remoteRowId = "KS-DXB-T01-A93F12C8"
      )
    )
    // Forged QR entry trying to omit WEB-REG prefix and session ID is still caught
    assertTrue(
      com.example.ui.VisitorViewModel.isUntrustedOrQrRemoteSubmission(
        passNumber = "SAIT-DXB-260099",
        visitType = "Walk-In (QR)",
        kioskSessionId = "",
        remoteRowId = "SAIT-DXB-260099"
      )
    )
    // Non-canonical arbitrary pass number injected via direct API POST is caught
    assertTrue(
      com.example.ui.VisitorViewModel.isUntrustedOrQrRemoteSubmission(
        passNumber = "FORGED-1234",
        visitType = "Walk-In",
        kioskSessionId = "",
        remoteRowId = "FORGED-1234"
      )
    )
    // Legitimate canonical kiosk-issued pass synced across staff tablets passes cleanly
    assertFalse(
      com.example.ui.VisitorViewModel.isUntrustedOrQrRemoteSubmission(
        passNumber = "SAIT-DXB-260001",
        visitType = "Walk-In",
        kioskSessionId = "",
        remoteRowId = "SAIT-DXB-260001"
      )
    )
  }
}

