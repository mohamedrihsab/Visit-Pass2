package com.example.ui

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppNotification
import com.example.data.AppwriteOAuthCallback
import com.example.data.AppwriteService
import com.example.data.AppwriteUser
import com.example.data.Branch
import com.example.data.BranchRegistry
import com.example.data.KioskPreferences
import com.example.data.NotificationType
import com.example.data.SmtpConfig
import com.example.data.UserRole
import com.example.data.VisitorEntity
import com.example.network.SmtpMailer
import com.example.repository.VisitorRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RegistrationFormState(
    val fullName: String = "",
    val countryCode: String = "+971",
    val mobileNumber: String = "",
    val email: String = "",
    val companyName: String = "",
    val visitType: String = "Walk-In",
    val department: String = "PROJECTS",
    val purpose: String = "Meeting",
    val customPurpose: String = "",
    val personToMeet: String = "",
    val fullNameError: String? = null,
    val mobileError: String? = null,
    val emailError: String? = null,
    val companyError: String? = null,
    val customPurposeError: String? = null,
    val isSubmitting: Boolean = false
) {
    val fullMobileNumber: String
        get() = if (mobileNumber.startsWith("+")) mobileNumber else "$countryCode $mobileNumber".trim()

    val isValid: Boolean
        get() = fullName.isNotBlank() &&
                mobileNumber.isNotBlank() &&
                mobileNumber.all { it.isDigit() || it == '+' || it == ' ' || it == '-' } &&
                companyName.isNotBlank() &&
                (email.isBlank() || (email.contains("@") && email.contains("."))) &&
                (purpose != "Other" || customPurpose.isNotBlank())
}

sealed class UiEvent {
    data class ShowSnackbar(val message: String) : UiEvent()
    data class SendEmailNotification(
        val recipients: List<String>,
        val subject: String,
        val body: String
    ) : UiEvent()
}

class VisitorViewModel(
    private val repository: VisitorRepository,
    private val kioskPrefs: KioskPreferences,
    private val appwriteService: AppwriteService
) : ViewModel() {

    // Appwrite Auth / Cloud Connection State
    private val _isAuthResolved = MutableStateFlow(false)
    val isAuthResolved: StateFlow<Boolean> = _isAuthResolved.asStateFlow()

    private val _currentUser = MutableStateFlow<AppwriteUser?>(appwriteService.currentUser)
    val currentUser: StateFlow<AppwriteUser?> = _currentUser.asStateFlow()

    private val _appwriteEndpoint = MutableStateFlow(appwriteService.endpoint)
    val appwriteEndpoint: StateFlow<String> = _appwriteEndpoint.asStateFlow()

    private val _appwriteProjectId = MutableStateFlow(appwriteService.projectId)
    val appwriteProjectId: StateFlow<String> = _appwriteProjectId.asStateFlow()

    private val _isOAuthInProgress = MutableStateFlow(false)
    val isOAuthInProgress: StateFlow<Boolean> = _isOAuthInProgress.asStateFlow()

    private val _oAuthStatusMessage = MutableStateFlow<Pair<Boolean, String>?>(null)
    val oAuthStatusMessage: StateFlow<Pair<Boolean, String>?> = _oAuthStatusMessage.asStateFlow()

    private val _isGoogleProviderDisabledError = MutableStateFlow(false)
    val isGoogleProviderDisabledError: StateFlow<Boolean> = _isGoogleProviderDisabledError.asStateFlow()

    private val _appwriteDatabaseId = MutableStateFlow(appwriteService.databaseId)
    val appwriteDatabaseId: StateFlow<String> = _appwriteDatabaseId.asStateFlow()

    val isDevAppwriteActive: Boolean
        get() = appwriteService.isDevIntegrationActive

    val cloudSyncDiagnostic: StateFlow<String?> = appwriteService.lastSyncDiagnostic

    // 3 User Roles: VISITOR_KIOSK, RECEPTIONIST, ADMIN
    private val _userRole = MutableStateFlow(kioskPrefs.userRole)
    val userRole: StateFlow<UserRole> = _userRole.asStateFlow()

    val isKioskMode: StateFlow<Boolean> = _userRole
        .map { it == UserRole.VISITOR_KIOSK }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _userRole.value == UserRole.VISITOR_KIOSK)

    // Dynamic Branches (Admin configurable & synced to Appwrite Cloud)
    private val _branches = MutableStateFlow(kioskPrefs.getBranches())
    val branches: StateFlow<List<Branch>> = _branches.asStateFlow()

    // Dynamic Purpose of Visit Options (Admin configurable & synced to Appwrite Cloud)
    private val _visitPurposes = MutableStateFlow(kioskPrefs.getVisitPurposes())
    val visitPurposes: StateFlow<List<String>> = _visitPurposes.asStateFlow()

    // Department Email Recipients Map: "${branchId}::${department}" -> comma-separated emails
    private val _departmentEmails = MutableStateFlow(kioskPrefs.getDepartmentEmails())
    val departmentEmails: StateFlow<Map<String, String>> = _departmentEmails.asStateFlow()

    // Active Branch selection
    private val _activeBranch = MutableStateFlow(
        BranchRegistry.getBranchByName(kioskPrefs.activeBranchName, _branches.value)
    )
    val activeBranch: StateFlow<Branch> = _activeBranch.asStateFlow()

    // Security PINs (Never shown in UI)
    private val _adminPin = MutableStateFlow(kioskPrefs.adminPin)
    val adminPin: StateFlow<String> = _adminPin.asStateFlow()

    private val _receptionistPin = MutableStateFlow(kioskPrefs.receptionistPin)
    val receptionistPin: StateFlow<String> = _receptionistPin.asStateFlow()

    private val _showPinDialog = MutableStateFlow(false)
    val showPinDialog: StateFlow<Boolean> = _showPinDialog.asStateFlow()

    private val _targetPinRole = MutableStateFlow<String?>(null)
    val targetPinRole: StateFlow<String?> = _targetPinRole.asStateFlow()

    private val _pinFailedAttempts = MutableStateFlow(kioskPrefs.pinFailedAttempts)
    val pinFailedAttempts: StateFlow<Int> = _pinFailedAttempts.asStateFlow()

    private val _pinLockoutUntilMs = MutableStateFlow(kioskPrefs.pinLockoutUntilMs)
    val pinLockoutUntilMs: StateFlow<Long> = _pinLockoutUntilMs.asStateFlow()

    private val _autoResetSeconds = MutableStateFlow(kioskPrefs.kioskAutoResetSeconds)
    val autoResetSeconds: StateFlow<Int> = _autoResetSeconds.asStateFlow()

    // Screen timeout setting for all terminals
    private val _screenTimeoutMinutes = MutableStateFlow(kioskPrefs.screenTimeoutMinutes)
    val screenTimeoutMinutes: StateFlow<Int> = _screenTimeoutMinutes.asStateFlow()

    // Theme Mode ("LIGHT", "DARK", "SYSTEM") - strictly local per device
    private val _themeMode = MutableStateFlow(kioskPrefs.themeMode)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    // Liquid Glass Background Palette Style ("OCEANIC") - strictly local
    private val _liquidPaletteStyle = MutableStateFlow(kioskPrefs.liquidPaletteStyle)
    val liquidPaletteStyle: StateFlow<String> = _liquidPaletteStyle.asStateFlow()

    // Kiosk Device Lockdown (Home Launcher & Notification Panel Lock) - strictly local per device
    private val _isKioskLauncherEnabled = MutableStateFlow(kioskPrefs.isKioskLauncherEnabled)
    val isKioskLauncherEnabled: StateFlow<Boolean> = _isKioskLauncherEnabled.asStateFlow()

    private val _disableNotificationPanel = MutableStateFlow(kioskPrefs.disableNotificationPanel)
    val disableNotificationPanel: StateFlow<Boolean> = _disableNotificationPanel.asStateFlow()

    // SMTP Outgoing Mail Server Configuration (zero-knowledge encrypted in Appwrite TablesDB via Sync Passphrase)
    private val _smtpConfig = MutableStateFlow(kioskPrefs.getSmtpConfig())
    val smtpConfig: StateFlow<SmtpConfig> = _smtpConfig.asStateFlow()

    private val _hasSmtpSyncPassphrase = MutableStateFlow(kioskPrefs.smtpSyncPassphrase.isNotBlank())
    val hasSmtpSyncPassphrase: StateFlow<Boolean> = _hasSmtpSyncPassphrase.asStateFlow()

    private val _isRemoteSmtpLocked = MutableStateFlow(false)
    val isRemoteSmtpLocked: StateFlow<Boolean> = _isRemoteSmtpLocked.asStateFlow()

    @Volatile
    private var pendingEncryptedSmtpBlob: String? = null

    // Touchless Mobile QR Registration via GitHub Pages
    private val _isTouchlessKioskMode = MutableStateFlow(kioskPrefs.touchlessKioskMode)
    val isTouchlessKioskMode: StateFlow<Boolean> = _isTouchlessKioskMode.asStateFlow()

    private val _touchlessGithubUrl = MutableStateFlow(kioskPrefs.touchlessGithubPageUrl)
    val touchlessGithubUrl: StateFlow<String> = _touchlessGithubUrl.asStateFlow()

    private val touchlessQrRandom = SecureRandom()

    private fun generateTouchlessSessionId(branch: Branch = _activeBranch.value): String {
        val (_, cityCode) = repository.resolvePrefixAndCity(branch)
        val cleanCity = cityCode.filter { it.isLetterOrDigit() }.uppercase().take(4).ifBlank { "DXB" }
        val term = kioskPrefs.kioskTerminalId.filter { it.isLetterOrDigit() }.take(3).ifBlank { "01" }
        val bytes = ByteArray(4)
        touchlessQrRandom.nextBytes(bytes)
        val nonce = bytes.joinToString("") { "%02X".format(it) }
        return "KS-$cleanCity-T$term-$nonce"
    }

    private fun loadOrCreateTouchlessSessionId(branch: Branch = _activeBranch.value): String {
        val saved = kioskPrefs.currentTouchlessSessionId
        if (saved.isNotBlank() && !kioskPrefs.isQrSessionConsumed(saved)) {
            return saved
        }
        val fresh = generateTouchlessSessionId(branch)
        kioskPrefs.currentTouchlessSessionId = fresh
        return fresh
    }

    private val _touchlessSessionId = MutableStateFlow(loadOrCreateTouchlessSessionId())
    val touchlessSessionId: StateFlow<String> = _touchlessSessionId.asStateFlow()

    val touchlessQrUrl: StateFlow<String> = combine(
        _touchlessGithubUrl,
        _activeBranch,
        _touchlessSessionId,
        _currentUser,
        _appwriteDatabaseId
    ) { baseUrl, branch, session, user, dbId ->
        val cleanUrl = if (baseUrl.isBlank()) KioskPreferences.DEFAULT_GITHUB_PAGES_URL else baseUrl.trim()
        val sep = if (cleanUrl.contains("?")) "&" else "?"
        val (prefix, cityCode) = repository.resolvePrefixAndCity(branch)
        val canonicalCode = "$prefix-$cityCode"
        val deptsParam = Uri.encode(branch.defaultDepartments.joinToString(","))
        val helplineParam = Uri.encode(branch.safetyHelpline)
        val contactParam = Uri.encode(branch.safetyContactName)
        val tenantParam = user?.uid?.takeIf { it.isNotBlank() }?.let { "&tenant=${Uri.encode(it)}" } ?: ""
        val dbParam = dbId.trim().takeIf { it.isNotBlank() && it != AppwriteService.DATABASE_ID }
            ?.let { "&db=${Uri.encode(it)}" } ?: ""
        "${cleanUrl}${sep}v=8&branch=${Uri.encode(canonicalCode)}&branchName=${Uri.encode(branch.name)}&session=${Uri.encode(session)}&city=${Uri.encode(branch.city)}&location=${Uri.encode(branch.displayFacilityLocation)}&countryCode=${Uri.encode(branch.countryCode)}&depts=$deptsParam&helpline=$helplineParam&contact=$contactParam$tenantParam$dbParam"
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        "${KioskPreferences.DEFAULT_GITHUB_PAGES_URL}?v=8&branch=${_activeBranch.value.shortCode}&branchName=${Uri.encode(_activeBranch.value.name)}&session=${_touchlessSessionId.value}"
    )

    private fun publishLiveQrSessionToCloud(sessionId: String = _touchlessSessionId.value) {
        if (!appwriteService.isAuthenticated) return
        val branchesSnapshot = _branches.value
        val activeBranchId = _activeBranch.value.id
        val purposesSnapshot = _visitPurposes.value
        viewModelScope.launch(Dispatchers.IO) {
            appwriteService.publishActiveQrSession(
                branches = branchesSnapshot,
                activeBranchId = activeBranchId,
                activeQrSession = sessionId,
                visitPurposes = purposesSnapshot
            )
        }
    }

    private fun rotateTouchlessSession(branch: Branch = _activeBranch.value, publishToCloud: Boolean = true): String {
        val previous = _touchlessSessionId.value
        if (previous.isNotBlank()) {
            kioskPrefs.markQrSessionConsumed(previous)
        }
        val nextSession = generateTouchlessSessionId(branch)
        kioskPrefs.currentTouchlessSessionId = nextSession
        _touchlessSessionId.value = nextSession
        if (publishToCloud) {
            publishLiveQrSessionToCloud(nextSession)
        }
        return nextSession
    }

    // In-App Notification Center
    private val _notifications = MutableStateFlow<List<AppNotification>>(
        listOf(
            AppNotification(
                title = "SAIT System Ready",
                message = "Visitor Pass kiosk initialized for ${activeBranch.value.name}.",
                type = NotificationType.SYSTEM_ALERT
            )
        )
    )
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    val unreadNotificationCount: StateFlow<Int> = _notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1)

    private val _showNotificationCenter = MutableStateFlow(false)
    val showNotificationCenter: StateFlow<Boolean> = _showNotificationCenter.asStateFlow()

    // Form State initialized with activeBranch's countryCode, default department & default purpose
    private val _formState = MutableStateFlow(
        RegistrationFormState(
            countryCode = _activeBranch.value.countryCode.ifBlank { "+971" },
            department = _activeBranch.value.defaultDepartments.firstOrNull() ?: "PROJECTS",
            purpose = _visitPurposes.value.firstOrNull() ?: "Meeting"
        )
    )
    val formState: StateFlow<RegistrationFormState> = _formState.asStateFlow()

    // Active Pass Dialog & Countdown
    private val _activeVisitorPass = MutableStateFlow<VisitorEntity?>(null)
    val activeVisitorPass: StateFlow<VisitorEntity?> = _activeVisitorPass.asStateFlow()

    private val _passCountdownSeconds = MutableStateFlow(0)
    val passCountdownSeconds: StateFlow<Int> = _passCountdownSeconds.asStateFlow()
    private var countdownJob: Job? = null

    // Navigation Tab for Receptionist & Admin
    private val _currentTab = MutableStateFlow(0)
    val currentTab: StateFlow<Int> = _currentTab.asStateFlow()

    // Logbook Search & Filter
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _logFilter = MutableStateFlow("ALL") // "ALL", "CHECKED_IN", "CHECKED_OUT"
    val logFilter: StateFlow<String> = _logFilter.asStateFlow()

    private val _logBranchFilter = MutableStateFlow<String?>(
        if (_userRole.value == UserRole.ADMIN) "ALL" else "CURRENT"
    ) // "CURRENT" or "ALL" or specific branch name/code
    val logBranchFilter: StateFlow<String?> = _logBranchFilter.asStateFlow()

    // Cloud Online Sync Health
    private val _isSyncingAll = MutableStateFlow(false)
    val isSyncingAll: StateFlow<Boolean> = _isSyncingAll.asStateFlow()

    // Event Flow
    private val _eventFlow = MutableSharedFlow<UiEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    // Counts from database
    val unsyncedCount: StateFlow<Int> = repository.unsyncedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val syncedCount: StateFlow<Int> = repository.syncedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val activeCount: StateFlow<Int> = repository.activeCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allVisitorsList: StateFlow<List<VisitorEntity>> = repository.allVisitors
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Visitors list with search, status filter, and role-enforced branch filter applied
    val visitors: StateFlow<List<VisitorEntity>> = combine(
        repository.allVisitors,
        _searchQuery,
        _logBranchFilter,
        _activeBranch,
        _userRole
    ) { all, query, branchFilter, currentBranch, role ->
        all.filter { visitor ->
            val matchesSearch = query.isBlank() ||
                    visitor.fullName.contains(query, ignoreCase = true) ||
                    visitor.companyName.contains(query, ignoreCase = true) ||
                    visitor.department.contains(query, ignoreCase = true) ||
                    visitor.passNumber.contains(query, ignoreCase = true) ||
                    visitor.personToMeet.contains(query, ignoreCase = true) ||
                    visitor.branchName.contains(query, ignoreCase = true) ||
                    visitor.purpose.contains(query, ignoreCase = true) ||
                    visitor.mobileNumber.contains(query, ignoreCase = true) ||
                    visitor.email.contains(query, ignoreCase = true)

            val isCurrentBranchVisitor = visitor.branchName.equals(currentBranch.name, ignoreCase = true) ||
                    (visitor.branchCode.isNotBlank() && visitor.branchCode.equals(currentBranch.shortCode, ignoreCase = true))

            val matchesBranch = if (role == UserRole.RECEPTIONIST) {
                // Receptionist logbook ONLY shows details related to the selected active branch
                isCurrentBranchVisitor
            } else {
                when (branchFilter) {
                    "ALL", null -> true
                    "CURRENT" -> isCurrentBranchVisitor
                    else -> visitor.branchName.equals(branchFilter, ignoreCase = true) ||
                            visitor.branchCode.equals(branchFilter, ignoreCase = true)
                }
            }

            matchesSearch && matchesBranch
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeSyncedUid: String? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            appwriteService.pingServer()
        }
        viewModelScope.launch {
            try {
                val restored = appwriteService.restoreSession()
                handleAccountSession(restored)
            } finally {
                _isAuthResolved.value = true
            }
        }
    }

    /**
     * Auth Guard helper: calls Appwrite account.get() via restoreSession()
     * so protected screens verify an active session before rendering gated data.
     */
    suspend fun verifySessionGuard(): Boolean {
        val verifiedUser = appwriteService.restoreSession()
        handleAccountSession(verifiedUser)
        _isAuthResolved.value = true
        return verifiedUser != null
    }

    private fun resetInMemoryTenantStateFromPrefs() {
        val freshBranches = kioskPrefs.getBranches()
        _branches.value = freshBranches
        val freshPurposes = kioskPrefs.getVisitPurposes()
        _visitPurposes.value = freshPurposes
        _departmentEmails.value = kioskPrefs.getDepartmentEmails()
        val freshActiveBranch = BranchRegistry.getBranchByName(kioskPrefs.activeBranchName, freshBranches)
        _activeBranch.value = freshActiveBranch
        _touchlessSessionId.value = loadOrCreateTouchlessSessionId(freshActiveBranch)
        _adminPin.value = kioskPrefs.adminPin
        _receptionistPin.value = kioskPrefs.receptionistPin
        _autoResetSeconds.value = kioskPrefs.kioskAutoResetSeconds
        _screenTimeoutMinutes.value = kioskPrefs.screenTimeoutMinutes
        _smtpConfig.value = kioskPrefs.getSmtpConfig()
        _hasSmtpSyncPassphrase.value = kioskPrefs.smtpSyncPassphrase.isNotBlank()
        _isRemoteSmtpLocked.value = false
        pendingEncryptedSmtpBlob = null
        processedRemotePassNumbers.clear()
        syncFormWithBranch(freshActiveBranch)
    }

    private fun handleAccountSession(user: AppwriteUser?, syncSettingsAfter: Boolean = false) {
        _currentUser.value = user
        if (user == null) {
            activeSyncedUid = null
            appwriteService.stopRealtimeSync()
            return
        }

        if (activeSyncedUid == user.uid) {
            if (syncSettingsAfter) {
                syncAllSettingsToCloud()
            }
            return
        }
        activeSyncedUid = user.uid

        val previousUid = kioskPrefs.lastSignedInUid
        val isSwitchingAccounts = previousUid != null && previousUid != user.uid

        viewModelScope.launch(Dispatchers.IO) {
            if (appwriteService.isDevIntegrationActive) {
                appwriteService.provisionDevTablesAndPermissions(force = false)
                _appwriteDatabaseId.value = appwriteService.databaseId
            }
            if (isSwitchingAccounts) {
                appwriteService.stopRealtimeSync()
                repository.clearLocalVisitorsOnly()
                kioskPrefs.clearTenantLocalState()
                withContext(Dispatchers.Main) {
                    resetInMemoryTenantStateFromPrefs()
                }
            }
            kioskPrefs.lastSignedInUid = user.uid
            repository.cleanupDuplicateVisitors()
            val activeBranchId = _activeBranch.value.id
            val cloudQr = appwriteService.fetchActiveQrSessionFromCloud(activeBranchId)?.trim().orEmpty()
            withContext(Dispatchers.Main) {
                if (cloudQr.isNotBlank() && !kioskPrefs.isQrSessionConsumed(cloudQr)) {
                    kioskPrefs.currentTouchlessSessionId = cloudQr
                    _touchlessSessionId.value = cloudQr
                } else {
                    publishLiveQrSessionToCloud(_touchlessSessionId.value)
                }
                attachOrganizationSettingsListener()
                startLiveMultiDeviceSync()
                if (syncSettingsAfter) {
                    syncAllSettingsToCloud()
                }
            }
            syncAllPending(silent = true)
        }
    }

    fun signInWithAppwriteEmail(
        email: String,
        password: String,
        onComplete: (Result<AppwriteUser>) -> Unit
    ) {
        viewModelScope.launch {
            val res = appwriteService.signInWithEmail(email, password)
            res.onSuccess { user ->
                handleAccountSession(user)
                syncAllPending(silent = false)
                _eventFlow.emit(UiEvent.ShowSnackbar("Signed in to Appwrite as ${user.email}"))
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowSnackbar(err.message ?: "Appwrite sign-in failed"))
            }
            onComplete(res)
        }
    }

    fun registerAppwriteAccount(
        name: String,
        email: String,
        password: String,
        onComplete: (Result<AppwriteUser>) -> Unit
    ) {
        viewModelScope.launch {
            val res = appwriteService.registerWithEmail(name, email, password)
            res.onSuccess { user ->
                handleAccountSession(user, syncSettingsAfter = true)
                syncAllPending(silent = false)
                _eventFlow.emit(UiEvent.ShowSnackbar("Created Appwrite account for ${user.email}"))
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowSnackbar(err.message ?: "Appwrite account creation failed"))
            }
            onComplete(res)
        }
    }

    fun getAppwriteGoogleOAuthUrl(): Result<String> {
        _oAuthStatusMessage.value = null
        _isGoogleProviderDisabledError.value = false
        return appwriteService.buildGoogleOAuthLoginUrl()
    }

    fun clearOAuthStatusMessage() {
        _oAuthStatusMessage.value = null
        _isGoogleProviderDisabledError.value = false
    }

    fun signInWithGoogleOAuth2Token(activity: ComponentActivity) {
        if (_isOAuthInProgress.value) return
        viewModelScope.launch {
            _isOAuthInProgress.value = true
            _oAuthStatusMessage.value = null
            _isGoogleProviderDisabledError.value = false
            try {
                val res = appwriteService.startGoogleOAuth2TokenFlow(activity)
                res.onFailure { err ->
                    val isDisabled = err is AppwriteService.ProviderDisabledException ||
                        (err.message?.contains("project_provider_disabled", ignoreCase = true) == true) ||
                        (err.message?.contains("412", ignoreCase = true) == true)
                    _isGoogleProviderDisabledError.value = isDisabled
                    val msg = err.message ?: "Google sign-in failed."
                    _oAuthStatusMessage.value = false to msg
                    _eventFlow.emit(UiEvent.ShowSnackbar(msg))
                }
            } finally {
                _isOAuthInProgress.value = false
            }
        }
    }

    fun handleAppwriteOAuthCallback(uri: Uri) {
        when (val parsed = AppwriteService.parseOAuthCallback(uri.toString(), appwriteService.projectId)) {
            is AppwriteOAuthCallback.Ignored -> Unit
            is AppwriteOAuthCallback.Failure -> {
                _isOAuthInProgress.value = false
                _isGoogleProviderDisabledError.value = false
                _oAuthStatusMessage.value = false to parsed.message
                viewModelScope.launch {
                    _eventFlow.emit(UiEvent.ShowSnackbar(parsed.message))
                }
            }
            is AppwriteOAuthCallback.Success -> {
                if (_userRole.value != UserRole.ADMIN) {
                    _userRole.value = UserRole.ADMIN
                    kioskPrefs.userRole = UserRole.ADMIN
                }
                _currentTab.value = 2
                viewModelScope.launch {
                    _isOAuthInProgress.value = true
                    _oAuthStatusMessage.value = null
                    _isGoogleProviderDisabledError.value = false
                    try {
                        val res = appwriteService.completeOAuthSession(
                            userId = parsed.userId,
                            secret = parsed.secret,
                            cookieKey = parsed.cookieKey
                        )
                        res.onSuccess { user ->
                            handleAccountSession(user, syncSettingsAfter = true)
                            _isAuthResolved.value = true
                            syncAllPending(silent = false)
                            val msg = "Signed in with Google (${user.displayName ?: user.email})."
                            _oAuthStatusMessage.value = true to msg
                            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
                        }.onFailure { err ->
                            val msg = err.message ?: "Google sign-in with Appwrite failed."
                            _oAuthStatusMessage.value = false to msg
                            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
                        }
                    } finally {
                        _isOAuthInProgress.value = false
                    }
                }
            }
        }
    }

    fun provisionDevAppwriteSchema(onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val res = appwriteService.provisionDevTablesAndPermissions(force = true)
            _appwriteDatabaseId.value = appwriteService.databaseId
            res.onSuccess { msg ->
                val activeUser = appwriteService.currentUser ?: appwriteService.activateDevIntegrationSession()
                handleAccountSession(activeUser, syncSettingsAfter = true)
                syncAllPending(silent = false)
                _eventFlow.emit(UiEvent.ShowSnackbar(msg))
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowSnackbar(err.message ?: "Appwrite dev schema setup failed."))
            }
            onComplete(res)
        }
    }

    fun activateDevAppwriteSession(onComplete: ((Result<AppwriteUser>) -> Unit)? = null) {
        viewModelScope.launch {
            val devUser = appwriteService.activateDevIntegrationSession()
            if (devUser != null) {
                handleAccountSession(devUser, syncSettingsAfter = true)
                _isAuthResolved.value = true
                _eventFlow.emit(UiEvent.ShowSnackbar("Connected using Appwrite Development Integration."))
                onComplete?.invoke(Result.success(devUser))
            } else {
                val err = IllegalStateException("APPWRITE_DEV_API_KEY is not configured in Secrets.")
                _eventFlow.emit(UiEvent.ShowSnackbar(err.message!!))
                onComplete?.invoke(Result.failure(err))
            }
        }
    }

    fun testAndInitAppwrite(onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch {
            if (appwriteService.isDevIntegrationActive) {
                appwriteService.provisionDevTablesAndPermissions(force = false)
                _appwriteDatabaseId.value = appwriteService.databaseId
            }
            val res = appwriteService.testSessionTablesDbConnection()
            res.onSuccess { msg ->
                handleAccountSession(appwriteService.currentUser, syncSettingsAfter = true)
                syncAllPending(silent = false)
                _eventFlow.emit(UiEvent.ShowSnackbar(msg))
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowSnackbar(err.message ?: "Appwrite connection failed"))
            }
            onComplete(res)
        }
    }

    fun saveInAppAppwriteConfig(
        endpointInput: String,
        projectIdInput: String,
        onComplete: (Result<String>) -> Unit
    ) {
        val cleanEndpoint = endpointInput.trim().trimEnd('/')
        val cleanProjectId = projectIdInput.trim()

        if (cleanEndpoint.isNotBlank() && !cleanEndpoint.startsWith("https://", ignoreCase = true)) {
            val err = IllegalArgumentException("Appwrite Endpoint must start with https://")
            viewModelScope.launch { _eventFlow.emit(UiEvent.ShowSnackbar(err.message!!)) }
            onComplete(Result.failure(err))
            return
        }
        if (cleanProjectId.isBlank()) {
            val err = IllegalArgumentException("Appwrite Project ID cannot be empty.")
            viewModelScope.launch { _eventFlow.emit(UiEvent.ShowSnackbar(err.message!!)) }
            onComplete(Result.failure(err))
            return
        }

        if (cleanEndpoint.isNotBlank()) {
            kioskPrefs.customAppwriteEndpoint = cleanEndpoint
        }
        kioskPrefs.customAppwriteProjectId = cleanProjectId

        appwriteService.stopRealtimeSync()
        activeSyncedUid = null
        appwriteService.reloadRuntimeConfig()

        _appwriteEndpoint.value = appwriteService.endpoint
        _appwriteProjectId.value = appwriteService.projectId
        _currentUser.value = appwriteService.currentUser

        viewModelScope.launch {
            if (appwriteService.isAuthenticated) {
                val res = appwriteService.testSessionTablesDbConnection()
                res.onSuccess { msg ->
                    handleAccountSession(appwriteService.currentUser, syncSettingsAfter = true)
                    syncAllPending(silent = false)
                    _eventFlow.emit(UiEvent.ShowSnackbar("Server updated & $msg"))
                }.onFailure { err ->
                    _eventFlow.emit(UiEvent.ShowSnackbar("Server updated, but connection failed: ${err.message}"))
                }
                onComplete(res)
            } else {
                val msg = "Appwrite server endpoint & project ID updated. Sign in with Google or email to sync."
                _eventFlow.emit(UiEvent.ShowSnackbar(msg))
                onComplete(Result.success(msg))
            }
        }
    }

    fun clearInAppAppwriteConfig() {
        kioskPrefs.clearCustomAppwriteConfig()
        appwriteService.stopRealtimeSync()
        activeSyncedUid = null
        appwriteService.reloadRuntimeConfig()

        _appwriteEndpoint.value = appwriteService.endpoint
        _appwriteProjectId.value = appwriteService.projectId
        _appwriteDatabaseId.value = appwriteService.databaseId
        handleAccountSession(appwriteService.currentUser)

        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Reset Appwrite endpoint & project ID to default."))
        }
    }

    fun signOutAndClearLocalSession() {
        activeSyncedUid = null
        appwriteService.stopRealtimeSync()
        viewModelScope.launch(Dispatchers.IO) {
            appwriteService.signOutAccount()
            repository.clearLocalVisitorsOnly()
            kioskPrefs.clearTenantLocalState()
            withContext(Dispatchers.Main) {
                _currentUser.value = appwriteService.currentUser
                resetInMemoryTenantStateFromPrefs()
                _eventFlow.emit(
                    UiEvent.ShowSnackbar("Signed out of Appwrite account. Local cached logs were cleared.")
                )
            }
        }
    }

    private fun buildVisitorSignature(v: VisitorEntity): String {
        return "${v.fullName.trim().lowercase()}|${v.mobileNumber.trim()}|${v.timestamp}"
    }

    private val remoteUpsertMutex = Mutex()

    fun syncWebEntriesNow() {
        appwriteService.triggerImmediateSync()
    }

    fun startLiveMultiDeviceSync() {
        appwriteService.startRealtimeMultiDeviceSync(
            scope = viewModelScope,
            getActiveTouchlessSession = { _touchlessSessionId.value },
            onVisitorDeleted = { passNumber ->
                repository.deleteRemoteVisitorByPassNumber(passNumber)
            },
            onVisitorUpsert = { record ->
                remoteUpsertMutex.withLock {
                    val remote = record.entity
                    val remoteSession = record.kioskSessionId.trim()
                    val remoteRowId = record.remoteRowId.trim()
                    val visitorSig = buildVisitorSignature(remote)
                    val alreadyProcessed = processedRemotePassNumbers.contains(remote.passNumber) ||
                            processedRemotePassNumbers.contains(visitorSig) ||
                            kioskPrefs.isRemoteVisitorProcessed(remote.passNumber) ||
                            kioskPrefs.isRemoteVisitorProcessed(visitorSig)

                    val isWebPortalSubmission = isUntrustedOrQrRemoteSubmission(
                        passNumber = remote.passNumber,
                        visitType = remote.visitType,
                        kioskSessionId = remoteSession,
                        remoteRowId = remoteRowId
                    )
                    var shouldRotateAfterWebSubmission = false
                    if (isWebPortalSubmission && !alreadyProcessed) {
                        val activeSession = _touchlessSessionId.value
                        val matchesLocal = remoteSession.isNotBlank() &&
                                remoteSession.equals(activeSession, ignoreCase = true)
                        val matchesCloud = if (!matchesLocal && remoteSession.isNotBlank()) {
                            appwriteService.fetchActiveQrSessionFromCloud(_activeBranch.value.id)
                                ?.trim()
                                ?.equals(remoteSession, ignoreCase = true) == true
                        } else {
                            false
                        }
                        val isSessionValid = remoteSession.isNotBlank() &&
                                (matchesLocal || matchesCloud) &&
                                !kioskPrefs.isQrSessionConsumed(remoteSession)
                        if (!isSessionValid) {
                            val rowToDelete = remoteRowId.ifBlank { remote.passNumber }
                            if (rowToDelete.isNotBlank() && appwriteService.isAuthenticated) {
                                appwriteService.deleteObsoletePassDocument(rowToDelete)
                            }
                            return@withLock
                        }
                        shouldRotateAfterWebSubmission = true
                    }

                    val upsertResult = repository.upsertRemoteVisitor(remote, _activeBranch.value)
                    val savedVisitor = upsertResult.visitor

                    processedRemotePassNumbers.add(remote.passNumber)
                    processedRemotePassNumbers.add(savedVisitor.passNumber)
                    processedRemotePassNumbers.add(visitorSig)
                    kioskPrefs.markRemoteVisitorProcessed(
                        remote.passNumber,
                        savedVisitor.passNumber,
                        visitorSig
                    )
                    if (shouldRotateAfterWebSubmission && remoteSession.isNotBlank()) {
                        kioskPrefs.markQrSessionConsumed(remoteSession)
                    }

                    val obsoletePass = upsertResult.obsoleteRemotePassNumber
                    val rowToDelete = when {
                        obsoletePass != null && remoteRowId.isNotBlank() && remoteRowId != savedVisitor.passNumber -> remoteRowId
                        obsoletePass != null -> obsoletePass
                        else -> null
                    }
                    if (rowToDelete != null && appwriteService.isAuthenticated) {
                        val cloudSaveRes = appwriteService.saveVisitorToCloud(savedVisitor)
                        if (cloudSaveRes.isSuccess) {
                            repository.markVisitorSynced(savedVisitor.id)
                            val savedRowId = AppwriteService.toSafeRowId(savedVisitor.passNumber)
                            val deleteRowId = AppwriteService.toSafeRowId(rowToDelete)
                            if (deleteRowId != savedRowId) {
                                appwriteService.deleteObsoletePassDocument(rowToDelete)
                            }
                        } else {
                            val errMsg = cloudSaveRes.exceptionOrNull()?.message ?: "Appwrite write failed"
                            _eventFlow.emit(
                                UiEvent.ShowSnackbar(
                                    "Web entry ${savedVisitor.passNumber} saved locally, but Appwrite DB save failed: $errMsg"
                                )
                            )
                        }
                    } else if (!savedVisitor.isSyncedToGoogleForm && appwriteService.isAuthenticated) {
                        val retryRes = appwriteService.saveVisitorToCloud(savedVisitor)
                        if (retryRes.isSuccess) {
                            repository.markVisitorSynced(savedVisitor.id)
                        }
                    }

                    if (shouldRotateAfterWebSubmission) {
                        withContext(Dispatchers.Main) {
                            rotateTouchlessSession(_activeBranch.value, publishToCloud = true)
                        }
                    }

                    // Only trigger live kiosk pass popup & automated emails for verified live QR check-ins
                    // (prevents duplicate emails across synced tablets and blocks spoofed non-QR triggers)
                    if (upsertResult.isNewlyInserted && !alreadyProcessed && shouldRotateAfterWebSubmission) {
                        handleIncomingRemoteVisitor(savedVisitor)
                    }
                }
            }
        )
    }

    private fun requireAppwriteAuth(): Boolean {
        if (appwriteService.isAuthenticated && _currentUser.value != null) {
            return true
        }
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Sign in with Google or Appwrite account to save or edit data."))
        }
        return false
    }

    private fun requireAdminRole(): Boolean {
        if (_userRole.value == UserRole.ADMIN) {
            return true
        }
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Admin role access is required for this action."))
        }
        return false
    }

    companion object {
        private val CANONICAL_PASS_REGEX = Regex("^[A-Z0-9]{2,12}-[A-Z0-9]{2,8}-\\d{6}$")

        internal fun isUntrustedOrQrRemoteSubmission(
            passNumber: String,
            visitType: String,
            kioskSessionId: String,
            remoteRowId: String
        ): Boolean {
            val cleanPass = passNumber.trim()
            val cleanSession = kioskSessionId.trim()
            val cleanRowId = remoteRowId.trim()
            if (cleanPass.startsWith("WEB-REG-", ignoreCase = true)) return true
            if (cleanSession.isNotBlank()) return true
            if (cleanRowId.startsWith("KS-", ignoreCase = true)) return true
            if (visitType.contains("(QR)", ignoreCase = true)) return true
            if (!CANONICAL_PASS_REGEX.matches(cleanPass.uppercase())) return true
            return false
        }
    }

    private fun syncFormWithBranch(branch: Branch) {
        val currentDepts = branch.defaultDepartments
        val nextDept = if (currentDepts.isNotEmpty() && !currentDepts.contains(_formState.value.department)) {
            currentDepts.first()
        } else {
            _formState.value.department
        }
        _formState.value = _formState.value.copy(
            countryCode = branch.countryCode.ifBlank { "+971" },
            department = nextDept
        )
    }

    private fun attachOrganizationSettingsListener() {
        appwriteService.startOrganizationConfigSync(
            scope = viewModelScope,
            onSeedDefaults = {
                if (appwriteService.isAuthenticated) {
                    syncAllSettingsToCloud()
                }
            },
            onConfigUpdated = { remoteBranches, remoteEmails, remoteActiveBranch, remoteAdminPin, remoteReceptionistPin, remoteAutoReset, _, remoteLegacySmtp, remoteEncryptedSmtp, remotePurposes, remoteTimeout ->
                if (remoteBranches.isNotEmpty()) {
                    val previousBranchId = _activeBranch.value.id
                    _branches.value = remoteBranches
                    kioskPrefs.saveBranches(remoteBranches)
                    val targetName = remoteActiveBranch ?: _activeBranch.value.name
                    val updatedActive = remoteBranches.find {
                        it.name.equals(targetName, ignoreCase = true) || it.id == _activeBranch.value.id
                    } ?: remoteBranches.first()
                    _activeBranch.value = updatedActive
                    if (previousBranchId != updatedActive.id || _touchlessSessionId.value.isBlank()) {
                        rotateTouchlessSession(updatedActive, publishToCloud = true)
                    }
                    kioskPrefs.activeBranchName = updatedActive.name
                    syncFormWithBranch(updatedActive)
                }
                if (!remotePurposes.isNullOrEmpty()) {
                    _visitPurposes.value = remotePurposes
                    kioskPrefs.saveVisitPurposes(remotePurposes)
                    if (!remotePurposes.contains(_formState.value.purpose)) {
                        _formState.value = _formState.value.copy(purpose = remotePurposes.first())
                    }
                }
                if (remoteEmails.isNotEmpty()) {
                    _departmentEmails.value = remoteEmails
                    kioskPrefs.saveDepartmentEmails(remoteEmails)
                }
                if (!remoteAdminPin.isNullOrBlank()) {
                    _adminPin.value = remoteAdminPin
                    kioskPrefs.adminPin = remoteAdminPin
                }
                if (!remoteReceptionistPin.isNullOrBlank()) {
                    _receptionistPin.value = remoteReceptionistPin
                    kioskPrefs.receptionistPin = remoteReceptionistPin
                }
                if (remoteAutoReset != null) {
                    _autoResetSeconds.value = remoteAutoReset
                    kioskPrefs.kioskAutoResetSeconds = remoteAutoReset
                }
                if (remoteTimeout != null) {
                    _screenTimeoutMinutes.value = remoteTimeout
                    kioskPrefs.screenTimeoutMinutes = remoteTimeout
                }
                if (!remoteEncryptedSmtp.isNullOrBlank()) {
                    pendingEncryptedSmtpBlob = remoteEncryptedSmtp
                    val cachedPassphrase = kioskPrefs.smtpSyncPassphrase
                    if (cachedPassphrase.isNotBlank()) {
                        viewModelScope.launch(Dispatchers.Default) {
                            val decrypted = com.example.util.CloudSmtpCipher.decryptSmtpConfig(
                                remoteEncryptedSmtp,
                                cachedPassphrase
                            )
                            if (decrypted != null) {
                                _smtpConfig.value = decrypted
                                kioskPrefs.saveSmtpConfig(decrypted)
                                _isRemoteSmtpLocked.value = false
                            } else {
                                _isRemoteSmtpLocked.value = true
                            }
                        }
                    } else {
                        _isRemoteSmtpLocked.value = true
                    }
                } else if (remoteLegacySmtp != null) {
                    _smtpConfig.value = remoteLegacySmtp
                    kioskPrefs.saveSmtpConfig(remoteLegacySmtp)
                    _isRemoteSmtpLocked.value = false
                }
            }
        )
    }

    fun syncAllSettingsToCloud() {
        if (!appwriteService.isAuthenticated) return
        viewModelScope.launch {
            val passphrase = kioskPrefs.smtpSyncPassphrase
            val encryptedSmtpBlob = if (passphrase.isNotBlank()) {
                kotlinx.coroutines.withContext(Dispatchers.Default) {
                    com.example.util.CloudSmtpCipher.encryptSmtpConfig(_smtpConfig.value, passphrase)
                }
            } else {
                null
            }
            if (encryptedSmtpBlob != null) {
                pendingEncryptedSmtpBlob = encryptedSmtpBlob
            }
            appwriteService.saveOrganizationConfig(
                branches = _branches.value,
                departmentEmails = _departmentEmails.value,
                activeBranchName = _activeBranch.value.name,
                adminPin = _adminPin.value,
                receptionistPin = _receptionistPin.value,
                autoResetSeconds = _autoResetSeconds.value,
                themeMode = null,
                encryptedSmtpBlob = encryptedSmtpBlob,
                visitPurposes = _visitPurposes.value,
                screenTimeoutMinutes = _screenTimeoutMinutes.value,
                activeBranchId = _activeBranch.value.id,
                activeQrSession = _touchlessSessionId.value
            )
        }
    }

    fun onAuthUserChanged(user: AppwriteUser?) {
        handleAccountSession(user)
    }

    fun recordFailedPinAttempt() {
        val now = System.currentTimeMillis()
        val currentAttempts = if (now >= _pinLockoutUntilMs.value && _pinFailedAttempts.value >= KioskPreferences.MAX_PIN_ATTEMPTS) {
            1
        } else {
            _pinFailedAttempts.value + 1
        }
        _pinFailedAttempts.value = currentAttempts
        kioskPrefs.pinFailedAttempts = currentAttempts
        if (currentAttempts >= KioskPreferences.MAX_PIN_ATTEMPTS) {
            val lockoutUntil = now + KioskPreferences.PIN_LOCKOUT_DURATION_MS
            _pinLockoutUntilMs.value = lockoutUntil
            kioskPrefs.pinLockoutUntilMs = lockoutUntil
        }
    }

    fun resetPinLockout() {
        _pinFailedAttempts.value = 0
        _pinLockoutUntilMs.value = 0L
        kioskPrefs.pinFailedAttempts = 0
        kioskPrefs.pinLockoutUntilMs = 0L
    }

    override fun onCleared() {
        super.onCleared()
        appwriteService.stopRealtimeSync()
    }

    // Role Switcher & PIN Auth
    fun requestRoleUnlock(targetRole: String? = null) {
        _targetPinRole.value = targetRole
        _showPinDialog.value = true
    }

    fun requestAdminAccess() {
        requestRoleUnlock("ADMIN")
    }

    fun dismissPinDialog() {
        _showPinDialog.value = false
        _targetPinRole.value = null
    }

    fun unlockRole(role: UserRole) {
        _showPinDialog.value = false
        _targetPinRole.value = null
        _userRole.value = role
        kioskPrefs.userRole = role
        _logBranchFilter.value = if (role == UserRole.ADMIN) "ALL" else "CURRENT"
        _currentTab.value = if (role == UserRole.ADMIN && _currentUser.value == null) 2 else 0
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Switched to ${role.displayName}"))
        }
    }

    fun unlockAdmin() {
        unlockRole(UserRole.ADMIN)
    }

    fun enterKioskMode() {
        unlockRole(UserRole.VISITOR_KIOSK)
    }

    fun enterReceptionistMode() {
        unlockRole(UserRole.RECEPTIONIST)
    }

    fun setBranch(branch: Branch) {
        if (!requireAppwriteAuth()) return
        _activeBranch.value = branch
        rotateTouchlessSession(branch, publishToCloud = false)
        kioskPrefs.activeBranchName = branch.name
        syncFormWithBranch(branch)
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Active branch set to: ${branch.name} and synced!"))
        }
    }

    // Dynamic Branches Management
    fun addBranch(
        name: String,
        shortCode: String,
        city: String,
        subtitle: String,
        countryCode: String = "+971",
        facilityLocation: String = "",
        initialDepartments: List<String>
    ) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val cleanId = shortCode.lowercase().replace("-", "_").ifBlank { name.lowercase().replace(" ", "_") }
        val cleanCity = city.trim()
        val cleanSub = subtitle.trim().ifBlank { "SAIT Group Operations Facility" }
        val cleanLoc = facilityLocation.trim().ifBlank { "$cleanSub, $cleanCity" }
        val cleanCountry = countryCode.trim().ifBlank { BranchRegistry.inferCountryCode(cleanCity, name) }
        val newBranch = Branch(
            id = cleanId,
            name = name.trim(),
            shortCode = shortCode.trim().uppercase(),
            city = cleanCity,
            subtitle = cleanSub,
            defaultDepartments = if (initialDepartments.isNotEmpty()) initialDepartments else listOf("PROJECTS", "QHSE", "MANAGEMENT"),
            countryCode = cleanCountry,
            facilityLocation = cleanLoc
        )

        val updatedList = _branches.value + newBranch
        _branches.value = updatedList
        kioskPrefs.saveBranches(updatedList)
        syncAllSettingsToCloud()

        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Branch '${newBranch.name}' added and synced to Appwrite Cloud!"))
        }
    }

    fun updateBranchDetails(
        branchId: String,
        name: String,
        shortCode: String,
        city: String,
        subtitle: String,
        countryCode: String = "+971",
        facilityLocation: String = ""
    ) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val cleanName = name.trim()
        val cleanCode = shortCode.trim().uppercase()
        val cleanCity = city.trim()
        val cleanSub = subtitle.trim().ifBlank { "SAIT Group Operations Facility" }
        val cleanLoc = facilityLocation.trim().ifBlank { "$cleanSub, $cleanCity" }
        val cleanCountry = countryCode.trim().ifBlank { BranchRegistry.inferCountryCode(cleanCity, cleanName) }
        if (cleanName.isBlank() || cleanCode.isBlank() || cleanCity.isBlank()) return

        val updatedList = _branches.value.map { b ->
            if (b.id == branchId) {
                b.copy(
                    name = cleanName,
                    shortCode = cleanCode,
                    city = cleanCity,
                    subtitle = cleanSub,
                    countryCode = cleanCountry,
                    facilityLocation = cleanLoc
                )
            } else b
        }
        _branches.value = updatedList
        kioskPrefs.saveBranches(updatedList)

        if (_activeBranch.value.id == branchId) {
            val updatedActive = updatedList.first { it.id == branchId }
            _activeBranch.value = updatedActive
            kioskPrefs.activeBranchName = updatedActive.name
            syncFormWithBranch(updatedActive)
        }

        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Branch details updated and synced to Appwrite Cloud!"))
        }
    }

    fun removeBranch(branchId: String) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        if (_branches.value.size <= 1) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Cannot delete the only remaining branch."))
            }
            return
        }

        val updatedList = _branches.value.filterNot { it.id == branchId }
        _branches.value = updatedList
        kioskPrefs.saveBranches(updatedList)

        // If the active branch was deleted, switch to the first available branch
        if (_activeBranch.value.id == branchId) {
            val fallback = updatedList.first()
            _activeBranch.value = fallback
            kioskPrefs.activeBranchName = fallback.name
            syncFormWithBranch(fallback)
        }

        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Branch removed and synced to Appwrite Cloud."))
        }
    }

    // Dynamic Departments Management
    fun addDepartment(branchId: String, departmentName: String) {
        if (!requireAppwriteAuth()) return
        val deptClean = departmentName.trim().uppercase()
        if (deptClean.isBlank()) return

        val updatedList = _branches.value.map { branch ->
            if (branch.id == branchId && !branch.defaultDepartments.contains(deptClean)) {
                branch.copy(defaultDepartments = branch.defaultDepartments + deptClean)
            } else {
                branch
            }
        }
        _branches.value = updatedList
        kioskPrefs.saveBranches(updatedList)

        if (_activeBranch.value.id == branchId) {
            _activeBranch.value = updatedList.first { it.id == branchId }
        }

        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Department '$deptClean' added and synced."))
        }
    }

    fun removeDepartment(branchId: String, departmentName: String) {
        if (!requireAppwriteAuth()) return
        val targetBranch = _branches.value.find { it.id == branchId } ?: return
        if (targetBranch.defaultDepartments.size <= 1) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Cannot remove the last remaining department."))
            }
            return
        }

        val updatedList = _branches.value.map { branch ->
            if (branch.id == branchId) {
                branch.copy(defaultDepartments = branch.defaultDepartments.filterNot { it == departmentName })
            } else {
                branch
            }
        }
        _branches.value = updatedList
        kioskPrefs.saveBranches(updatedList)

        if (_activeBranch.value.id == branchId) {
            val updatedActive = updatedList.first { it.id == branchId }
            _activeBranch.value = updatedActive
            syncFormWithBranch(updatedActive)
        }

        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Department '$departmentName' removed and synced."))
        }
    }

    // Dynamic Purpose of Visit Options Management
    fun addVisitPurpose(purposeName: String) {
        if (!requireAppwriteAuth()) return
        val clean = purposeName.trim()
        if (clean.isBlank()) return
        if (_visitPurposes.value.any { it.equals(clean, ignoreCase = true) }) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Purpose '$clean' already exists."))
            }
            return
        }
        // Keep "Other" at the end if present
        val current = _visitPurposes.value.toMutableList()
        val otherIndex = current.indexOfFirst { it.equals("Other", ignoreCase = true) }
        if (otherIndex >= 0) {
            current.add(otherIndex, clean)
        } else {
            current.add(clean)
        }
        _visitPurposes.value = current
        kioskPrefs.saveVisitPurposes(current)
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Purpose of visit '$clean' added and synced!"))
        }
    }

    fun removeVisitPurpose(purposeName: String) {
        if (!requireAppwriteAuth()) return
        if (_visitPurposes.value.size <= 1) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Cannot remove the last remaining purpose option."))
            }
            return
        }
        val updated = _visitPurposes.value.filterNot { it.equals(purposeName, ignoreCase = true) }
        _visitPurposes.value = updated
        kioskPrefs.saveVisitPurposes(updated)
        if (_formState.value.purpose.equals(purposeName, ignoreCase = true)) {
            _formState.value = _formState.value.copy(purpose = updated.first())
        }
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Purpose of visit '$purposeName' removed and synced."))
        }
    }

    // Department Email Recipients Management
    fun updateDepartmentEmails(branchId: String, department: String, emailString: String) {
        if (!requireAppwriteAuth()) return
        val key = "${branchId}::${department}"
        val updatedMap = _departmentEmails.value.toMutableMap()
        if (emailString.isBlank()) {
            updatedMap.remove(key)
        } else {
            updatedMap[key] = emailString.trim()
        }
        _departmentEmails.value = updatedMap
        kioskPrefs.saveDepartmentEmails(updatedMap)
        syncAllSettingsToCloud()

        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Email recipients for $department updated and synced."))
        }
    }

    fun getEmailsForDepartment(branch: Branch, department: String): List<String> {
        val key = "${branch.id}::${department}"
        val raw = _departmentEmails.value[key]
        if (!raw.isNullOrBlank()) {
            return raw.split(",")
                .map { it.trim() }
                .filter { it.contains("@") }
        }
        // Fallback default format:
        val cleanDept = department.lowercase().replace(" ", ".").replace("&", "and")
        val cleanCity = branch.city.lowercase().take(3)
        return listOf("$cleanDept.$cleanCity@saitgroup.com", "reception.$cleanCity@saitgroup.com")
    }

    fun updateAdminPin(newPin: String) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val cleaned = newPin.trim()
        if (!cleaned.matches(Regex("^\\d{4,6}$"))) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Admin PIN must be 4 to 6 digits."))
            }
            return
        }
        if (cleaned == _receptionistPin.value) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Admin PIN must be different from the Receptionist PIN."))
            }
            return
        }
        kioskPrefs.adminPin = cleaned
        _adminPin.value = cleaned
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Admin PIN updated and synced to Appwrite Cloud."))
        }
    }

    fun updateReceptionistPin(newPin: String) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val cleaned = newPin.trim()
        if (!cleaned.matches(Regex("^\\d{4,6}$"))) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Receptionist PIN must be 4 to 6 digits."))
            }
            return
        }
        if (cleaned == _adminPin.value) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Receptionist PIN cannot match the Admin PIN."))
            }
            return
        }
        kioskPrefs.receptionistPin = cleaned
        _receptionistPin.value = cleaned
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Receptionist PIN updated and synced to Appwrite Cloud."))
        }
    }

    fun updateAutoResetSeconds(seconds: Int) {
        if (!requireAppwriteAuth()) return
        kioskPrefs.kioskAutoResetSeconds = seconds
        _autoResetSeconds.value = seconds
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Auto-reset timer set to ${seconds}s and synced."))
        }
    }

    fun updateScreenTimeoutMinutes(minutes: Int) {
        if (!requireAppwriteAuth()) return
        kioskPrefs.screenTimeoutMinutes = minutes
        _screenTimeoutMinutes.value = minutes
        syncAllSettingsToCloud()
        viewModelScope.launch {
            val label = when (minutes) {
                KioskPreferences.TIMEOUT_ALWAYS_ON -> "Always On (Kiosk mode)"
                KioskPreferences.TIMEOUT_SYSTEM -> "Device System Default"
                else -> "${minutes} minute(s)"
            }
            _eventFlow.emit(UiEvent.ShowSnackbar("Screen timeout set to $label across all devices."))
        }
    }

    fun setKioskLauncherEnabled(enabled: Boolean, emitFeedback: Boolean = true) {
        if (emitFeedback && !requireAppwriteAuth()) return
        kioskPrefs.isKioskLauncherEnabled = enabled
        _isKioskLauncherEnabled.value = enabled
        if (emitFeedback) {
            viewModelScope.launch {
                val msg = if (enabled) {
                    "SAIT Pass+ launcher enabled. Choose SAIT Pass+ in Home app settings."
                } else {
                    "SAIT Pass+ removed as launcher. Device reverted to system Home app."
                }
                _eventFlow.emit(UiEvent.ShowSnackbar(msg))
            }
        }
    }

    fun setDisableNotificationPanel(disabled: Boolean) {
        if (!requireAppwriteAuth()) return
        kioskPrefs.disableNotificationPanel = disabled
        _disableNotificationPanel.value = disabled
        viewModelScope.launch {
            val msg = if (disabled) {
                "Notification panel & system bar lock enabled for Kiosk Mode."
            } else {
                "Notification panel access restored."
            }
            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
        }
    }

    fun setTab(index: Int) {
        _currentTab.value = index
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setLogFilter(filter: String) {
        _logFilter.value = filter
    }

    fun setLogBranchFilter(filter: String) {
        _logBranchFilter.value = if (_userRole.value == UserRole.RECEPTIONIST) "CURRENT" else filter
    }

    fun onFullNameChange(value: String) {
        _formState.value = _formState.value.copy(
            fullName = value,
            fullNameError = if (value.isBlank()) "Full name is required" else null
        )
    }

    fun onMobileNumberChange(value: String) {
        val hasInvalidChars = value.any { !it.isDigit() && it != '+' && it != ' ' && it != '-' }
        _formState.value = _formState.value.copy(
            mobileNumber = value,
            mobileError = when {
                value.isBlank() -> "Mobile number is required"
                hasInvalidChars -> "Enter numbers only"
                else -> null
            }
        )
    }

    fun onCompanyNameChange(value: String) {
        _formState.value = _formState.value.copy(
            companyName = value,
            companyError = if (value.isBlank()) "Company name is required" else null
        )
    }

    fun onVisitTypeChange(value: String) {
        _formState.value = _formState.value.copy(visitType = value)
    }

    fun onDepartmentChange(value: String) {
        _formState.value = _formState.value.copy(department = value)
    }

    fun onPurposeChange(value: String) {
        _formState.value = _formState.value.copy(
            purpose = value,
            customPurposeError = if (value == "Other" && _formState.value.customPurpose.isBlank()) "Please specify purpose" else null
        )
    }

    fun onCustomPurposeChange(value: String) {
        _formState.value = _formState.value.copy(
            customPurpose = value,
            customPurposeError = if (value.isBlank()) "Please specify purpose" else null
        )
    }

    fun onCountryCodeChange(code: String) {
        _formState.value = _formState.value.copy(countryCode = code)
    }

    fun onEmailChange(value: String) {
        val trimmed = value.trim()
        val emailErr = when {
            trimmed.isBlank() -> "Email ID is required"
            !trimmed.contains("@") || !trimmed.contains(".") -> "Please enter a valid email address"
            else -> null
        }
        _formState.value = _formState.value.copy(
            email = value,
            emailError = emailErr
        )
    }

    fun onPersonToMeetChange(value: String) {
        _formState.value = _formState.value.copy(personToMeet = value)
    }

    fun updateBranchSafetyInfo(
        branchId: String,
        guidelines: String,
        helpline: String,
        contactName: String = "",
        facilityLocation: String? = null
    ) {
        if (!requireAppwriteAuth()) return
        val updated = _branches.value.map { b ->
            if (b.id == branchId) {
                b.copy(
                    safetyGuidelines = guidelines.trim(),
                    safetyHelpline = helpline.trim(),
                    safetyContactName = contactName.trim(),
                    facilityLocation = facilityLocation?.trim() ?: b.facilityLocation
                )
            } else b
        }
        _branches.value = updated
        kioskPrefs.saveBranches(updated)
        if (_activeBranch.value.id == branchId) {
            _activeBranch.value = updated.first { it.id == branchId }
        }
        syncAllSettingsToCloud()
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Safety guidelines, helpline, and facility location updated and synced!"))
        }
    }

    fun updateBranchLogo(branchId: String, logoUri: String?) {
        if (!requireAppwriteAuth()) return
        val updated = _branches.value.map { b ->
            if (b.id == branchId) {
                b.copy(logoUri = logoUri)
            } else b
        }
        _branches.value = updated
        kioskPrefs.saveBranches(updated)
        if (_activeBranch.value.id == branchId) {
            _activeBranch.value = updated.first { it.id == branchId }
        }
        syncAllSettingsToCloud()
        viewModelScope.launch {
            val msg = if (logoUri != null) "Company logo updated and synced." else "Company logo removed and synced."
            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
        }
    }

    fun updateBranchEmergencyExitDrawing(branchId: String, drawingUri: String?) {
        if (!requireAppwriteAuth()) return
        val updated = _branches.value.map { b ->
            if (b.id == branchId) {
                b.copy(emergencyExitDrawingUri = drawingUri)
            } else b
        }
        _branches.value = updated
        kioskPrefs.saveBranches(updated)
        if (_activeBranch.value.id == branchId) {
            _activeBranch.value = updated.first { it.id == branchId }
        }
        syncAllSettingsToCloud()
        viewModelScope.launch {
            val msg = if (drawingUri != null) "Emergency exit drawing updated and synced." else "Emergency exit drawing removed and synced."
            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
        }
    }

    fun submitRegistration() {
        if (!requireAppwriteAuth()) return
        val current = _formState.value

        var hasError = false
        var nameErr: String? = null
        var phoneErr: String? = null
        var emailErr: String? = null
        var compErr: String? = null
        var custErr: String? = null

        if (current.fullName.isBlank()) {
            nameErr = "Full name is required"
            hasError = true
        }
        if (current.mobileNumber.isBlank()) {
            phoneErr = "Mobile number is required"
            hasError = true
        } else if (current.mobileNumber.any { !it.isDigit() && it != '+' && it != ' ' && it != '-' }) {
            phoneErr = "Enter numbers only"
            hasError = true
        }
        if (current.email.isBlank()) {
            emailErr = "Email ID is required"
            hasError = true
        } else if (!current.email.trim().contains("@") || !current.email.trim().contains(".")) {
            emailErr = "Please enter a valid email address"
            hasError = true
        }
        if (current.companyName.isBlank()) {
            compErr = "Company name is required"
            hasError = true
        }
        if (current.purpose == "Other" && current.customPurpose.isBlank()) {
            custErr = "Please specify purpose"
            hasError = true
        }

        if (hasError) {
            _formState.value = current.copy(
                fullNameError = nameErr,
                mobileError = phoneErr,
                emailError = emailErr,
                companyError = compErr,
                customPurposeError = custErr
            )
            return
        }

        _formState.value = current.copy(isSubmitting = true)

        viewModelScope.launch {
            val branch = _activeBranch.value
            val result = repository.registerVisitor(
                fullName = current.fullName,
                mobileNumber = current.fullMobileNumber,
                companyName = current.companyName,
                visitType = current.visitType,
                department = current.department,
                purpose = current.purpose,
                customPurpose = current.customPurpose,
                personToMeet = current.personToMeet,
                email = current.email.trim(),
                branch = branch
            )

            result.onSuccess { visitor ->
                val nextDept = branch.defaultDepartments.firstOrNull() ?: "PROJECTS"
                _formState.value = RegistrationFormState(
                    countryCode = branch.countryCode.ifBlank { "+971" },
                    department = nextDept
                )
                val sig = buildVisitorSignature(visitor)
                processedRemotePassNumbers.add(visitor.passNumber)
                processedRemotePassNumbers.add(sig)
                kioskPrefs.markRemoteVisitorProcessed(visitor.passNumber, sig)
                showPass(visitor)
                dispatchRegistrationEmails(visitor, branch, triggerIntentFallbackIfNoSmtp = true)

                val currentSmtp = _smtpConfig.value
                val recipients = getEmailsForDepartment(branch, visitor.department)
                val deliveryMethod = when {
                    currentSmtp.enabled && currentSmtp.host.isNotBlank() -> "Outgoing SMTP (${currentSmtp.host})"
                    else -> "Device Email App (Configure SMTP in Admin for automatic delivery)"
                }

                val statusMsg = if (visitor.email.isNotBlank()) {
                    "Pass ${visitor.passNumber} issued! Pass & Safety Briefing sent to ${visitor.email} and alert dispatched to ${visitor.department}."
                } else {
                    "Pass ${visitor.passNumber} issued! Alert routed via $deliveryMethod to ${visitor.department} (${recipients.size} recipients)."
                }
                _eventFlow.emit(UiEvent.ShowSnackbar(statusMsg))
            }.onFailure { err ->
                _formState.value = current.copy(isSubmitting = false)
                _eventFlow.emit(UiEvent.ShowSnackbar(err.message ?: "Failed to register. Please try again."))
            }
        }
    }

    private fun escapeHtml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    private fun sanitizeTelHref(phone: String): String {
        return phone.filter { it.isDigit() || it == '+' }
    }

    private fun dispatchRegistrationEmails(
        visitor: VisitorEntity,
        branch: Branch,
        triggerIntentFallbackIfNoSmtp: Boolean = true
    ) {
        val currentSmtp = _smtpConfig.value
        val recipients = getEmailsForDepartment(branch, visitor.department)
        val subject = "[SAIT Visitor Alert - ${branch.shortCode}] Visitor Arrived: ${visitor.fullName} (${visitor.companyName})"
        val safeBranchName = escapeHtml(branch.name)
        val safeBranchLocation = escapeHtml(branch.displayFacilityLocation)
        val safePassNumber = escapeHtml(visitor.passNumber)
        val safeCheckInTime = escapeHtml(visitor.checkInFormattedTime)
        val safeFullName = escapeHtml(visitor.fullName)
        val safeCompanyName = escapeHtml(visitor.companyName)
        val safeHostName = escapeHtml(if (visitor.personToMeet.isNotBlank()) visitor.personToMeet else "Reception Desk")
        val safeDepartment = escapeHtml(visitor.department)
        val safeVisitType = escapeHtml(visitor.visitType)
        val safePurpose = escapeHtml(visitor.purpose)
        val safeMobile = escapeHtml(visitor.mobileNumber)
        val safeMobileHref = sanitizeTelHref(visitor.mobileNumber)
        val safeVisitorEmail = escapeHtml(visitor.email.trim())
        val safeSafetyGuidelines = escapeHtml(branch.safetyGuidelines)
        val safeSafetyContact = escapeHtml(branch.safetyContactName)
        val safeSafetyHelpline = escapeHtml(branch.safetyHelpline)
        val safeSafetyHelplineHref = sanitizeTelHref(branch.safetyHelpline)

        val emailBody = buildString {
            appendLine("=================================================================")
            appendLine("SAIT GROUP — VISITOR ARRIVAL & CHECK-IN NOTIFICATION")
            appendLine("=================================================================")
            appendLine("Facility:       ${branch.name} (${branch.city})")
            appendLine("Address:        ${branch.displayFacilityLocation}")
            appendLine("Department:     ${visitor.department}")
            appendLine("Pass Number:    ${visitor.passNumber}")
            appendLine("Check-In Time:  ${visitor.checkInFormattedTime}")
            appendLine("Status:         ${visitor.status}")
            appendLine()
            appendLine("VISITOR INFORMATION:")
            appendLine("-----------------------------------------------------------------")
            appendLine("• Full Name:        ${visitor.fullName}")
            appendLine("• Company:          ${visitor.companyName}")
            appendLine("• Contact Number:   ${visitor.mobileNumber}")
            if (visitor.email.isNotBlank()) {
                appendLine("• Email Address:    ${visitor.email}")
            }
            appendLine("• Visit Type:       ${visitor.visitType}")
            appendLine("• Purpose of Visit: ${visitor.purpose}")
            appendLine("• Host / To Meet:   ${if (visitor.personToMeet.isNotBlank()) visitor.personToMeet else "Reception Desk"}")
            appendLine()
            appendLine("HOST ACTION:")
            appendLine("Please proceed to the Reception / Lobby to welcome your visitor,")
            appendLine("or notify the front desk if you require them to be directed to a meeting room.")
            appendLine()
            appendLine("Automated notification generated by SAIT Pass+.")
        }

        val emailHtml = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"/></head>
            <body style="margin: 0; padding: 20px; background-color: #F1F5F9; color: #0F172A; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;">
                <div style="max-width: 620px; margin: 0 auto; background-color: #FFFFFF; border-radius: 14px; overflow: hidden; border: 1px solid #CBD5E1; border-top: 4px solid #0F2942;">
                    <!-- Executive Header (Solid light surface + crisp dark ink for universal email legibility) -->
                    <div style="background-color: #EAF2FF; padding: 22px 26px; border-bottom: 1px solid #BFDBFE; color: #0F172A;">
                        <table style="width: 100%; border-collapse: collapse;">
                            <tr>
                                <td>
                                    <div style="display: inline-block; padding: 4px 10px; border-radius: 20px; background-color: #DCFCE7; border: 1px solid #86EFAC; color: #064E3B; font-size: 11px; font-weight: 800; letter-spacing: 0.6px; margin-bottom: 8px;">
                                        &#9679; VISITOR ARRIVED AT RECEPTION
                                    </div>
                                    <h1 style="margin: 0; font-size: 21px; font-weight: 800; letter-spacing: 0.3px; color: #0F172A;">SAIT GROUP VISITOR ALERT</h1>
                                    <p style="margin: 6px 0 0 0; font-size: 13px; color: #1E293B; font-weight: 600;">$safeBranchName &bull; $safeBranchLocation</p>
                                </td>
                            </tr>
                        </table>
                    </div>

                    <!-- Pass ID Ribbon -->
                    <div style="background-color: #F8FAFC; padding: 14px 26px; border-bottom: 1px solid #CBD5E1;">
                        <table style="width: 100%; border-collapse: collapse;">
                            <tr>
                                <td style="vertical-align: middle;">
                                    <span style="font-size: 11px; font-weight: 700; color: #334155; text-transform: uppercase; letter-spacing: 0.8px;">OFFICIAL PASS NUMBER</span><br/>
                                    <span style="font-size: 20px; font-weight: 800; color: #0F172A; font-family: 'SF Mono', Consolas, Monaco, monospace; letter-spacing: 1px;">$safePassNumber</span>
                                </td>
                                <td style="text-align: right; vertical-align: middle;">
                                    <span style="font-size: 11px; font-weight: 700; color: #334155; text-transform: uppercase;">CHECK-IN TIME</span><br/>
                                    <span style="font-size: 14px; font-weight: 800; color: #0F2942;">$safeCheckInTime</span>
                                </td>
                            </tr>
                        </table>
                    </div>

                    <!-- Visitor Details Table -->
                    <div style="padding: 22px 26px; color: #0F172A;">
                        <table style="width: 100%; border-collapse: collapse;">
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700; width: 38%; border-bottom: 1px solid #E2E8F0;">Visitor Name:</td>
                                <td style="padding: 10px 0; font-weight: 800; color: #0F172A; font-size: 15px; border-bottom: 1px solid #E2E8F0;">$safeFullName</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Company:</td>
                                <td style="padding: 10px 0; font-weight: 700; color: #0F172A; font-size: 14px; border-bottom: 1px solid #E2E8F0;">$safeCompanyName</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Host / Meeting With:</td>
                                <td style="padding: 10px 0; font-weight: 800; color: #0F2942; font-size: 14px; border-bottom: 1px solid #E2E8F0;">$safeHostName</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Department:</td>
                                <td style="padding: 10px 0; font-weight: 700; color: #0F172A; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$safeDepartment</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Type &amp; Purpose:</td>
                                <td style="padding: 10px 0; font-weight: 600; color: #0F172A; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$safeVisitType &bull; $safePurpose</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700;">Contact Phone:</td>
                                <td style="padding: 10px 0; font-weight: 700; color: #0F172A; font-size: 13px;">
                                    <a href="tel:$safeMobileHref" style="color: #0F2942; text-decoration: underline; font-weight: 700;">$safeMobile</a>
                                </td>
                            </tr>
                            ${if (visitor.email.isNotBlank()) """
                            <tr>
                                <td style="padding: 10px 0; color: #334155; font-size: 13px; font-weight: 700; border-top: 1px solid #E2E8F0;">Email Address:</td>
                                <td style="padding: 10px 0; border-top: 1px solid #E2E8F0;">
                                    <a href="mailto:$safeVisitorEmail" style="color: #0F2942; text-decoration: underline; font-size: 13px; font-weight: 700;">$safeVisitorEmail</a>
                                </td>
                            </tr>
                            """ else ""}
                        </table>

                        <!-- Host Action Callout Box -->
                        <div style="margin-top: 22px; padding: 14px 18px; background-color: #EFF6FF; border: 1px solid #BFDBFE; border-left: 4px solid #0F2942; border-radius: 8px;">
                            <p style="margin: 0; font-size: 13px; font-weight: 800; color: #0F172A;">Host Action Recommended:</p>
                            <p style="margin: 4px 0 0 0; font-size: 12.5px; color: #1E293B; line-height: 1.5;">
                                Your visitor is waiting at the Reception / Main Lobby. Please receive your visitor promptly or inform the receptionist if you are in a meeting.
                            </p>
                        </div>
                    </div>

                    <!-- Footer -->
                    <div style="padding: 14px 26px; font-size: 11.5px; color: #334155; font-weight: 600; text-align: center; border-top: 1px solid #E2E8F0; background-color: #F8FAFC;">
                        Dispatched automatically by SAIT Pass+ &bull; Confidential
                    </div>
                </div>
            </body>
            </html>
        """.trimIndent()

        // 1. Automatically send Official Pass & Safety Briefing to visitor's email
        val cleanVisitorEmail = visitor.email.trim()
        if (cleanVisitorEmail.isNotBlank() && cleanVisitorEmail.contains("@")) {
            val regDateStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(visitor.timestamp))
            val regTimeStr = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(visitor.timestamp))
            val visitorSubject = "[Visitor Pass - ${visitor.passNumber}] Official Pass & Safety Briefing - ${branch.name}"
            val visitorBody = buildString {
                appendLine("=================================================================")
                appendLine("${branch.name.uppercase()} — OFFICIAL VISITOR PASS & SAFETY INDUCTION")
                appendLine("=================================================================")
                appendLine("Dear ${visitor.fullName},")
                appendLine("Welcome to ${branch.name} (${branch.displayFacilityLocation}).")
                appendLine("Your visitor pass has been confirmed and registered in our central security system.")
                appendLine()
                appendLine("OFFICIAL VISITOR PASS DETAILS:")
                appendLine("-----------------------------------------------------------------")
                appendLine("• Pass Number:       ${visitor.passNumber}")
                appendLine("• Registration Date: $regDateStr")
                appendLine("• Registration Time: $regTimeStr")
                appendLine("• Visitor Name:      ${visitor.fullName}")
                appendLine("• Company:           ${visitor.companyName}")
                appendLine("• Facility Address:  ${branch.displayFacilityLocation}")
                appendLine("• Department:        ${visitor.department}")
                appendLine("• Host / To Meet:    ${if (visitor.personToMeet.isNotBlank()) visitor.personToMeet else "Reception Desk"}")
                appendLine("• Purpose:           ${visitor.purpose}")
                appendLine()
                appendLine("MANDATORY QHSE SAFETY GUIDELINES:")
                appendLine("-----------------------------------------------------------------")
                appendLine(branch.safetyGuidelines)
                appendLine()
                appendLine("KEY SAFETY RULES FOR VISITORS:")
                appendLine("1. Visitor Identification: Keep your visitor pass visible at all times.")
                appendLine("2. Escort Requirement: Remain accompanied by your host in all operational areas.")
                appendLine("3. Mandatory PPE: Wear safety shoes, high-vis vest, and eye protection in workshop zones.")
                appendLine("4. Photography: Unauthorized photography or filming is strictly prohibited.")
                appendLine("5. Emergency Evacuation: In case of alarm, follow green signs to Assembly Point 1.")
                appendLine()
                appendLine("EMERGENCY ASSISTANCE & HELPLINE:")
                appendLine("-----------------------------------------------------------------")
                if (branch.safetyContactName.isNotBlank()) {
                    appendLine("Safety Officer: ${branch.safetyContactName}")
                }
                appendLine("Emergency Hotline: ${branch.safetyHelpline}")
                appendLine()
                appendLine("Thank you for your cooperation and keeping our workplace safe.")
                appendLine("${branch.name} Facility & Security Management")
            }

            val visitorHtml = """
                <!DOCTYPE html>
                <html>
                <head><meta charset="utf-8"/></head>
                <body style="margin: 0; padding: 20px; background-color: #F1F5F9; color: #0F172A; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;">
                    <div style="max-width: 620px; margin: 0 auto; background-color: #FFFFFF; border-radius: 14px; overflow: hidden; border: 1px solid #CBD5E1; border-top: 4px solid #0F2942;">
                        <!-- Header Banner (Solid light surface + dark ink) -->
                        <div style="background-color: #EAF2FF; padding: 22px 26px; border-bottom: 1px solid #BFDBFE; color: #0F172A;">
                            <div style="display: inline-block; padding: 4px 10px; border-radius: 20px; background-color: #DBEAFE; border: 1px solid #93C5FD; color: #0F2942; font-size: 11px; font-weight: 800; letter-spacing: 0.6px; margin-bottom: 8px;">
                                OFFICIAL DIGITAL PASS &bull; VERIFIED
                            </div>
                            <h1 style="margin: 0; font-size: 21px; font-weight: 800; letter-spacing: 0.3px; color: #0F172A;">OFFICIAL VISITOR PASS</h1>
                            <p style="margin: 6px 0 0 0; font-size: 13px; color: #1E293B; font-weight: 600;">$safeBranchName &bull; $safeBranchLocation</p>
                        </div>

                        <!-- Pass ID Card Showcase (High-contrast dark text on soft blue-tinted card) -->
                        <div style="padding: 22px 26px 12px 26px;">
                            <div style="background-color: #EFF6FF; border: 2px solid #1E3A8A; border-radius: 12px; padding: 18px 20px; color: #0F172A; text-align: center;">
                                <span style="font-size: 11px; text-transform: uppercase; font-weight: 800; letter-spacing: 1.2px; color: #1E3A8A;">AUTHORIZED VISITOR ACCESS</span>
                                <div style="font-size: 26px; font-weight: 900; letter-spacing: 2px; font-family: 'SF Mono', Consolas, Monaco, monospace; margin: 6px 0; color: #0F172A;">
                                    $safePassNumber
                                </div>
                                <span style="font-size: 12px; font-weight: 600; color: #1E293B;">Please present this pass ID at security checkpoints</span>
                            </div>
                        </div>

                        <!-- Main Content -->
                        <div style="padding: 12px 26px 22px 26px; color: #0F172A;">
                            <p style="font-size: 14px; color: #0F172A; margin-top: 10px;">Dear <strong>$safeFullName</strong>,</p>
                            <p style="font-size: 13px; color: #1E293B; line-height: 1.5; margin: 0 0 16px 0;">
                                Your visitor pass for <strong style="color: #0F172A;">$safeBranchName</strong> is active. Please keep this digital receipt accessible on your phone during your visit.
                            </p>

                            <table style="width: 100%; border-collapse: collapse; margin-bottom: 20px;">
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700; width: 38%; border-bottom: 1px solid #E2E8F0;">Registration Date:</td>
                                    <td style="padding: 8px 0; font-weight: 700; color: #0F172A; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$regDateStr</td>
                                </tr>
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Registration Time:</td>
                                    <td style="padding: 8px 0; font-weight: 800; color: #0F2942; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$regTimeStr</td>
                                </tr>
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Visitor Name:</td>
                                    <td style="padding: 8px 0; font-weight: 800; color: #0F172A; font-size: 14px; border-bottom: 1px solid #E2E8F0;">$safeFullName</td>
                                </tr>
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Company:</td>
                                    <td style="padding: 8px 0; font-weight: 700; color: #0F172A; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$safeCompanyName</td>
                                </tr>
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Department:</td>
                                    <td style="padding: 8px 0; font-weight: 800; color: #0F2942; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$safeDepartment</td>
                                </tr>
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700; border-bottom: 1px solid #E2E8F0;">Host / Meeting:</td>
                                    <td style="padding: 8px 0; font-weight: 700; color: #0F172A; font-size: 13px; border-bottom: 1px solid #E2E8F0;">$safeHostName</td>
                                </tr>
                                <tr>
                                    <td style="padding: 8px 0; color: #334155; font-size: 13px; font-weight: 700;">Facility Location:</td>
                                    <td style="padding: 8px 0; font-weight: 600; color: #0F172A; font-size: 13px;">$safeBranchLocation</td>
                                </tr>
                            </table>

                            <!-- QHSE Safety Rules Card -->
                            <div style="background-color: #FFFBEB; border: 1.5px solid #F59E0B; border-radius: 12px; padding: 16px 18px; margin-bottom: 16px;">
                                <h3 style="margin: 0 0 8px 0; color: #451A03; font-size: 14px; font-weight: 800;">MANDATORY QHSE SAFETY GUIDELINES</h3>
                                <p style="margin: 0 0 10px 0; font-size: 12.5px; color: #1C1917; line-height: 1.55; white-space: pre-line;">$safeSafetyGuidelines</p>
                                <ul style="margin: 0; padding-left: 18px; font-size: 12.5px; color: #1C1917; line-height: 1.6;">
                                    <li><b style="color: #451A03;">Wear PPE:</b> Safety footwear, high-visibility vest &amp; eye protection required in workshop zones.</li>
                                    <li><b style="color: #451A03;">Badge Display:</b> Keep your badge visible at all times on company premises.</li>
                                    <li><b style="color: #451A03;">Stay Accompanied:</b> Do not enter unauthorized or restricted production areas unescorted.</li>
                                    <li><b style="color: #451A03;">No Filming:</b> Photography and recording are strictly prohibited on site.</li>
                                </ul>
                            </div>

                            <!-- Emergency Helpline Box -->
                            <div style="background-color: #ECFDF5; border: 1.5px solid #6EE7B7; border-radius: 12px; padding: 14px 18px;">
                                <table style="width: 100%; border-collapse: collapse;">
                                    <tr>
                                        <td style="vertical-align: middle;">
                                            <h4 style="margin: 0 0 4px 0; color: #064E3B; font-size: 13px; font-weight: 800;">EMERGENCY &amp; SAFETY HELPLINE</h4>
                                            ${if (branch.safetyContactName.isNotBlank()) "<p style=\"margin: 0 0 4px 0; font-size: 12.5px; font-weight: 700; color: #0F172A;\">Safety Officer: " + safeSafetyContact + "</p>" else ""}
                                            <p style="margin: 0; font-size: 12.5px; color: #064E3B;">In event of fire alarm, proceed calmly to <b>Assembly Point 1</b>.</p>
                                        </td>
                                        <td style="text-align: right; vertical-align: middle; padding-left: 10px;">
                                            <a href="tel:$safeSafetyHelplineHref" style="display: inline-block; background-color: #D1FAE5; border: 1.5px solid #065F46; color: #064E3B; padding: 8px 14px; border-radius: 8px; text-decoration: none; font-size: 12.5px; font-weight: 800; white-space: nowrap;">
                                                $safeSafetyHelpline
                                            </a>
                                        </td>
                                    </tr>
                                </table>
                            </div>
                        </div>

                        <!-- Footer -->
                        <div style="padding: 14px 26px; font-size: 11.5px; color: #334155; font-weight: 600; text-align: center; border-top: 1px solid #E2E8F0; background-color: #F8FAFC;">
                            Issued by SAIT Group QHSE &bull; Security &amp; Facility Operations Management
                        </div>
                    </div>
                </body>
                </html>
            """.trimIndent()

            if (currentSmtp.enabled && currentSmtp.host.isNotBlank()) {
                viewModelScope.launch(Dispatchers.IO) {
                    val visitorSmtpRes = SmtpMailer.sendEmail(
                        config = currentSmtp,
                        recipients = listOf(cleanVisitorEmail),
                        subject = visitorSubject,
                        bodyText = visitorBody,
                        bodyHtml = visitorHtml
                    )
                    if (visitorSmtpRes.isSuccess) {
                        addNotification(
                            AppNotification(
                                title = "Pass & Safety Briefing Sent",
                                message = "Official pass ${visitor.passNumber} & safety briefing emailed via SMTP to $cleanVisitorEmail.",
                                type = NotificationType.EMAIL_SENT,
                                passNumber = visitor.passNumber
                            )
                        )
                    } else {
                        val err = visitorSmtpRes.exceptionOrNull()?.message ?: "SMTP connection error"
                        addNotification(
                            AppNotification(
                                title = "Visitor Pass SMTP Error",
                                message = "Failed to email pass to $cleanVisitorEmail ($err). Opening email app fallback.",
                                type = NotificationType.EMAIL_FAILED,
                                passNumber = visitor.passNumber
                            )
                        )
                        if (triggerIntentFallbackIfNoSmtp) {
                            _eventFlow.emit(
                                UiEvent.SendEmailNotification(
                                    recipients = listOf(cleanVisitorEmail),
                                    subject = visitorSubject,
                                    body = visitorBody
                                )
                            )
                        }
                    }
                }
            } else if (triggerIntentFallbackIfNoSmtp) {
                viewModelScope.launch {
                    _eventFlow.emit(
                        UiEvent.SendEmailNotification(
                            recipients = listOf(cleanVisitorEmail),
                            subject = visitorSubject,
                            body = visitorBody
                        )
                    )
                }
                addNotification(
                    AppNotification(
                        title = "Pass & Briefing Ready to Send",
                        message = "Prepared official pass & safety briefing for $cleanVisitorEmail. Configure SMTP in Admin for automatic background delivery.",
                        type = NotificationType.EMAIL_SENT,
                        passNumber = visitor.passNumber
                    )
                )
            }

            if (currentSmtp.firebaseTriggerEnabled) {
                viewModelScope.launch {
                    appwriteService.recordEmailNotification(
                        visitorPassNumber = visitor.passNumber,
                        branchName = branch.name,
                        department = "VISITOR_PASS_RECEIPT",
                        recipients = listOf(cleanVisitorEmail),
                        subject = visitorSubject,
                        body = visitorBody,
                        htmlBody = visitorHtml
                    )
                }
            }
        }

        // 2. Dispatch Department Alert via Outgoing SMTP Mail Server if enabled
        if (currentSmtp.enabled && currentSmtp.host.isNotBlank() && recipients.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                val smtpRes = SmtpMailer.sendEmail(
                    config = currentSmtp,
                    recipients = recipients,
                    subject = subject,
                    bodyText = emailBody,
                    bodyHtml = emailHtml
                )
                if (smtpRes.isSuccess) {
                    addNotification(
                        AppNotification(
                            title = "Department SMTP Alert Sent",
                            message = "Automated alert sent to ${recipients.size} recipient(s) (${visitor.department}).",
                            type = NotificationType.EMAIL_SENT,
                            passNumber = visitor.passNumber
                        )
                    )
                } else {
                    val err = smtpRes.exceptionOrNull()?.message ?: "SMTP delivery error"
                    addNotification(
                        AppNotification(
                            title = "Department SMTP Error",
                            message = "$err",
                            type = NotificationType.EMAIL_FAILED,
                            passNumber = visitor.passNumber
                        )
                    )
                    if (triggerIntentFallbackIfNoSmtp && cleanVisitorEmail.isBlank()) {
                        _eventFlow.emit(
                            UiEvent.SendEmailNotification(
                                recipients = recipients,
                                subject = subject,
                                body = emailBody
                            )
                        )
                    }
                }
            }
        } else if (recipients.isNotEmpty() && triggerIntentFallbackIfNoSmtp && cleanVisitorEmail.isBlank()) {
            viewModelScope.launch {
                _eventFlow.emit(
                    UiEvent.SendEmailNotification(
                        recipients = recipients,
                        subject = subject,
                        body = emailBody
                    )
                )
            }
        }

        // 3. Log Department Alert in Appwrite 'email_logs' table
        if (currentSmtp.firebaseTriggerEnabled && recipients.isNotEmpty()) {
            viewModelScope.launch {
                appwriteService.recordEmailNotification(
                    visitorPassNumber = visitor.passNumber,
                    branchName = branch.name,
                    department = visitor.department,
                    recipients = recipients,
                    subject = subject,
                    body = emailBody,
                    htmlBody = emailHtml
                )
            }
        }

        // 4. Record Visitor Check-In Notification
        addNotification(
            AppNotification(
                title = "Visitor Checked In",
                message = "${visitor.fullName} (${visitor.companyName}) registered for ${visitor.department}. Pass: ${visitor.passNumber}",
                type = NotificationType.VISITOR_CHECK_IN,
                passNumber = visitor.passNumber
            )
        )
    }

    fun showPass(visitor: VisitorEntity) {
        _activeVisitorPass.value = visitor

        if (_userRole.value == UserRole.VISITOR_KIOSK && _autoResetSeconds.value > 0) {
            countdownJob?.cancel()
            countdownJob = viewModelScope.launch {
                val total = _autoResetSeconds.value
                for (i in total downTo 1) {
                    _passCountdownSeconds.value = i
                    delay(1000)
                }
                dismissPass()
            }
        }
    }

    fun dismissPass() {
        countdownJob?.cancel()
        _activeVisitorPass.value = null
        _passCountdownSeconds.value = 0
    }

    fun prefillForRepeatVisitor(visitor: VisitorEntity) {
        _formState.value = RegistrationFormState(
            fullName = visitor.fullName,
            countryCode = _activeBranch.value.countryCode.ifBlank { "+971" },
            mobileNumber = visitor.mobileNumber,
            email = visitor.email,
            companyName = visitor.companyName,
            visitType = visitor.visitType,
            department = visitor.department,
            personToMeet = visitor.personToMeet
        )
    }

    fun checkOutVisitor(id: Long) {
        if (!requireAppwriteAuth()) return
        viewModelScope.launch {
            val target = allVisitorsList.value.find { it.id == id }
            val updated = repository.checkOutVisitor(id)
            if (!updated) {
                _eventFlow.emit(UiEvent.ShowSnackbar("Sign in with Google or Appwrite account to save or edit data."))
                return@launch
            }
            _eventFlow.emit(UiEvent.ShowSnackbar("Visitor marked as checked out."))
            val active = _activeVisitorPass.value
            if (active != null && active.id == id) {
                _activeVisitorPass.value = active.copy(status = "CHECKED_OUT")
            }
            addNotification(
                AppNotification(
                    title = "Visitor Checked Out",
                    message = "${target?.fullName ?: "Visitor"} (${target?.passNumber ?: "#$id"}) completed visit and checked out.",
                    type = NotificationType.VISITOR_CHECK_OUT,
                    passNumber = target?.passNumber
                )
            )
        }
    }

    // Theme Management - Strictly Local to this Device (not synced across terminals)
    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        kioskPrefs.themeMode = mode
    }

    fun toggleTheme() {
        val nextMode = when (_themeMode.value) {
            KioskPreferences.THEME_LIGHT -> KioskPreferences.THEME_DARK
            KioskPreferences.THEME_DARK -> KioskPreferences.THEME_LIGHT
            else -> KioskPreferences.THEME_DARK
        }
        setThemeMode(nextMode)
    }

    // Liquid Glass Background Palette Style Management - Local to this Device
    fun setLiquidPaletteStyle(style: String = KioskPreferences.PALETTE_OCEANIC) {
        _liquidPaletteStyle.value = KioskPreferences.PALETTE_OCEANIC
        kioskPrefs.liquidPaletteStyle = KioskPreferences.PALETTE_OCEANIC
    }

    fun toggleLiquidPaletteStyle() {
        setLiquidPaletteStyle(KioskPreferences.PALETTE_OCEANIC)
    }

    // SMTP Configuration Management - Encrypts with IT Sync Passphrase before cloud sync
    fun updateSmtpConfig(config: SmtpConfig, syncPassphrase: String? = null) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val cleanedPassphrase = syncPassphrase?.trim().orEmpty()
        if (cleanedPassphrase.isNotBlank()) {
            kioskPrefs.smtpSyncPassphrase = cleanedPassphrase
            _hasSmtpSyncPassphrase.value = true
        }
        _smtpConfig.value = config
        kioskPrefs.saveSmtpConfig(config)
        _isRemoteSmtpLocked.value = false

        val activePassphrase = kioskPrefs.smtpSyncPassphrase
        val isSignedIn = _currentUser.value != null
        if (isSignedIn) {
            syncAllSettingsToCloud()
        }
        viewModelScope.launch {
            val status = when {
                isSignedIn && activePassphrase.isNotBlank() && config.enabled && config.host.isNotBlank() ->
                    "SMTP active (${config.host}:${config.port}) — encrypted & synced to cloud (AES-256-GCM)."
                isSignedIn && activePassphrase.isNotBlank() ->
                    "Outgoing mail server settings encrypted & synced to cloud."
                isSignedIn && config.enabled && config.host.isNotBlank() ->
                    "SMTP active locally. Enter a Sync Passphrase to sync encrypted credentials to other tablets."
                else ->
                    "Outgoing mail server settings saved locally."
            }
            _eventFlow.emit(UiEvent.ShowSnackbar(status))
        }
    }

    fun unlockSyncedSmtp(passphrase: String) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val cleaned = passphrase.trim()
        val blob = pendingEncryptedSmtpBlob
        if (cleaned.isBlank() || blob.isNullOrBlank()) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Please enter the IT Sync Passphrase."))
            }
            return
        }
        viewModelScope.launch {
            val decrypted = kotlinx.coroutines.withContext(Dispatchers.Default) {
                com.example.util.CloudSmtpCipher.decryptSmtpConfig(blob, cleaned)
            }
            if (decrypted != null) {
                kioskPrefs.smtpSyncPassphrase = cleaned
                _hasSmtpSyncPassphrase.value = true
                _smtpConfig.value = decrypted
                kioskPrefs.saveSmtpConfig(decrypted)
                _isRemoteSmtpLocked.value = false
                _eventFlow.emit(UiEvent.ShowSnackbar("Encrypted cloud SMTP settings unlocked on this tablet."))
            } else {
                _eventFlow.emit(UiEvent.ShowSnackbar("Incorrect Sync Passphrase. Could not decrypt cloud SMTP settings."))
            }
        }
    }

    suspend fun testSmtpConnection(targetRecipient: String): Result<String> {
        return SmtpMailer.testConnection(_smtpConfig.value, targetRecipient)
    }

    fun resetPassSequenceCounter() {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val branch = _activeBranch.value
        val (prefix, city) = repository.resolvePrefixAndCity(branch)
        val yy = java.text.SimpleDateFormat("yy", java.util.Locale.US).format(java.util.Date())
        kioskPrefs.resetPassSequence(prefix, city, yy, 1)
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar("Pass sequence counter reset for $prefix-$city-$yy (starts from 0001)."))
        }
    }

    // Notification Center Management
    fun openNotificationCenter() {
        _showNotificationCenter.value = true
    }

    fun closeNotificationCenter() {
        _showNotificationCenter.value = false
    }

    fun markAllNotificationsRead() {
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
    }

    fun clearNotifications() {
        _notifications.value = emptyList()
    }

    fun addNotification(notification: AppNotification) {
        _notifications.value = listOf(notification) + _notifications.value.take(49)
    }

    fun retrySync(visitor: VisitorEntity) {
        viewModelScope.launch {
            val success = repository.retrySync(visitor)
            if (success) {
                _eventFlow.emit(UiEvent.ShowSnackbar("Synced to Appwrite TablesDB!"))
            } else {
                _eventFlow.emit(UiEvent.ShowSnackbar("Sign in to your Appwrite account in Admin Dashboard to sync."))
            }
        }
    }

    fun syncAllPending(silent: Boolean = false) {
        viewModelScope.launch {
            _isSyncingAll.value = true
            val count = repository.syncAllPending()
            _isSyncingAll.value = false
            if (!silent) {
                if (count > 0) {
                    _eventFlow.emit(UiEvent.ShowSnackbar("Synced $count record(s) to Appwrite TablesDB!"))
                } else if (!appwriteService.isAuthenticated) {
                    _eventFlow.emit(UiEvent.ShowSnackbar("Sign in to your Appwrite account in Admin Dashboard to sync."))
                } else {
                    _eventFlow.emit(UiEvent.ShowSnackbar("All records are up to date in Appwrite TablesDB."))
                }
            }
        }
    }

    fun getCsvData(): String {
        return repository.exportToCsv(allVisitorsList.value)
    }

    fun setTouchlessKioskMode(enabled: Boolean) {
        if (!requireAppwriteAuth()) return
        _isTouchlessKioskMode.value = enabled
        kioskPrefs.touchlessKioskMode = enabled
        rotateTouchlessSession(_activeBranch.value, publishToCloud = true)
    }

    fun toggleTouchlessKioskMode() {
        setTouchlessKioskMode(!_isTouchlessKioskMode.value)
    }

    fun refreshTouchlessSession() {
        rotateTouchlessSession(_activeBranch.value, publishToCloud = true)
    }

    fun updateTouchlessGithubUrl(url: String) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        val candidate = url.trim().ifBlank { KioskPreferences.DEFAULT_GITHUB_PAGES_URL }
        val parsed = Uri.parse(candidate)
        val isSafeHttps = parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
        if (!isSafeHttps) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowSnackbar("Invalid portal URL: Only secure HTTPS (https://) web addresses are permitted."))
            }
            return
        }
        _touchlessGithubUrl.value = candidate
        kioskPrefs.touchlessGithubPageUrl = candidate
        publishLiveQrSessionToCloud()
        val host = parsed.host?.trim().orEmpty()
        viewModelScope.launch {
            val hint = if (host.isNotBlank()) {
                "Portal URL saved. Ensure \"$host\" is added as a Web Platform in Appwrite Console."
            } else {
                "Touchless Portal HTTPS URL updated."
            }
            _eventFlow.emit(UiEvent.ShowSnackbar(hint))
        }
    }

    fun showNotificationSnackbar(msg: String) {
        viewModelScope.launch {
            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
        }
    }

    private val processedRemotePassNumbers = mutableSetOf<String>()

    private fun handleIncomingRemoteVisitor(remote: VisitorEntity) {
        val branch = _activeBranch.value
        val (prefix, city) = repository.resolvePrefixAndCity(branch)
        val canonicalCode = "$prefix-$city"

        val isForCurrentBranch = remote.branchName.equals(branch.name, ignoreCase = true) ||
                (remote.branchCode.isNotBlank() && (
                    remote.branchCode.equals(branch.shortCode, ignoreCase = true) ||
                    remote.branchCode.equals(canonicalCode, ignoreCase = true) ||
                    remote.branchCode.contains(branch.shortCode, ignoreCase = true) ||
                    branch.shortCode.contains(remote.branchCode, ignoreCase = true)
                )) || remote.branchCode.isBlank()

        val timeDiff = Math.abs(System.currentTimeMillis() - remote.timestamp)
        val isFresh = timeDiff < 180_000L // 3 minutes window for live check-ins

        if (isFresh && isForCurrentBranch && remote.status == "CHECKED_IN") {
            // Keep local sequence counter synchronized with valid sequential pass numbers
            val seqNum = remote.passNumber.takeLast(4).toIntOrNull() ?: 0
            if (seqNum in 1..999) {
                val yy = java.text.SimpleDateFormat("yy", java.util.Locale.US).format(java.util.Date())
                kioskPrefs.setSequenceCounter(prefix, city, yy, seqNum)
            }

            viewModelScope.launch(Dispatchers.Main) {
                // Instantly pop up the official visitor pass on screen for Kiosk or Touchless mode
                if (_userRole.value == UserRole.VISITOR_KIOSK || _isTouchlessKioskMode.value) {
                    showPass(remote)
                    _eventFlow.emit(UiEvent.ShowSnackbar("✨ Touchless Check-in Verified: Welcome, ${remote.fullName}! (Pass: ${remote.passNumber})"))
                } else {
                    _eventFlow.emit(UiEvent.ShowSnackbar("🔔 Mobile Check-In: ${remote.fullName} (${remote.companyName}) registered (Pass: ${remote.passNumber})."))
                }
            }

            // Automatically email official Visitor Pass & Mandatory Safety Briefing to the visitor and notify department
            dispatchRegistrationEmails(remote, branch, triggerIntentFallbackIfNoSmtp = true)
        }
    }

    fun simulateMobileTouchlessRegistration(
        fullName: String,
        mobileNumber: String,
        companyName: String,
        visitType: String = "Walk-In",
        department: String,
        purpose: String,
        personToMeet: String,
        email: String
    ) {
        if (!requireAppwriteAuth()) return
        viewModelScope.launch {
            val branch = _activeBranch.value
            val qrVisitType = if (visitType.contains("(QR)", ignoreCase = true)) {
                visitType.trim()
            } else {
                "${visitType.trim()} (QR)"
            }
            val result = repository.registerVisitor(
                fullName = fullName,
                mobileNumber = mobileNumber,
                companyName = companyName,
                visitType = qrVisitType,
                department = department,
                purpose = purpose,
                customPurpose = "",
                personToMeet = personToMeet,
                email = email,
                branch = branch
            )

            result.onSuccess { visitor ->
                val sig = buildVisitorSignature(visitor)
                processedRemotePassNumbers.add(visitor.passNumber)
                processedRemotePassNumbers.add(sig)
                kioskPrefs.markRemoteVisitorProcessed(visitor.passNumber, sig)
                showPass(visitor)
                refreshTouchlessSession()
                dispatchRegistrationEmails(visitor, branch, triggerIntentFallbackIfNoSmtp = true)
                _eventFlow.emit(UiEvent.ShowSnackbar("✨ Touchless Check-in Verified: Welcome, ${visitor.fullName}!"))
            }.onFailure {
                _eventFlow.emit(UiEvent.ShowSnackbar("Failed to register mobile visitor."))
            }
        }
    }

    fun deleteVisitor(id: Long) {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        viewModelScope.launch {
            val synced = repository.deleteVisitor(id)
            val msg = if (synced) {
                "Visitor log removed from local database and Appwrite Cloud."
            } else {
                "Sign in with Google or Appwrite account to delete visitor logs."
            }
            _eventFlow.emit(UiEvent.ShowSnackbar(msg))
        }
    }

    fun clearAllRecords() {
        if (!requireAdminRole() || !requireAppwriteAuth()) return
        viewModelScope.launch {
            val clearRes = repository.clearAllVisitors()
            clearRes.onSuccess { deletedCloudCount ->
                processedRemotePassNumbers.clear()
                resetPassSequenceCounter()
                appwriteService.triggerImmediateSync()
                _eventFlow.emit(
                    UiEvent.ShowSnackbar(
                        "Cleared $deletedCloudCount visitor log(s) from Appwrite Database and device. Pass sequence reset to 0001."
                    )
                )
            }.onFailure { err ->
                _eventFlow.emit(
                    UiEvent.ShowSnackbar(
                        "Could not clear Appwrite Database logs: ${err.message ?: "Check Delete permission on 'visitors'."}"
                    )
                )
            }
        }
    }

}

class VisitorViewModelFactory(
    private val repository: VisitorRepository,
    private val kioskPrefs: KioskPreferences,
    private val appwriteService: AppwriteService
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return VisitorViewModel(repository, kioskPrefs, appwriteService) as T
    }
}
