package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.LocalTextStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.ui.components.CompanyBrandLogoBadge
import com.example.ui.components.SafetyInfoDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.input.VisualTransformation
import com.example.data.KioskPreferences
import com.example.data.SmtpConfig
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppwriteService
import com.example.data.Branch
import com.example.data.BranchRegistry
import com.example.data.CountryDialOption
import com.example.ui.VisitorViewModel
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.liquidAppearAnimation
import com.example.ui.theme.liquidButtonGlass
import com.example.ui.theme.liquidFilterChipColors
import com.example.ui.theme.liquidInnerGlass
import com.example.ui.theme.liquidPressEffect
import com.example.ui.theme.liquidSwitchColors
import com.example.ui.theme.liquidTextFieldColors
import com.example.util.GoogleDriveExportHelper
import com.example.util.KioskLockHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    viewModel: VisitorViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val syncedCount by viewModel.syncedCount.collectAsState()
    val unsyncedCount by viewModel.unsyncedCount.collectAsState()
    val isSyncing by viewModel.isSyncingAll.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val activeBranch by viewModel.activeBranch.collectAsState()
    val branches by viewModel.branches.collectAsState()
    val visitPurposes by viewModel.visitPurposes.collectAsState()
    val departmentEmails by viewModel.departmentEmails.collectAsState()
    val autoResetSec by viewModel.autoResetSeconds.collectAsState()
    val screenTimeoutMin by viewModel.screenTimeoutMinutes.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val liquidPaletteStyle by viewModel.liquidPaletteStyle.collectAsState()
    val smtpConfig by viewModel.smtpConfig.collectAsState()
    val hasSmtpSyncPassphrase by viewModel.hasSmtpSyncPassphrase.collectAsState()
    val isRemoteSmtpLocked by viewModel.isRemoteSmtpLocked.collectAsState()
    val adminPin by viewModel.adminPin.collectAsState()
    val receptionistPin by viewModel.receptionistPin.collectAsState()
    val isKioskLauncherEnabled by viewModel.isKioskLauncherEnabled.collectAsState()
    val disableNotificationPanel by viewModel.disableNotificationPanel.collectAsState()
    val isCloudConnected = currentUser != null
    val appwriteEndpoint by viewModel.appwriteEndpoint.collectAsState()
    val appwriteProjectId by viewModel.appwriteProjectId.collectAsState()
    val isOAuthInProgress by viewModel.isOAuthInProgress.collectAsState()
    val oAuthStatusMessage by viewModel.oAuthStatusMessage.collectAsState()
    val isGoogleProviderDisabledError by viewModel.isGoogleProviderDisabledError.collectAsState()
    val isAuthResolved by viewModel.isAuthResolved.collectAsState()
    val hasAccountSession = currentUser != null
    val isUsingDefaultAdminPin = adminPin == KioskPreferences.DEFAULT_ADMIN_PIN
    val isUsingDefaultReceptionistPin = receptionistPin == KioskPreferences.DEFAULT_RECEPTIONIST_PIN

    var isVerifyingSessionGuard by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVerifyingSessionGuard = true
        viewModel.verifySessionGuard()
        isVerifyingSessionGuard = false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isDefaultHomeLauncher by remember { mutableStateOf(KioskLockHelper.isDefaultLauncher(context)) }
    var isLauncherAliasActive by remember { mutableStateOf(KioskLockHelper.isLauncherAliasEnabled(context)) }
    var isScreenPinningActive by remember { mutableStateOf(KioskLockHelper.isLockTaskActive(context)) }
    var isLaunchingGoogleOAuth by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isLaunchingGoogleOAuth = false
                val aliasActive = KioskLockHelper.isLauncherAliasEnabled(context)
                isLauncherAliasActive = aliasActive
                isDefaultHomeLauncher = KioskLockHelper.isDefaultLauncher(context)
                isScreenPinningActive = KioskLockHelper.isLockTaskActive(context)
                if (viewModel.isKioskLauncherEnabled.value != aliasActive) {
                    viewModel.setKioskLauncherEnabled(aliasActive, emitFeedback = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var smtpEnabled by remember(smtpConfig) { mutableStateOf(smtpConfig.enabled) }
    var smtpHost by remember(smtpConfig) { mutableStateOf(smtpConfig.host) }
    var smtpPort by remember(smtpConfig) { mutableStateOf(smtpConfig.port.toString()) }
    var smtpEncryption by remember(smtpConfig) { mutableStateOf(smtpConfig.encryption) }
    var smtpUsername by remember(smtpConfig) { mutableStateOf(smtpConfig.username) }
    var smtpPassword by remember(smtpConfig) { mutableStateOf("") }
    var smtpSenderEmail by remember(smtpConfig) { mutableStateOf(smtpConfig.senderEmail) }
    var smtpSenderName by remember(smtpConfig) { mutableStateOf(smtpConfig.senderName) }
    var smtpFirebaseEnabled by remember(smtpConfig) { mutableStateOf(smtpConfig.firebaseTriggerEnabled) }
    var smtpSyncPassphraseInput by remember { mutableStateOf("") }
    var unlockSmtpPassphraseInput by remember { mutableStateOf("") }

    var showSmtpPassword by remember { mutableStateOf(false) }
    var testRecipientEmail by remember { mutableStateOf("") }
    var isTestingSmtp by remember { mutableStateOf(false) }
    var smtpTestResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showPinChangeDialog by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var showReceptionistPinDialog by remember { mutableStateOf(false) }
    var newReceptionistPinInput by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var isProvisioningAppwrite by remember { mutableStateOf(false) }
    var appwriteStatusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showAppwriteAccountForm by remember { mutableStateOf(false) }
    var isAppwriteRegisterMode by remember { mutableStateOf(false) }
    var appwriteAccountName by remember { mutableStateOf("") }
    var appwriteEmail by remember { mutableStateOf("") }
    var appwritePassword by remember { mutableStateOf("") }
    var showAppwritePassword by remember { mutableStateOf(false) }
    var showAppwriteServerConfig by remember { mutableStateOf(false) }
    var showGoogleSetupGuide by remember { mutableStateOf(false) }
    var appwriteEndpointInput by remember(appwriteEndpoint) { mutableStateOf(appwriteEndpoint) }
    var appwriteProjectIdInput by remember(appwriteProjectId) { mutableStateOf(appwriteProjectId) }
    var isSavingAppwriteConfig by remember { mutableStateOf(false) }

    LaunchedEffect(isGoogleProviderDisabledError) {
        if (isGoogleProviderDisabledError) {
            showGoogleSetupGuide = true
            showAppwriteAccountForm = true
        }
    }

    fun copySetupValue(label: String, value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        appwriteStatusMessage = true to "$label copied to clipboard."
    }

    tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findComponentActivity()
        else -> null
    }

    // Dialog states for dynamic branch, department, and purpose of visit management
    var showAddPurposeDialog by remember { mutableStateOf(false) }
    var newPurposeNameInput by remember { mutableStateOf("") }
    var showAddBranchDialog by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }
    var newBranchShortCode by remember { mutableStateOf("") }
    var newBranchCity by remember { mutableStateOf("") }
    var newBranchSubtitle by remember { mutableStateOf("") }
    var newBranchCountryCode by remember { mutableStateOf("+971") }
    var newBranchFacilityLocation by remember { mutableStateOf("") }

    var editingBranchDetails by remember { mutableStateOf<Branch?>(null) }
    var editBranchName by remember { mutableStateOf("") }
    var editBranchShortCode by remember { mutableStateOf("") }
    var editBranchCity by remember { mutableStateOf("") }
    var editBranchSubtitle by remember { mutableStateOf("") }
    var editBranchCountryCode by remember { mutableStateOf("+971") }
    var editBranchFacilityLocation by remember { mutableStateOf("") }

    var branchToDelete by remember { mutableStateOf<Branch?>(null) }
    var branchToAddDept by remember { mutableStateOf<Branch?>(null) }
    var newDeptNameInput by remember { mutableStateOf("") }
    var selectedEmailBranchId by remember { mutableStateOf(activeBranch.id) }

    // Helper to persist Photo Picker image URIs to internal storage (preserving PNG/WEBP transparency)
    fun persistPickedImageUri(uri: android.net.Uri, prefix: String): String {
        return try {
            val mimeType = context.contentResolver.getType(uri) ?: ""
            val ext = when {
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            val outFile = java.io.File(context.filesDir, "${prefix}_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            outFile.absolutePath
        } catch (e: Exception) {
            uri.toString()
        }
    }

    // Logo & Safety Information management state
    var selectedBranchForLogo by remember { mutableStateOf<Branch?>(null) }
    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        selectedBranchForLogo?.let { b ->
            if (uri != null) {
                val persistedPath = persistPickedImageUri(uri, "logo_${b.id}")
                viewModel.updateBranchLogo(b.id, persistedPath)
            }
        }
        selectedBranchForLogo = null
    }

    var editingSafetyBranch by remember { mutableStateOf<Branch?>(null) }
    var safetyGuidelinesInput by remember { mutableStateOf("") }
    var safetyHelplineInput by remember { mutableStateOf("") }
    var safetyContactNameInput by remember { mutableStateOf("") }
    var safetyFacilityLocationInput by remember { mutableStateOf("") }
    var safetyExitDrawingUri by remember { mutableStateOf<String?>(null) }
    var previewSafetyBranch by remember { mutableStateOf<Branch?>(null) }
    val exitPlanPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val branchId = editingSafetyBranch?.id ?: "branch"
            safetyExitDrawingUri = persistPickedImageUri(uri, "exit_plan_$branchId")
        }
    }

    // Email edit dialog state
    var emailEditBranchDept by remember { mutableStateOf<Pair<Branch, String>?>(null) }
    var emailEditInput by remember { mutableStateOf("") }

    fun signOutAppwrite() {
        GoogleDriveExportHelper.clearCachedExports(context)
        viewModel.signOutAndClearLocalSession()
        viewModel.clearOAuthStatusMessage()
        appwriteStatusMessage = null
    }

    @Composable
    fun renderAppwriteAuthCard() {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_appwrite_cloud"),
            cornerRadius = 22.dp,
            elevated = !hasAccountSession
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .liquidInnerGlass(
                                    shape = RoundedCornerShape(10.dp),
                                    cornerRadius = 10.dp,
                                    accentColor = if (isCloudConnected) StatusSuccess else MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = if (isCloudConnected) StatusSuccess else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = "Appwrite Cloud TablesDB",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${appwriteEndpoint.removePrefix("https://")} • $appwriteProjectId",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val statusLabel = if (hasAccountSession) "Signed In" else "Sign In Required"
                    val statusTint = if (isCloudConnected) StatusSuccess else StatusWarning

                    Row(
                        modifier = Modifier
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                accentColor = statusTint
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusTint,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (hasAccountSession) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                accentColor = StatusSuccess
                            )
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = currentUser?.displayName ?: "Appwrite Admin",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentUser?.email ?: "",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        TextButton(
                            onClick = { signOutAppwrite() },
                            modifier = Modifier
                                .liquidPressEffect()
                                .testTag("btn_appwrite_signout")
                        ) {
                            Icon(imageVector = Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sign Out", fontSize = 11.5.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            isProvisioningAppwrite = true
                            appwriteStatusMessage = null
                            viewModel.testAndInitAppwrite { res ->
                                isProvisioningAppwrite = false
                                appwriteStatusMessage = if (res.isSuccess) {
                                    true to (res.getOrNull() ?: "Appwrite cloud sync verified.")
                                } else {
                                    false to (res.exceptionOrNull()?.message ?: "Appwrite connection failed.")
                                }
                            }
                        },
                        enabled = !isProvisioningAppwrite,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .liquidPressEffect(enabled = !isProvisioningAppwrite)
                            .testTag("btn_test_appwrite")
                    ) {
                        if (isProvisioningAppwrite) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifying Appwrite Sync...", fontSize = 12.sp)
                        } else {
                            Icon(imageVector = Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verify Cloud TablesDB Sync", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StatusWarning.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                            .border(1.dp, StatusWarning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Sign-in required",
                            tint = StatusWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Appwrite sign-in required to save, edit, or delete visitor logs, branches, and kiosk settings.",
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val googleBusy = isLaunchingGoogleOAuth || isOAuthInProgress
                    Button(
                        onClick = {
                            appwriteStatusMessage = null
                            val hostActivity = context.findComponentActivity()
                            if (hostActivity != null) {
                                viewModel.signInWithGoogleOAuth2Token(hostActivity)
                            } else {
                                appwriteStatusMessage = false to "Unable to locate host Activity for Google Sign-In."
                            }
                        },
                        enabled = !googleBusy && !isSigningIn,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            disabledContainerColor = Color.Transparent,
                            disabledContentColor = Color.White.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .liquidButtonGlass(
                                cornerRadius = 14.dp,
                                enabled = !googleBusy && !isSigningIn
                            )
                            .testTag("btn_appwrite_google_signin")
                    ) {
                        if (googleBusy) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Signing in with Google...",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_google_oauth),
                                contentDescription = "Google logo",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sign in with Google",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showGoogleSetupGuide = !showGoogleSetupGuide }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = if (isGoogleProviderDisabledError) StatusError else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isGoogleProviderDisabledError) {
                                    "Fix Error 412 (project_provider_disabled)"
                                } else {
                                    "Appwrite Google OAuth2 Console Setup"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isGoogleProviderDisabledError) StatusError else MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Toggle Google OAuth setup instructions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showGoogleSetupGuide || isGoogleProviderDisabledError) {
                        val redirectUri = AppwriteService.buildGoogleOAuthCallbackRedirectUri(
                            appwriteEndpoint,
                            appwriteProjectId
                        ).orEmpty()
                        val callbackScheme = "appwrite-callback-$appwriteProjectId"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 6.dp)
                                .background(StatusWarning.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .border(1.dp, StatusWarning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Enable Google in Appwrite Console (Project $appwriteProjectId)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "1. Open Appwrite Console → Auth → Settings → OAuth2 Providers → Google.\n" +
                                    "2. Toggle Google ON and paste your Google OAuth Web Client ID & Client Secret.\n" +
                                    "3. In Google Cloud Console → Credentials → Authorized redirect URIs, add the URI below.\n" +
                                    "4. Under Appwrite Overview → Platforms, register Android app ${context.packageName}.",
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (redirectUri.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                        .clickable { copySetupValue("Redirect URI", redirectUri) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Authorized Redirect URI (Tap to Copy)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(redirectUri, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy redirect URI", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .clickable { copySetupValue("Callback Scheme", callbackScheme) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Android Callback Scheme", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text("$callbackScheme • ${context.packageName}", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy callback scheme", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { showAppwriteAccountForm = !showAppwriteAccountForm },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_toggle_appwrite_account")
                    ) {
                        Icon(imageVector = Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showAppwriteAccountForm) "Hide Email / Password Login" else "Sign In / Create Email Account",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    AnimatedVisibility(visible = showAppwriteAccountForm) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sign in with your Appwrite email and password to sync visitors, branches, and QR check-ins.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !isAppwriteRegisterMode,
                                    onClick = { isAppwriteRegisterMode = false },
                                    label = { Text("Sign In", fontSize = 11.sp) },
                                    colors = liquidFilterChipColors()
                                )
                                FilterChip(
                                    selected = isAppwriteRegisterMode,
                                    onClick = { isAppwriteRegisterMode = true },
                                    label = { Text("Create Account", fontSize = 11.sp) },
                                    colors = liquidFilterChipColors()
                                )
                            }

                            if (isAppwriteRegisterMode) {
                                OutlinedTextField(
                                    value = appwriteAccountName,
                                    onValueChange = { appwriteAccountName = it },
                                    label = { Text("Admin Display Name", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = liquidTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth().testTag("input_appwrite_name")
                                )
                            }

                            OutlinedTextField(
                                value = appwriteEmail,
                                onValueChange = { appwriteEmail = it },
                                label = { Text("Appwrite Account Email", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = liquidTextFieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("input_appwrite_email")
                            )

                            OutlinedTextField(
                                value = appwritePassword,
                                onValueChange = { appwritePassword = it },
                                label = { Text("Password (min 8 chars)", fontSize = 12.sp) },
                                visualTransformation = if (showAppwritePassword) {
                                    androidx.compose.ui.text.input.VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showAppwritePassword = !showAppwritePassword }) {
                                        Icon(
                                            imageVector = if (showAppwritePassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showAppwritePassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = liquidTextFieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("input_appwrite_password")
                            )

                            Button(
                                onClick = {
                                    if (appwriteEmail.isBlank() || appwritePassword.length < 8) return@Button
                                    isSigningIn = true
                                    appwriteStatusMessage = null
                                    if (isAppwriteRegisterMode) {
                                        viewModel.registerAppwriteAccount(appwriteAccountName, appwriteEmail, appwritePassword) { res ->
                                            isSigningIn = false
                                            if (res.isSuccess) {
                                                appwritePassword = ""
                                                showAppwriteAccountForm = false
                                                appwriteStatusMessage = true to "Signed in and synced with Appwrite."
                                            } else {
                                                appwriteStatusMessage = false to (res.exceptionOrNull()?.message ?: "Account creation failed.")
                                            }
                                        }
                                    } else {
                                        viewModel.signInWithAppwriteEmail(appwriteEmail, appwritePassword) { res ->
                                            isSigningIn = false
                                            if (res.isSuccess) {
                                                appwritePassword = ""
                                                showAppwriteAccountForm = false
                                                appwriteStatusMessage = true to "Signed in and synced with Appwrite."
                                            } else {
                                                appwriteStatusMessage = false to (res.exceptionOrNull()?.message ?: "Sign-in failed.")
                                            }
                                        }
                                    }
                                },
                                enabled = !isSigningIn && appwriteEmail.isNotBlank() && appwritePassword.length >= 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .liquidButtonGlass(cornerRadius = 12.dp, enabled = !isSigningIn && appwriteEmail.isNotBlank() && appwritePassword.length >= 8)
                                    .testTag("btn_appwrite_signin"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Transparent,
                                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                                )
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Authenticating...", color = Color.White, fontSize = 12.sp)
                                } else {
                                    Icon(imageVector = Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isAppwriteRegisterMode) "Create Appwrite Account" else "Sign In to Appwrite",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                (appwriteStatusMessage ?: oAuthStatusMessage)?.let { (ok, msg) ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (ok) StatusSuccess else StatusError
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = { showAppwriteServerConfig = !showAppwriteServerConfig },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_toggle_appwrite_server")
                ) {
                    Icon(imageVector = Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showAppwriteServerConfig) "Hide Server Endpoint & Project ID" else "Advanced: Custom Endpoint / Project ID (Optional)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                AnimatedVisibility(visible = showAppwriteServerConfig) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Appwrite Endpoint & Project ID",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Override only if hosting on a custom Appwrite Cloud region or self-hosted server.",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = appwriteEndpointInput,
                            onValueChange = { appwriteEndpointInput = it },
                            label = { Text("Appwrite Endpoint (HTTPS)", fontSize = 11.5.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = liquidTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_appwrite_endpoint")
                        )

                        OutlinedTextField(
                            value = appwriteProjectIdInput,
                            onValueChange = { appwriteProjectIdInput = it },
                            label = { Text("Appwrite Project ID", fontSize = 11.5.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = liquidTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_appwrite_project_id")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    isSavingAppwriteConfig = true
                                    appwriteStatusMessage = null
                                    viewModel.saveInAppAppwriteConfig(
                                        endpointInput = appwriteEndpointInput,
                                        projectIdInput = appwriteProjectIdInput
                                    ) { res ->
                                        isSavingAppwriteConfig = false
                                        appwriteStatusMessage = if (res.isSuccess) {
                                            showAppwriteServerConfig = false
                                            true to (res.getOrNull() ?: "Appwrite configuration updated.")
                                        } else {
                                            false to (res.exceptionOrNull()?.message ?: "Appwrite connection failed.")
                                        }
                                    }
                                },
                                enabled = !isSavingAppwriteConfig && appwriteProjectIdInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Transparent,
                                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .liquidButtonGlass(
                                        cornerRadius = 10.dp,
                                        enabled = !isSavingAppwriteConfig && appwriteProjectIdInput.isNotBlank()
                                    )
                                    .testTag("btn_save_appwrite_config")
                            ) {
                                if (isSavingAppwriteConfig) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Applying...", color = Color.White, fontSize = 11.5.sp)
                                } else {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Server Config", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }

                            if (appwriteEndpoint != BuildConfig.APPWRITE_ENDPOINT || appwriteProjectId != BuildConfig.APPWRITE_PROJECT_ID) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearInAppAppwriteConfig()
                                        appwriteStatusMessage = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .testTag("btn_reset_appwrite_config")
                                ) {
                                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reset Default", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                accentColor = StatusSuccess
                            )
                            .padding(10.dp)
                    ) {
                        Text("In Appwrite Cloud", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$syncedCount Records", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = StatusSuccess, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                accentColor = if (unsyncedCount > 0) StatusWarning else MaterialTheme.colorScheme.secondary
                            )
                            .padding(10.dp)
                    ) {
                        Text("Pending Sync", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "$unsyncedCount Records",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (unsyncedCount > 0) StatusWarning else MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.syncAllPending() },
                    enabled = !isSyncing && isCloudConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                        .heightIn(min = 42.dp)
                        .liquidButtonGlass(cornerRadius = 12.dp, enabled = !isSyncing && isCloudConnected)
                        .testTag("btn_sync_appwrite"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    )
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Syncing with Appwrite...", fontSize = 12.sp, color = Color.White)
                    } else {
                        Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync Pending to Appwrite", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .testTag("admin_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "appwrite_auth_card_top") {
            if (isVerifyingSessionGuard && !isAuthResolved) {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Verifying Appwrite session...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                renderAppwriteAuthCard()
            }
        }

        // Top Banner with Role Mode Switchers (iOS 26 Liquid Glass)
        item(key = "top_banner_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidAppearAnimation(delayMillis = 0),
                cornerRadius = 24.dp,
                elevated = true
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            CompanyBrandLogoBadge(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(32.dp),
                                logoUri = activeBranch.logoUri,
                                branchName = activeBranch.name,
                                testTag = "company_logo_admin"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SAIT Group Admin Portal",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    lineHeight = 17.sp
                                )
                                Text(
                                    text = "Terminal Role & Multi-Branch Control",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    lineHeight = 13.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .border(0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Admin Mode",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.enterReceptionistMode() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .liquidPressEffect()
                                .testTag("btn_switch_to_receptionist")
                        ) {
                            Icon(imageVector = Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Receptionist Mode",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = { viewModel.enterKioskMode() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .liquidButtonGlass(cornerRadius = 10.dp)
                                .testTag("btn_switch_to_kiosk")
                        ) {
                            Icon(imageVector = Icons.Default.Store, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Launch Kiosk",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (hasAccountSession) {
        // Kiosk Device Lockdown: Home Launcher & Notification Panel Access Control
        item(key = "kiosk_lockdown_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidAppearAnimation(delayMillis = 25)
                    .testTag("card_kiosk_lockdown"),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        accentColor = MaterialTheme.colorScheme.primary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhonelinkLock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Kiosk Launcher & Panel Lock",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Restrict device to SAIT Pass+ in Kiosk Mode",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Live Status Badges
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val launcherBadgeColor = when {
                            isDefaultHomeLauncher -> StatusSuccess
                            isLauncherAliasActive -> StatusWarning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val launcherBadgeText = when {
                            isDefaultHomeLauncher -> "DEFAULT LAUNCHER"
                            isLauncherAliasActive -> "LAUNCHER READY (SELECT IN HOME)"
                            else -> "STANDARD APP MODE"
                        }
                        Box(
                            modifier = Modifier
                                .background(launcherBadgeColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(0.8.dp, launcherBadgeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("badge_kiosk_launcher_status")
                        ) {
                            Text(
                                text = launcherBadgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = launcherBadgeColor
                            )
                        }

                        val panelBadgeColor = if (disableNotificationPanel) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        val panelBadgeText = if (disableNotificationPanel) {
                            if (isScreenPinningActive) "NOTIFICATION PANEL LOCKED" else "PANEL LOCK ARMED FOR KIOSK"
                        } else {
                            "NOTIFICATION PANEL ENABLED"
                        }
                        Box(
                            modifier = Modifier
                                .background(panelBadgeColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(0.8.dp, panelBadgeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("badge_notification_panel_status")
                        ) {
                            Text(
                                text = panelBadgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = panelBadgeColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Toggle 1: Set / Unset App as Device Home Launcher
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                selected = isKioskLauncherEnabled || isDefaultHomeLauncher
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = null,
                                    tint = if (isKioskLauncherEnabled || isDefaultHomeLauncher) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Set App as Kiosk Launcher",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isDefaultHomeLauncher) {
                                            "Active as device Home screen. Turn off to revert to system launcher."
                                        } else {
                                            "Enable Home launcher capability so pressing Home stays inside SAIT Pass+."
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 14.5.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isKioskLauncherEnabled || isLauncherAliasActive,
                                onCheckedChange = { enable ->
                                    val updated = KioskLockHelper.setLauncherEnabled(context, enable)
                                    if (updated) {
                                        isLauncherAliasActive = enable
                                        isDefaultHomeLauncher = KioskLockHelper.isDefaultLauncher(context)
                                        viewModel.setKioskLauncherEnabled(enable)
                                        if (enable) {
                                            KioskLockHelper.openHomeAppChooser(context)
                                        }
                                    }
                                },
                                enabled = hasAccountSession,
                                colors = liquidSwitchColors(),
                                modifier = Modifier.testTag("switch_kiosk_launcher")
                            )
                        }

                        if (isKioskLauncherEnabled || isLauncherAliasActive) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { KioskLockHelper.openHomeAppChooser(context) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .liquidPressEffect()
                                    .testTag("btn_choose_home_app")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDefaultHomeLauncher) "Change Default Home App" else "Select SAIT Pass+ as Home App",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Toggle 2: Disable Notification Panel Access in Kiosk Mode
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                selected = disableNotificationPanel
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = if (disableNotificationPanel) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Disable Notification Panel Access",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Hides status & navigation bars and activates Android Screen Pinning in Kiosk Mode so visitors cannot pull down notifications or switch apps. Unlocks automatically in Admin Mode.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 14.5.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = disableNotificationPanel,
                                onCheckedChange = { disabled ->
                                    viewModel.setDisableNotificationPanel(disabled)
                                },
                                enabled = hasAccountSession,
                                colors = liquidSwitchColors(),
                                modifier = Modifier.testTag("switch_disable_notification_panel")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Action Buttons: Pinning Settings + Lock & Launch Kiosk
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { KioskLockHelper.openSecuritySettings(context) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .liquidPressEffect()
                                .testTag("btn_open_pinning_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Pinning Settings",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.enterKioskMode()
                                viewModel.setTab(0)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .liquidButtonGlass(cornerRadius = 10.dp)
                                .testTag("btn_lock_and_launch_kiosk")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Lock & Launch Kiosk",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Active Branch Selection Card
        item(key = "active_branch_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidAppearAnimation(delayMillis = 35),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        accentColor = MaterialTheme.colorScheme.primary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Business,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Active Device Branch",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Current: ${activeBranch.name} (${activeBranch.countryCode})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        branches.forEach { branch ->
                            val isSelected = branch.id == activeBranch.id || branch.name == activeBranch.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidPressEffect(enabled = hasAccountSession)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        selected = isSelected
                                    )
                                    .clickable(enabled = hasAccountSession) { viewModel.setBranch(branch) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("branch_item_${branch.shortCode}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = branch.name,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Code: ${branch.shortCode} • Dial: ${branch.countryCode} • ${branch.defaultDepartments.size} Depts",
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                Box(
                                    modifier = Modifier
                                        .liquidInnerGlass(
                                            shape = RoundedCornerShape(6.dp),
                                            cornerRadius = 6.dp,
                                            selected = isSelected,
                                            accentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.5.dp)
                                ) {
                                    Text(
                                        text = branch.city,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Display Theme Card
        item(key = "theme_settings_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidAppearAnimation(delayMillis = 60)
                    .testTag("card_theme_settings"),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .liquidInnerGlass(
                                    shape = RoundedCornerShape(10.dp),
                                    cornerRadius = 10.dp,
                                    accentColor = MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = "Appearance & Theme",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Liquid Glass 2.0 Light & Dark Mode Palette",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val themeOptions = listOf(
                        Triple(KioskPreferences.THEME_LIGHT, "Light Theme (Crystal Sky Glass)", Icons.Default.LightMode),
                        Triple(KioskPreferences.THEME_DARK, "Dark Theme (Midnight Sapphire Glass)", Icons.Default.DarkMode),
                        Triple(KioskPreferences.THEME_SYSTEM, "System Default", Icons.Default.BrightnessAuto)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        themeOptions.forEach { (mode, label, icon) ->
                            val isSelected = themeMode == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidPressEffect(enabled = true)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        selected = isSelected
                                    )
                                    .clickable { viewModel.setThemeMode(mode) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("theme_option_$mode"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Icon(
                                    imageVector = if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Refined Liquid Glass Optics Display
                    Text(
                        text = "Liquid Glass Optics & Refraction",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pristine sapphire & ice-cyan lens pipeline with harmonic fluid ambient wave motion and specular caustics.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 15.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidPressEffect(enabled = true)
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                selected = true
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("palette_option_oceanic"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Oceanic Liquid Glass (Sapphire & Cyan Lens)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Harmonic fluid caustics • Zero chromatic distortion",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Signed-in Appwrite Auth Card is displayed at top of Dashboard

        // Branch & Department Management Header Card (Flattened for Smooth LazyColumn Scrolling)
        item(key = "branch_mgmt_header") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        accentColor = MaterialTheme.colorScheme.primary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Business,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Branches, Logos & Safety Info",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    lineHeight = 17.sp
                                )
                                Text(
                                    text = if (hasAccountSession) "Synced to Appwrite TablesDB • Unlocked" else "Locked — Sign in to Appwrite above to add or edit branches",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (hasAccountSession) StatusSuccess else StatusWarning,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                newBranchName = ""
                                newBranchShortCode = ""
                                newBranchCity = ""
                                newBranchSubtitle = ""
                                newBranchCountryCode = "+971"
                                newBranchFacilityLocation = ""
                                showAddBranchDialog = true
                            },
                            enabled = hasAccountSession,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                disabledContainerColor = Color.Transparent,
                                disabledContentColor = Color.White.copy(alpha = 0.7f)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .liquidButtonGlass(cornerRadius = 10.dp, enabled = hasAccountSession)
                                .testTag("btn_add_branch")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Branch", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Individual Branch Cards as Separate LazyColumn Items for Smooth 60fps Scrolling
        items(
            items = branches,
            key = { branch -> "branch_card_${branch.id}" }
        ) { branch ->
            LiquidGlassCard(
                cornerRadius = 18.dp,
                elevated = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = branch.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                lineHeight = 17.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
                                        .border(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                ) {
                                    Text(
                                        text = branch.shortCode,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
                                        .border(0.6.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                ) {
                                    Text(
                                        text = branch.countryCode,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "${branch.city} • ${branch.subtitle}",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Edit Branch Details button
                            OutlinedButton(
                                onClick = {
                                    editingBranchDetails = branch
                                    editBranchName = branch.name
                                    editBranchShortCode = branch.shortCode
                                    editBranchCity = branch.city
                                    editBranchSubtitle = branch.subtitle
                                    editBranchCountryCode = branch.countryCode
                                    editBranchFacilityLocation = branch.displayFacilityLocation
                                },
                                enabled = hasAccountSession,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .liquidPressEffect(enabled = hasAccountSession)
                                    .testTag("btn_edit_branch_${branch.shortCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Branch Details",
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Edit", fontSize = 10.5.sp, maxLines = 1)
                            }

                            // Delete Branch button (if more than 1)
                            if (branches.size > 1) {
                                IconButton(
                                    onClick = { branchToDelete = branch },
                                    enabled = hasAccountSession,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .liquidPressEffect(enabled = hasAccountSession)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Branch",
                                        tint = if (hasAccountSession) StatusError else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Facility: ${branch.displayFacilityLocation}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        lineHeight = 14.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Departments (${branch.defaultDepartments.size}):", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        branch.defaultDepartments.forEach { dept ->
                            Row(
                                modifier = Modifier
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(8.dp),
                                        cornerRadius = 8.dp
                                    )
                                    .padding(start = 7.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dept,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (branch.defaultDepartments.size > 1) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    IconButton(
                                        onClick = { viewModel.removeDepartment(branch.id, dept) },
                                        enabled = hasAccountSession,
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove department",
                                            modifier = Modifier.size(11.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Add department button chip
                        Row(
                            modifier = Modifier
                                .liquidPressEffect(enabled = hasAccountSession)
                                .liquidInnerGlass(
                                    shape = RoundedCornerShape(8.dp),
                                    cornerRadius = 8.dp,
                                    accentColor = MaterialTheme.colorScheme.primary
                                )
                                .clickable(enabled = hasAccountSession) {
                                    branchToAddDept = branch
                                    newDeptNameInput = ""
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "+ Dept",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(6.dp))

                    // Company Logo Management (Always Solid White Background)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                            CompanyBrandLogoBadge(
                                modifier = Modifier.size(32.dp),
                                logoUri = branch.logoUri,
                                branchName = branch.name,
                                cornerRadius = 7.dp,
                                horizontalPadding = 3.dp,
                                verticalPadding = 2.dp,
                                testTag = "branch_item_logo_${branch.id}"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text("Company Logo", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                Text(
                                    text = if (branch.logoUri != null) "Custom Logo Active" else "Preferred: PNG / WEBP / JPG",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            OutlinedButton(
                                onClick = {
                                    selectedBranchForLogo = branch
                                    logoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = hasAccountSession,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .liquidPressEffect(enabled = hasAccountSession)
                                    .testTag("btn_upload_logo_${branch.shortCode}")
                            ) {
                                Icon(imageVector = Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(if (branch.logoUri != null) "Change" else "Upload Logo", fontSize = 10.5.sp, maxLines = 1)
                            }

                            if (branch.logoUri != null) {
                                OutlinedButton(
                                    onClick = { viewModel.updateBranchLogo(branch.id, null) },
                                    enabled = hasAccountSession,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
                                    modifier = Modifier
                                        .heightIn(min = 30.dp)
                                        .liquidPressEffect(enabled = hasAccountSession)
                                        .testTag("btn_remove_logo_${branch.shortCode}")
                                ) {
                                    Text("Remove", fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Safety Information & Emergency Exit Evacuation Plan
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.HealthAndSafety,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Safety & Emergency Info",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = buildString {
                                    append("Helpline: ")
                                    append(branch.safetyHelpline.ifBlank { "999 / Reception Security" })
                                    if (branch.safetyContactName.isNotBlank()) {
                                        append(" • ${branch.safetyContactName}")
                                    }
                                },
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    previewSafetyBranch = branch
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .liquidPressEffect()
                                    .testTag("btn_preview_safety_${branch.shortCode}")
                            ) {
                                Text("Preview", fontSize = 10.5.sp, maxLines = 1)
                            }

                            Button(
                                onClick = {
                                    editingSafetyBranch = branch
                                    safetyGuidelinesInput = branch.safetyGuidelines
                                    safetyHelplineInput = branch.safetyHelpline
                                    safetyContactNameInput = branch.safetyContactName
                                    safetyFacilityLocationInput = branch.displayFacilityLocation
                                    safetyExitDrawingUri = branch.emergencyExitDrawingUri
                                },
                                enabled = hasAccountSession,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Transparent,
                                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .liquidButtonGlass(cornerRadius = 8.dp, enabled = hasAccountSession)
                                    .testTag("btn_edit_safety_${branch.shortCode}")
                            ) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Edit Safety", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Purpose of Visit Options Management Card
        item(key = "visit_purposes_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_visit_purposes"),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        accentColor = MaterialTheme.colorScheme.secondary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Purpose of Visit Options",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Registration Form Purpose Selector (${visitPurposes.size} Active)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                newPurposeNameInput = ""
                                showAddPurposeDialog = true
                            },
                            enabled = hasAccountSession,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                disabledContainerColor = Color.Transparent,
                                disabledContentColor = Color.White.copy(alpha = 0.7f)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .liquidButtonGlass(cornerRadius = 10.dp, enabled = hasAccountSession)
                                .testTag("btn_add_visit_purpose")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Purpose", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        visitPurposes.forEach { purpose ->
                            Row(
                                modifier = Modifier
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        accentColor = MaterialTheme.colorScheme.secondary
                                    )
                                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = purpose,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (visitPurposes.size > 1) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { viewModel.removeVisitPurpose(purpose) },
                                        enabled = hasAccountSession,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .testTag("btn_remove_purpose_${purpose.replace(" ", "_")}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove $purpose",
                                            modifier = Modifier.size(13.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        // Quick "+ Purpose" chip
                        Row(
                            modifier = Modifier
                                .liquidPressEffect(enabled = hasAccountSession)
                                .liquidInnerGlass(
                                    shape = RoundedCornerShape(10.dp),
                                    cornerRadius = 10.dp,
                                    accentColor = MaterialTheme.colorScheme.primary
                                )
                                .clickable(enabled = hasAccountSession) {
                                    newPurposeNameInput = ""
                                    showAddPurposeDialog = true
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("chip_add_visit_purpose"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+ Add Option",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Automated Department Email Notification Groups Card
        item(key = "email_alerts_card") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        tint = MaterialTheme.colorScheme.primary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Automated Email Alerts",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Per Department & Company Recipients",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Selected Branch Tabs / Filter (State hoisted to top of AdminDashboardScreen)
                    val currentSelectedBranch = branches.find { it.id == selectedEmailBranchId } ?: branches.first()

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        branches.forEach { branch ->
                            val isSelected = branch.id == currentSelectedBranch.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedEmailBranchId = branch.id },
                                label = { Text(branch.shortCode, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(8.dp),
                                colors = liquidFilterChipColors()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Department Email Directory for: ${currentSelectedBranch.name}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        currentSelectedBranch.defaultDepartments.forEach { dept ->
                            val configuredEmails = viewModel.getEmailsForDepartment(currentSelectedBranch, dept)
                            val key = "${currentSelectedBranch.id}::${dept}"
                            val customConfigured = departmentEmails[key]

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        tint = if (customConfigured != null) StatusSuccess else null
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = dept,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (customConfigured != null) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = StatusSuccess.copy(alpha = 0.15f)
                                                ) {
                                                    Text(
                                                        text = "Custom",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = StatusSuccess,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = configuredEmails.joinToString(", "),
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    OutlinedButton(
                                        onClick = {
                                            emailEditBranchDept = Pair(currentSelectedBranch, dept)
                                            emailEditInput = customConfigured ?: configuredEmails.joinToString(", ")
                                        },
                                        enabled = hasAccountSession,
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .liquidPressEffect(enabled = hasAccountSession)
                                    ) {
                                        Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Outgoing Mail Server (SMTP) & Automated Delivery Engine Card
        item(key = "smtp_settings_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_smtp_settings"),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidInnerGlass(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    tint = MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Outgoing Mail Server (SMTP)",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Automated Dispatch via SMTP & Appwrite",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Option A: Appwrite Cloud Email Log
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tint = if (smtpFirebaseEnabled) StatusSuccess else null
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Appwrite Cloud Email Log",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    lineHeight = 17.sp,
                                    maxLines = 2,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = StatusSuccess.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = "Appwrite 'email_logs'",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusSuccess,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Automatically logs pass & department email dispatches into Appwrite 'email_logs' table for audit & webhook automation.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Switch(
                                checked = smtpFirebaseEnabled,
                                onCheckedChange = {
                                    smtpFirebaseEnabled = it
                                    val updated = smtpConfig.copy(firebaseTriggerEnabled = it)
                                    viewModel.updateSmtpConfig(updated)
                                },
                                enabled = hasAccountSession,
                                colors = liquidSwitchColors(),
                                modifier = Modifier.testTag("switch_appwrite_email")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Option B: Outgoing Mail Server (SMTP) Custom Configuration
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tint = if (smtpEnabled) MaterialTheme.colorScheme.primary else null
                            )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Custom Outgoing Mail Server (SMTP)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Direct SMTP delivery using corporate exchange, Gmail, Office 365, or local relay.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Switch(
                                    checked = smtpEnabled,
                                    onCheckedChange = {
                                        smtpEnabled = it
                                        val updated = smtpConfig.copy(enabled = it)
                                        viewModel.updateSmtpConfig(updated)
                                    },
                                    enabled = hasAccountSession,
                                    colors = liquidSwitchColors(),
                                    modifier = Modifier.testTag("switch_smtp_enabled")
                                )
                            }

                            if (isRemoteSmtpLocked) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Encrypted cloud SMTP locked",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Encrypted Cloud SMTP Settings Found",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = "Enter your IT Sync Passphrase once to decrypt and activate the synced SMTP configuration on this tablet.",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = unlockSmtpPassphraseInput,
                                            onValueChange = { unlockSmtpPassphraseInput = it },
                                            label = { Text("IT Sync Passphrase", fontSize = 12.sp) },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = liquidTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("input_unlock_smtp_passphrase")
                                        )
                                        Button(
                                            onClick = {
                                                viewModel.unlockSyncedSmtp(unlockSmtpPassphraseInput)
                                                unlockSmtpPassphraseInput = ""
                                            },
                                            enabled = hasAccountSession && unlockSmtpPassphraseInput.isNotBlank(),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(42.dp)
                                                .testTag("btn_unlock_smtp")
                                        ) {
                                            Text("Unlock Synced SMTP", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = smtpEnabled) {
                                Column(
                                    modifier = Modifier.padding(top = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Quick Provider Presets
                                    Text(
                                        text = "Quick Setup Presets (One-Tap):",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        FilterChip(
                                            selected = smtpHost == "smtp.gmail.com",
                                            onClick = {
                                                smtpHost = "smtp.gmail.com"
                                                smtpPort = "587"
                                                smtpEncryption = "STARTTLS"
                                                if (smtpSenderName.isBlank()) smtpSenderName = "SAIT Group Visitor Alert"
                                            },
                                            label = { Text("Gmail", fontSize = 11.sp) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = liquidFilterChipColors()
                                        )
                                        FilterChip(
                                            selected = smtpHost == "smtp.office365.com",
                                            onClick = {
                                                smtpHost = "smtp.office365.com"
                                                smtpPort = "587"
                                                smtpEncryption = "STARTTLS"
                                                if (smtpSenderName.isBlank()) smtpSenderName = "SAIT Group Visitor Alert"
                                            },
                                            label = { Text("Office 365", fontSize = 11.sp) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = liquidFilterChipColors()
                                        )
                                        FilterChip(
                                            selected = smtpHost == "mail.saitgroup.com",
                                            onClick = {
                                                smtpHost = "mail.saitgroup.com"
                                                smtpPort = "587"
                                                smtpEncryption = "STARTTLS"
                                                if (smtpSenderName.isBlank()) smtpSenderName = "SAIT Group Visitor Alert"
                                            },
                                            label = { Text("Corporate SMTP", fontSize = 11.sp) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = liquidFilterChipColors()
                                        )
                                    }

                                    Text(
                                        text = if (smtpHost == "smtp.gmail.com") "Tip: For Gmail, use a 16-character 'App Password' generated at myaccount.google.com/apppasswords" else "Enter your mail credentials below and click 'Send Test' to verify.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    // Host & Port
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = smtpHost,
                                            onValueChange = { smtpHost = it },
                                            label = { Text("SMTP Host", fontSize = 12.sp) },
                                            placeholder = { Text("smtp.gmail.com", fontSize = 12.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = liquidTextFieldColors(),
                                            modifier = Modifier
                                                .weight(2.2f)
                                                .testTag("input_smtp_host")
                                        )

                                        OutlinedTextField(
                                            value = smtpPort,
                                            onValueChange = { smtpPort = it },
                                            label = { Text("Port", fontSize = 12.sp) },
                                            placeholder = { Text("587", fontSize = 12.sp) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = liquidTextFieldColors(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("input_smtp_port")
                                        )
                                    }

                                    // Encryption selection
                                    Column {
                                        Text(
                                            text = "Security / Encryption Type",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("STARTTLS" to "587", "SSL" to "465", "NONE" to "25").forEach { (enc, defaultPort) ->
                                                val isSelected = smtpEncryption.equals(enc, ignoreCase = true)
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = {
                                                        smtpEncryption = enc
                                                        if (smtpPort.isBlank() || smtpPort in listOf("587", "465", "25")) {
                                                            smtpPort = defaultPort
                                                        }
                                                    },
                                                    label = { Text(enc, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = liquidFilterChipColors(useSecondaryAccent = true)
                                                )
                                            }
                                        }
                                    }

                                    // Username / Email
                                    OutlinedTextField(
                                        value = smtpUsername,
                                        onValueChange = { smtpUsername = it },
                                        label = { Text("SMTP Username / Auth Email", fontSize = 12.sp) },
                                        placeholder = { Text("kiosk-alerts@saitgroup.com", fontSize = 12.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = liquidTextFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_smtp_username")
                                    )

                                    // Password (write-only for saved password so stored credentials cannot be revealed)
                                    OutlinedTextField(
                                        value = smtpPassword,
                                        onValueChange = { smtpPassword = it },
                                        label = { Text("SMTP Password / App Password", fontSize = 12.sp) },
                                        placeholder = {
                                            Text(
                                                text = if (smtpConfig.password.isNotBlank()) {
                                                    "Saved securely (leave blank to keep current)"
                                                } else {
                                                    "••••••••••••"
                                                },
                                                fontSize = 12.sp
                                            )
                                        },
                                        visualTransformation = if (showSmtpPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            if (smtpPassword.isNotEmpty()) {
                                                IconButton(onClick = { showSmtpPassword = !showSmtpPassword }) {
                                                    Icon(
                                                        imageVector = if (showSmtpPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                        contentDescription = if (showSmtpPassword) "Hide password" else "Show password",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = liquidTextFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_smtp_password")
                                    )

                                    // Sender Email & Name
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = smtpSenderEmail,
                                            onValueChange = { smtpSenderEmail = it },
                                            label = { Text("Sender Email Address", fontSize = 12.sp) },
                                            placeholder = { Text("no-reply@saitgroup.com", fontSize = 12.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = liquidTextFieldColors(),
                                            modifier = Modifier
                                                .weight(1.5f)
                                                .testTag("input_smtp_sender_email")
                                        )

                                        OutlinedTextField(
                                            value = smtpSenderName,
                                            onValueChange = { smtpSenderName = it },
                                            label = { Text("Display Name", fontSize = 12.sp) },
                                            placeholder = { Text("SAIT Visitor Pass", fontSize = 12.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = liquidTextFieldColors(),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .testTag("input_smtp_sender_name")
                                        )
                                    }

                                    // Zero-Knowledge Cloud Sync Passphrase
                                    OutlinedTextField(
                                        value = smtpSyncPassphraseInput,
                                        onValueChange = { smtpSyncPassphraseInput = it },
                                        label = { Text("IT Cloud Sync Passphrase (AES-256-GCM)", fontSize = 12.sp) },
                                        placeholder = {
                                            Text(
                                                text = if (hasSmtpSyncPassphrase) {
                                                    "Saved on this tablet (leave blank to keep)"
                                                } else {
                                                    "Set passphrase to encrypt cloud SMTP sync"
                                                },
                                                fontSize = 12.sp
                                            )
                                        },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = liquidTextFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_smtp_sync_passphrase")
                                    )
                                    Text(
                                        text = if (hasSmtpSyncPassphrase) {
                                            "Zero-knowledge cloud encryption is active — SMTP credentials are stored in Appwrite Cloud strictly as AES-256-GCM ciphertext."
                                        } else {
                                            "Set a passphrase so SMTP settings are encrypted before syncing to Appwrite Cloud (unreadable in Appwrite Console). Enter the same passphrase once on other branch tablets."
                                        },
                                        fontSize = 11.sp,
                                        color = if (hasSmtpSyncPassphrase) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    // Save Button
                                    Button(
                                        onClick = {
                                            val portNum = smtpPort.toIntOrNull() ?: 587
                                            val resolvedPassword = smtpPassword.ifEmpty { smtpConfig.password }
                                            val newConfig = SmtpConfig(
                                                enabled = smtpEnabled,
                                                host = smtpHost.trim(),
                                                port = portNum,
                                                encryption = smtpEncryption,
                                                username = smtpUsername.trim(),
                                                password = resolvedPassword,
                                                senderEmail = smtpSenderEmail.trim(),
                                                senderName = smtpSenderName.trim(),
                                                firebaseTriggerEnabled = smtpFirebaseEnabled
                                            )
                                            viewModel.updateSmtpConfig(newConfig, smtpSyncPassphraseInput)
                                            smtpPassword = ""
                                            smtpSyncPassphraseInput = ""
                                            showSmtpPassword = false
                                        },
                                        enabled = hasAccountSession,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.Transparent,
                                            contentColor = Color.White,
                                            disabledContainerColor = Color.Transparent,
                                            disabledContentColor = Color.White.copy(alpha = 0.6f)
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                            .liquidButtonGlass(
                                                shape = RoundedCornerShape(12.dp),
                                                cornerRadius = 12.dp,
                                                baseColor = MaterialTheme.colorScheme.primary,
                                                enabled = hasAccountSession
                                            )
                                            .testTag("btn_save_smtp_config")
                                    ) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save SMTP Mail Server Settings", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    // Test Connection Section
                                    Text(
                                        text = "Verify Outgoing Server Connection",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = testRecipientEmail,
                                            onValueChange = { testRecipientEmail = it },
                                            textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                            label = { Text("Test Recipient Email", fontSize = 12.sp) },
                                            placeholder = { Text("admin@saitgroup.com", fontSize = 12.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = liquidTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("input_test_recipient_email")
                                        )

                                        Button(
                                            onClick = {
                                                if (testRecipientEmail.isBlank()) return@Button
                                                isTestingSmtp = true
                                                smtpTestResult = null
                                                coroutineScope.launch {
                                                    val portNum = smtpPort.toIntOrNull() ?: 587
                                                    val resolvedPassword = smtpPassword.ifEmpty { smtpConfig.password }
                                                    val tempConfig = SmtpConfig(
                                                        enabled = true,
                                                        host = smtpHost.trim(),
                                                        port = portNum,
                                                        encryption = smtpEncryption,
                                                        username = smtpUsername.trim(),
                                                        password = resolvedPassword,
                                                        senderEmail = smtpSenderEmail.trim(),
                                                        senderName = smtpSenderName.trim(),
                                                        firebaseTriggerEnabled = smtpFirebaseEnabled
                                                    )
                                                    viewModel.updateSmtpConfig(tempConfig, smtpSyncPassphraseInput)
                                                    smtpPassword = ""
                                                    smtpSyncPassphraseInput = ""
                                                    showSmtpPassword = false

                                                    val res = viewModel.testSmtpConnection(testRecipientEmail.trim())
                                                    isTestingSmtp = false
                                                    smtpTestResult = if (res.isSuccess) {
                                                        Pair(true, res.getOrNull() ?: "Test email delivered successfully!")
                                                    } else {
                                                        Pair(false, res.exceptionOrNull()?.message ?: "SMTP connection failed")
                                                    }
                                                }
                                            },
                                            enabled = hasAccountSession && !isTestingSmtp && testRecipientEmail.isNotBlank(),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.Transparent,
                                                contentColor = Color.White,
                                                disabledContainerColor = Color.Transparent,
                                                disabledContentColor = Color.White.copy(alpha = 0.6f)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(42.dp)
                                                .liquidButtonGlass(
                                                    shape = RoundedCornerShape(10.dp),
                                                    cornerRadius = 10.dp,
                                                    baseColor = MaterialTheme.colorScheme.secondary,
                                                    enabled = hasAccountSession && !isTestingSmtp && testRecipientEmail.isNotBlank()
                                                )
                                                .testTag("btn_test_smtp_connection")
                                        ) {
                                            if (isTestingSmtp) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                            } else {
                                                Icon(imageVector = Icons.Default.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Send Test Email", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    // Test Result Banner
                                    smtpTestResult?.let { (success, message) ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidInnerGlass(
                                                    shape = RoundedCornerShape(10.dp),
                                                    cornerRadius = 10.dp,
                                                    tint = if (success) StatusSuccess else StatusError
                                                )
                                                .testTag("smtp_test_result_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (success) Icons.Default.CheckCircle else Icons.Default.Warning,
                                                    contentDescription = null,
                                                    tint = if (success) StatusSuccess else StatusError,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = message,
                                                    fontSize = 12.sp,
                                                    color = if (success) StatusSuccess else StatusError,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Google Drive Storage & Cloud Backup Card
        item(key = "google_drive_card") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .liquidInnerGlass(
                                    shape = RoundedCornerShape(10.dp),
                                    cornerRadius = 10.dp,
                                    tint = MaterialTheme.colorScheme.secondary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderShared,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Save Data to Google Drive",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val csvContent = viewModel.getCsvData()
                            GoogleDriveExportHelper.shareToGoogleDrive(context, csvContent)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .heightIn(min = 40.dp)
                            .liquidButtonGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                baseColor = MaterialTheme.colorScheme.secondary
                            )
                            .testTag("btn_save_to_google_drive"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(imageVector = Icons.Default.FolderShared, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save Logbook to Google Drive",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Touchless Kiosk & GitHub Pages Web Registration Configuration
        item(key = "touchless_kiosk_settings_card") {
            val isTouchlessMode by viewModel.isTouchlessKioskMode.collectAsState()
            val touchlessUrl by viewModel.touchlessQrUrl.collectAsState()
            val githubBaseUrl by viewModel.touchlessGithubUrl.collectAsState()
            var editingGithubUrl by remember(githubBaseUrl) { mutableStateOf(githubBaseUrl) }
            var showAdminWebPortalPreview by remember { mutableStateOf(false) }

            if (showAdminWebPortalPreview) {
                com.example.ui.components.MobileWebPortalPreviewDialog(
                    touchlessUrl = touchlessUrl,
                    onCopyHtml = {
                        try {
                            val html = context.assets.open("mobile_portal.html").bufferedReader().use { it.readText() }
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("index.html", html))
                            viewModel.showNotificationSnackbar("Updated docs/index.html copied! Paste into your GitHub repo or click 'Push to GitHub'.")
                        } catch (e: Exception) {
                            viewModel.showNotificationSnackbar("Could not copy HTML: ${e.message}")
                        }
                    },
                    onOpenExternal = {
                        val parsedUri = Uri.parse(touchlessUrl)
                        if (parsedUri.scheme.equals("https", ignoreCase = true) && !parsedUri.host.isNullOrBlank()) {
                            val intent = Intent(Intent.ACTION_VIEW, parsedUri)
                            context.startActivity(intent)
                        } else {
                            viewModel.showNotificationSnackbar("Blocked non-HTTPS portal URL.")
                        }
                    },
                    onDismiss = { showAdminWebPortalPreview = false }
                )
            }

            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .liquidInnerGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        tint = MaterialTheme.colorScheme.primary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sensors,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Touchless Mobile Check-In (QR)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Allow visitors to register from their smartphone",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Default Mode Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text("Start Kiosk in Touchless Mode", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isTouchlessMode,
                            onCheckedChange = { viewModel.setTouchlessKioskMode(it) },
                            enabled = hasAccountSession,
                            colors = liquidSwitchColors()
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Pass Sequence Counter Management
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text("Sequential Pass Numbering", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.resetPassSequenceCounter() },
                            enabled = hasAccountSession,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .liquidPressEffect(enabled = hasAccountSession)
                                .testTag("btn_reset_pass_sequence")
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset to 0001", fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // GitHub Pages URL Settings
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "GitHub Pages Hosted Web Portal URL",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        OutlinedTextField(
                            value = editingGithubUrl,
                            onValueChange = { editingGithubUrl = it },
                            enabled = hasAccountSession,
                            label = { Text("GitHub Pages URL") },
                            placeholder = { Text("https://<username>.github.io/<repo>/") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = liquidTextFieldColors(),
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.updateTouchlessGithubUrl(editingGithubUrl) },
                                enabled = hasAccountSession,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .liquidButtonGlass(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        baseColor = MaterialTheme.colorScheme.primary,
                                        enabled = hasAccountSession
                                    ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Transparent,
                                    disabledContentColor = Color.White.copy(alpha = 0.6f)
                                )
                            ) {
                                Text("Save URL", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    editingGithubUrl = KioskPreferences.DEFAULT_GITHUB_PAGES_URL
                                    viewModel.updateTouchlessGithubUrl(editingGithubUrl)
                                },
                                enabled = hasAccountSession,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .liquidPressEffect(enabled = hasAccountSession)
                            ) {
                                Text("Reset Default", fontSize = 11.5.sp, maxLines = 1)
                            }
                        }

                        FilledTonalButton(
                            onClick = { showAdminWebPortalPreview = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp)
                                .heightIn(min = 38.dp)
                                .liquidPressEffect()
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview Mobile Registration Web Portal", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Live QR Preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Live Dynamic QR Code Preview (${activeBranch.shortCode})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            com.example.util.QrCodeView(
                                content = touchlessUrl,
                                size = 150.dp,
                                centerLogoUri = activeBranch.logoUri,
                                centerLabel = activeBranch.shortCode
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = touchlessUrl,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Kiosk Configuration & Security Settings
        item(key = "kiosk_security_settings_card") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = false
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Kiosk Terminal & Security Settings",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isUsingDefaultAdminPin || isUsingDefaultReceptionistPin) {
                        val affected = when {
                            isUsingDefaultAdminPin && isUsingDefaultReceptionistPin -> "Admin and Receptionist PINs are"
                            isUsingDefaultAdminPin -> "Admin PIN is"
                            else -> "Receptionist PIN is"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    StatusWarning.copy(alpha = 0.14f),
                                    RoundedCornerShape(12.dp)
                                )
                                .border(
                                    1.dp,
                                    StatusWarning.copy(alpha = 0.55f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("default_pin_warning_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Default PIN security warning",
                                tint = StatusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Security Recommendation: Your default $affected still active. Change to a unique 4-6 digit PIN before deploying this kiosk.",
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Admin PIN Setting - Masked, no default password displayed!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text("Admin PIN", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("Security Status: Protected (••••)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = {
                                newPinInput = ""
                                showPinChangeDialog = true
                            },
                            enabled = hasAccountSession,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("btn_change_pin")
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Change PIN", fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Receptionist PIN Setting - Masked, no default password displayed!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text("Receptionist PIN", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("Security Status: Protected (••••)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = {
                                newReceptionistPinInput = ""
                                showReceptionistPinDialog = true
                            },
                            enabled = hasAccountSession,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("btn_change_receptionist_pin")
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Change PIN", fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Auto-Reset Timer for Kiosk
                    Column {
                        Text("Kiosk Auto-Reset Timer", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(5, 10, 15, 30).forEach { seconds ->
                                val selected = autoResetSec == seconds
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.updateAutoResetSeconds(seconds) },
                                    enabled = hasAccountSession,
                                    label = { Text("${seconds}s", fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = liquidFilterChipColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Screen & Display Timeout (All Devices)
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Screen & Display Timeout (All Devices)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                when (screenTimeoutMin) {
                                    KioskPreferences.TIMEOUT_ALWAYS_ON -> "Always On"
                                    KioskPreferences.TIMEOUT_SYSTEM -> "System"
                                    else -> "${screenTimeoutMin}m"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text("Defines device sleep / keep awake policy across all kiosk terminals and reception tablets.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                KioskPreferences.TIMEOUT_ALWAYS_ON to "Always On",
                                KioskPreferences.TIMEOUT_1_MIN to "1 min",
                                KioskPreferences.TIMEOUT_2_MIN to "2 min",
                                KioskPreferences.TIMEOUT_5_MIN to "5 min",
                                KioskPreferences.TIMEOUT_SYSTEM to "Default"
                            ).forEach { (timeout, label) ->
                                val selected = screenTimeoutMin == timeout
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.updateScreenTimeoutMinutes(timeout) },
                                    enabled = hasAccountSession,
                                    label = { Text(label, fontSize = 10.5.sp, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = liquidFilterChipColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Clear records
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        enabled = hasAccountSession,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .height(42.dp)
                            .liquidPressEffect(enabled = hasAccountSession)
                            .testTag("btn_clear_all_records"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Visitor Records")
                    }
                }
            }
        }
        } // end if (hasAccountSession) protected dashboard guard
    }

    // Change Admin PIN Dialog (Masked with PasswordVisualTransformation, 4 to 6 digits)
    if (showPinChangeDialog) {
        AlertDialog(
            onDismissRequest = { showPinChangeDialog = false },
            title = { Text("Change Admin PIN") },
            text = {
                Column {
                    Text("Enter a new 4 to 6-digit PIN for receptionist and admin mode access:")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) newPinInput = it },
                        label = { Text("4 to 6-digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPinInput.length in 4..6) {
                            viewModel.updateAdminPin(newPinInput)
                            showPinChangeDialog = false
                        }
                    },
                    enabled = newPinInput.length in 4..6
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinChangeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Change Receptionist PIN Dialog (Masked with PasswordVisualTransformation, 4 to 6 digits)
    if (showReceptionistPinDialog) {
        AlertDialog(
            onDismissRequest = { showReceptionistPinDialog = false },
            title = { Text("Change Receptionist PIN") },
            text = {
                Column {
                    Text("Enter a new 4 to 6-digit PIN for reception desk access (manual entry & visitor logbook only):")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newReceptionistPinInput,
                        onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) newReceptionistPinInput = it },
                        label = { Text("4 to 6-digit Receptionist PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newReceptionistPinInput.length in 4..6) {
                            viewModel.updateReceptionistPin(newReceptionistPinInput)
                            showReceptionistPinDialog = false
                        }
                    },
                    enabled = newReceptionistPinInput.length in 4..6
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReceptionistPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add Branch Dialog
    if (showAddBranchDialog) {
        AlertDialog(
            onDismissRequest = { showAddBranchDialog = false },
            title = { Text("Add New Branch / Company") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Define branch details, country from dropdown, and facility location:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it },
                        label = { Text("Company / Branch Name *") },
                        placeholder = { Text("e.g. SAIT Marine - Sharjah") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBranchShortCode,
                        onValueChange = { newBranchShortCode = it.uppercase() },
                        label = { Text("Short Code *") },
                        placeholder = { Text("SAIT-SHJ") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // All-Countries Dropdown List
                    BranchCountryDropdownField(
                        selectedDialCode = newBranchCountryCode,
                        onCountrySelected = { option ->
                            newBranchCountryCode = option.dialCode
                            if (newBranchCity.isBlank()) {
                                newBranchCity = option.countryName
                            }
                        },
                        testTag = "input_add_branch_country_code"
                    )

                    OutlinedTextField(
                        value = newBranchCity,
                        onValueChange = {
                            newBranchCity = it
                            newBranchCountryCode = BranchRegistry.inferCountryCode(it, newBranchName)
                        },
                        label = { Text("City / Country *") },
                        placeholder = { Text("e.g. Sharjah / Riyadh / Doha") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBranchSubtitle,
                        onValueChange = { newBranchSubtitle = it },
                        label = { Text("Subtitle / Facility Type") },
                        placeholder = { Text("e.g. Marine Engineering Yard") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBranchFacilityLocation,
                        onValueChange = { newBranchFacilityLocation = it },
                        label = { Text("Facility Location Text") },
                        placeholder = { Text("e.g. Sharjah • Marine Engineering Yard") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_add_branch_facility_location")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newBranchName.isNotBlank() && newBranchShortCode.isNotBlank() && newBranchCity.isNotBlank()) {
                            viewModel.addBranch(
                                name = newBranchName,
                                shortCode = newBranchShortCode,
                                city = newBranchCity,
                                subtitle = newBranchSubtitle,
                                initialDepartments = listOf("PROJECTS", "QHSE", "OPERATIONS", "MANAGEMENT", "FINANCE"),
                                countryCode = newBranchCountryCode.ifBlank { "+971" },
                                facilityLocation = newBranchFacilityLocation
                            )
                            showAddBranchDialog = false
                        }
                    },
                    enabled = newBranchName.isNotBlank() && newBranchShortCode.isNotBlank() && newBranchCity.isNotBlank()
                ) {
                    Text("Create Branch")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBranchDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Edit Branch Details Dialog
    editingBranchDetails?.let { branch ->
        AlertDialog(
            onDismissRequest = { editingBranchDetails = null },
            title = { Text("Edit Branch Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Update company name, pass serial prefix-city code, country from dropdown, city, and facility location:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editBranchName,
                        onValueChange = { editBranchName = it },
                        label = { Text("Company / Branch Name *") },
                        placeholder = { Text("e.g. Sait FZCO - Dubai") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_branch_name")
                    )
                    OutlinedTextField(
                        value = editBranchShortCode,
                        onValueChange = { editBranchShortCode = it.uppercase() },
                        label = { Text("Short Code *") },
                        placeholder = { Text("SAIT-DXB") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_branch_code")
                    )

                    // All-Countries Dropdown List
                    BranchCountryDropdownField(
                        selectedDialCode = editBranchCountryCode,
                        onCountrySelected = { option ->
                            editBranchCountryCode = option.dialCode
                        },
                        testTag = "input_edit_branch_country_code"
                    )

                    OutlinedTextField(
                        value = editBranchCity,
                        onValueChange = { editBranchCity = it },
                        label = { Text("Emirate / City *") },
                        placeholder = { Text("e.g. Dubai") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_branch_city")
                    )
                    OutlinedTextField(
                        value = editBranchSubtitle,
                        onValueChange = { editBranchSubtitle = it },
                        label = { Text("Subtitle / Facility Description") },
                        placeholder = { Text("e.g. Industrial Free Zone Facility") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_branch_subtitle")
                    )
                    OutlinedTextField(
                        value = editBranchFacilityLocation,
                        onValueChange = { editBranchFacilityLocation = it },
                        label = { Text("Facility Location Text") },
                        placeholder = { Text("e.g. Jebel Ali Free Zone, Plot S204, Dubai, UAE") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_branch_facility_location")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editBranchName.isNotBlank() && editBranchShortCode.isNotBlank() && editBranchCity.isNotBlank()) {
                            viewModel.updateBranchDetails(
                                branchId = branch.id,
                                name = editBranchName,
                                shortCode = editBranchShortCode,
                                city = editBranchCity,
                                subtitle = editBranchSubtitle,
                                countryCode = editBranchCountryCode.ifBlank { "+971" },
                                facilityLocation = editBranchFacilityLocation
                            )
                            editingBranchDetails = null
                        }
                    },
                    enabled = editBranchName.isNotBlank() && editBranchShortCode.isNotBlank() && editBranchCity.isNotBlank(),
                    modifier = Modifier.testTag("btn_save_branch_details")
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBranchDetails = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Branch Confirmation Dialog
    branchToDelete?.let { branch ->
        AlertDialog(
            onDismissRequest = { branchToDelete = null },
            icon = { Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = StatusError) },
            title = { Text("Remove Branch?") },
            text = {
                Text("Are you sure you want to remove '${branch.name}' (${branch.shortCode})? This will update cloud configuration for all group kiosks.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeBranch(branch.id)
                        branchToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { branchToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add Department Dialog
    branchToAddDept?.let { branch ->
        AlertDialog(
            onDismissRequest = { branchToAddDept = null },
            title = { Text("Add Department") },
            text = {
                Column {
                    Text("Add a new department to ${branch.name}:")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newDeptNameInput,
                        onValueChange = { newDeptNameInput = it.uppercase() },
                        label = { Text("Department Name") },
                        placeholder = { Text("e.g. IT, LEGAL, LOGISTICS") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newDeptNameInput.isNotBlank()) {
                            viewModel.addDepartment(branch.id, newDeptNameInput)
                            branchToAddDept = null
                        }
                    },
                    enabled = newDeptNameInput.isNotBlank()
                ) {
                    Text("Add Department")
                }
            },
            dismissButton = {
                TextButton(onClick = { branchToAddDept = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add Purpose of Visit Dialog
    if (showAddPurposeDialog) {
        AlertDialog(
            onDismissRequest = { showAddPurposeDialog = false },
            title = { Text("Add Purpose of Visit Option") },
            text = {
                Column {
                    Text(
                        text = "Enter a new Purpose of Visit option to appear on the Visitor Registration screen across all branches:",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPurposeNameInput,
                        onValueChange = { newPurposeNameInput = it },
                        label = { Text("Purpose of Visit *") },
                        placeholder = { Text("e.g. Audit, Training, Vendor Visit") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_new_visit_purpose")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPurposeNameInput.isNotBlank()) {
                            viewModel.addVisitPurpose(newPurposeNameInput)
                            showAddPurposeDialog = false
                        }
                    },
                    enabled = newPurposeNameInput.isNotBlank(),
                    modifier = Modifier.testTag("btn_confirm_add_visit_purpose")
                ) {
                    Text("Add Option")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPurposeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Edit Department Emails Dialog
    emailEditBranchDept?.let { (branch, dept) ->
        AlertDialog(
            onDismissRequest = { emailEditBranchDept = null },
            title = { Text("Department Email Recipients") },
            text = {
                Column {
                    Text("Enter recipient email addresses for $dept at ${branch.shortCode} (comma-separated):")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = emailEditInput,
                        onValueChange = { emailEditInput = it },
                        label = { Text("Email Addresses") },
                        placeholder = { Text("dept@saitgroup.com, manager@saitgroup.com") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Separate multiple email addresses with a comma (,).",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDepartmentEmails(branch.id, dept, emailEditInput)
                        emailEditBranchDept = null
                    }
                ) {
                    Text("Save Recipients")
                }
            },
            dismissButton = {
                TextButton(onClick = { emailEditBranchDept = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Clear Records Confirmation Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            icon = { Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = StatusError) },
            title = { Text("Clear All Records?") },
            text = {
                Text("This will permanently delete all visitor records stored on this device and in your signed-in cloud account. Export a CSV backup first if you need to keep a copy.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllRecords()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Edit Safety Guidelines & Emergency Exit Evacuation Plan Dialog
    editingSafetyBranch?.let { branch ->
        AlertDialog(
            onDismissRequest = { editingSafetyBranch = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.HealthAndSafety,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Edit ${branch.name} Safety Info")
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Facility location, safety guidelines, emergency helpline numbers, contact person name, and exit evacuation drawing are synced across all terminals.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = safetyFacilityLocationInput,
                        onValueChange = { safetyFacilityLocationInput = it },
                        label = { Text("Facility Location *") },
                        placeholder = { Text("e.g. Dubai • Corporate & Free Zone Facility") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_safety_facility_location")
                    )

                    OutlinedTextField(
                        value = safetyGuidelinesInput,
                        onValueChange = { safetyGuidelinesInput = it },
                        label = { Text("Safety Rules & Guidelines *") },
                        placeholder = { Text("Enter facility safety rules, PPE requirements, smoking policy...") },
                        minLines = 3,
                        maxLines = 4,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_safety_guidelines")
                    )

                    OutlinedTextField(
                        value = safetyHelplineInput,
                        onValueChange = { safetyHelplineInput = it },
                        label = { Text("Emergency Helpline Numbers *") },
                        placeholder = { Text("+971 4 881 2345 / 999") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_safety_helpline")
                    )

                    OutlinedTextField(
                        value = safetyContactNameInput,
                        onValueChange = { safetyContactNameInput = it },
                        label = { Text("Contact Person Name (Optional)") },
                        placeholder = { Text("e.g. Duty HSE Officer / Security Desk") },
                        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("input_safety_contact_name")
                    )

                    // Evacuation Drawing Attachment Option
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidInnerGlass(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Emergency Exit & Evacuation Drawing (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (safetyExitDrawingUri != null) "Custom drawing active — shown in app" else "No image added — hidden in app until uploaded",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        exitPlanPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(32.dp)
                                        .liquidPressEffect()
                                        .testTag("btn_upload_exit_plan")
                                ) {
                                    Text(if (safetyExitDrawingUri != null) "Replace" else "Add Image", fontSize = 11.sp)
                                }
                                if (safetyExitDrawingUri != null) {
                                    OutlinedButton(
                                        onClick = { safetyExitDrawingUri = null },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(32.dp)
                                            .liquidPressEffect()
                                    ) {
                                        Text("Remove", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateBranchSafetyInfo(
                            branchId = branch.id,
                            guidelines = safetyGuidelinesInput,
                            helpline = safetyHelplineInput,
                            contactName = safetyContactNameInput,
                            facilityLocation = safetyFacilityLocationInput
                        )
                        viewModel.updateBranchEmergencyExitDrawing(branch.id, safetyExitDrawingUri)
                        editingSafetyBranch = null
                    },
                    enabled = true,
                    modifier = Modifier.testTag("btn_save_safety_info")
                ) {
                    Text("Save Safety Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSafetyBranch = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Safety Information Preview Dialog
    previewSafetyBranch?.let { branch ->
        SafetyInfoDialog(
            branch = branch,
            onDismiss = { previewSafetyBranch = null }
        )
    }
}

@Composable
fun BranchCountryDropdownField(
    selectedDialCode: String,
    onCountrySelected: (CountryDialOption) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val allCountries = BranchRegistry.COUNTRY_DIAL_OPTIONS
    val selectedOption = remember(selectedDialCode, allCountries) {
        allCountries.find { it.dialCode == selectedDialCode }
    }

    val filteredCountries = remember(allCountries, searchQuery) {
        if (searchQuery.isBlank()) {
            allCountries
        } else {
            val q = searchQuery.trim()
            allCountries.filter {
                it.countryName.contains(q, ignoreCase = true) ||
                    it.label.contains(q, ignoreCase = true) ||
                    it.dialCode.contains(q, ignoreCase = true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = if (selectedOption != null) {
                    "${selectedOption.flagEmoji} ${selectedOption.countryName} (${selectedOption.dialCode})"
                } else {
                    "🌐 Custom / Dial Code ($selectedDialCode)"
                },
                onValueChange = {},
                readOnly = true,
                label = { Text("Country & Dial Code *") },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select Country",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = liquidTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        expanded = !expanded
                        if (!expanded) searchQuery = ""
                    }
                    .testTag(testTag)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .liquidInnerGlass(
                        shape = RoundedCornerShape(12.dp),
                        cornerRadius = 12.dp
                    )
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search country or dial code...", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Country",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = liquidTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTag}_search")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                    ) {
                        items(
                            items = filteredCountries,
                            key = { "${it.countryName}_${it.dialCode}" }
                        ) { option ->
                            val isSelected = option.dialCode == selectedDialCode &&
                                (selectedOption == null || option.countryName == selectedOption.countryName)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onCountrySelected(option)
                                        expanded = false
                                        searchQuery = ""
                                    }
                                    .testTag("${testTag}_item_${option.countryName.replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${option.flagEmoji} ${option.countryName}",
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = option.dialCode,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}

