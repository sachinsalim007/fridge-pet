package com.fridgepet.app.ui.screens

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.fridgepet.app.BuildConfig
import com.fridgepet.app.FridgePetApp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgepet.app.data.remote.SyncStatus
import com.fridgepet.app.domain.PetMoodEngine
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.ui.components.FridgePetAvatar
import com.fridgepet.app.ui.theme.CoralContainer
import com.fridgepet.app.ui.theme.CoralDanger
import com.fridgepet.app.ui.theme.CoralText
import com.fridgepet.app.ui.theme.DarkSageOnContainer
import com.fridgepet.app.ui.theme.FrostCanvas
import com.fridgepet.app.ui.theme.InkSlate
import com.fridgepet.app.ui.theme.MintContainer
import com.fridgepet.app.ui.theme.MutedSage
import com.fridgepet.app.ui.theme.SagePrimary
import com.fridgepet.app.ui.theme.SubtleBorder
import com.fridgepet.app.ui.theme.SurfaceContainerLow
import com.fridgepet.app.ui.viewmodel.FridgeUiState

// Harmonized Fresh Sprout design system tokens
private val ProfileBgColor = FrostCanvas
private val CardBorderColor = SubtleBorder.copy(alpha = 0.55f)
private val MintContainerColor = SurfaceContainerLow
private val MintBorderColor = SagePrimary.copy(alpha = 0.28f)
private val MintTextDark = DarkSageOnContainer
private val PrimaryEmerald = SagePrimary
private val SectionHeaderColor = MutedSage
private val SubtitleColor = MutedSage
private val DangerRed = CoralText
private val DangerBg = CoralContainer
private val DangerBorder = CoralDanger.copy(alpha = 0.35f)

private data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String,
)

private val SupportedCurrencies = listOf(
    CurrencyOption("AED", "د.إ", "UAE Dirham"),
    CurrencyOption("USD", "$", "US Dollar"),
    CurrencyOption("EUR", "€", "Euro"),
    CurrencyOption("GBP", "£", "British Pound"),
    CurrencyOption("SAR", "ر.س", "Saudi Riyal"),
    CurrencyOption("QAR", "ر.ق", "Qatari Riyal"),
    CurrencyOption("KWD", "د.ك", "Kuwaiti Dinar"),
    CurrencyOption("BHD", "د.ب", "Bahraini Dinar"),
    CurrencyOption("OMR", "ر.ع.", "Omani Rial"),
    CurrencyOption("INR", "₹", "Indian Rupee"),
    CurrencyOption("CAD", "$", "Canadian Dollar"),
    CurrencyOption("AUD", "$", "Australian Dollar"),
)

/**
 * Profile & Settings Screen.
 * Faithful implementation of the updated companion settings design:
 * - Top Bar: Circular Back & Help buttons with bold centered title
 * - Hero Card: Avatar with level badge, companion rename, evolution stage, affinity pill
 * - PREFERENCES: Daily Alert Time (custom hour & minute), Primary Currency (AED)
 * - NOTIFICATIONS: Push Notifications toggle, Expiry Alerts toggle
 * - PRIVACY & SECURITY: Zero Photo Retention Policy, Camera Access, Cache Reset
 * - ACCOUNT & SYNC: Google Backup with Live Sync badge & manual Sync Now
 * - ABOUT THE APPLICATION: Walkthrough replay button
 * - Sign Out button & Footer version details
 */
@Composable
fun ProfileScreen(
    state: FridgeUiState,
    onBack: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateSpecies: (PetSpecies) -> Unit = {},
    onUpdateNotificationTime: (hour: Int, minute: Int) -> Unit,
    onResetInventory: () -> Unit,
    onLinkGoogle: (String) -> Unit,
    onSignOut: () -> Unit = {},
    onNavigateToTutorial: () -> Unit = {},
    onReplayTour: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onUpdateCurrency: (String) -> Unit = {},
    onUpdateOwnerDetails: (firstName: String, lastName: String, email: String) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE) }
    val effectiveCurrencyCode = state.petProfile.primaryCurrency.ifBlank {
        prefs.getString("primary_currency_code", "AED") ?: "AED"
    }
    val currentCurrency = SupportedCurrencies.find { it.code == effectiveCurrencyCode } ?: SupportedCurrencies.first()

    val isAccountLinked = state.petProfile.isAccountLinked && !state.petProfile.linkedAccountEmail.isNullOrBlank()
    val linkedEmail = state.petProfile.linkedAccountEmail.orEmpty()

    // Feedback message
    var bannerMessage by remember { mutableStateOf<String?>(null) }

    // Google Account Picker Launcher
    val googleAccountLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val selectedEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!selectedEmail.isNullOrBlank()) {
                onLinkGoogle(selectedEmail)
                bannerMessage = "Connected Google Account: $selectedEmail"
            }
        }
    }

    fun sendTestAlert() {
        val petName = state.petProfile.name
        val expiringItems = state.activeItems.filter {
            PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) in 0..2
        }
        val title = if (expiringItems.isNotEmpty()) {
            "⏰ $petName is checking the fridge!"
        } else {
            "⏰ $petName says hello!"
        }
        val body = if (expiringItems.isNotEmpty()) {
            val names = expiringItems.take(2).joinToString { it.name }
            "$petName is nervous about $names — time for a rescue recipe?"
        } else {
            "All groceries look fresh! Daily expiry check is active."
        }

        val sent = FridgePetApp.sendNotification(context, title, body)
        if (sent) {
            bannerMessage = "Instant test alert sent! Check your notification bar or lock screen."
        } else {
            bannerMessage = "Notifications are blocked. Please enable them in App Settings."
            try {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    // Notification Permission Launcher (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            sendTestAlert()
        } else {
            bannerMessage = "Notification permission was not granted. Please enable in Settings."
            try {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    // Dialog & Interaction States
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSpeciesDialog by remember { mutableStateOf(false) }
    var renameInput by remember(state.petProfile.name) { mutableStateOf(state.petProfile.name) }
    var showEditOwnerDialog by remember { mutableStateOf(false) }
    var ownerFirstInput by remember(state.petProfile.ownerFirstName) { mutableStateOf(state.petProfile.ownerFirstName) }
    var ownerLastInput by remember(state.petProfile.ownerLastName) { mutableStateOf(state.petProfile.ownerLastName) }
    var ownerEmailInput by remember(state.petProfile.linkedAccountEmail) {
        mutableStateOf(state.petProfile.linkedAccountEmail ?: "")
    }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var isEditingEmailDialog by remember { mutableStateOf(false) }
    var emailInput by remember(state.petProfile.linkedAccountEmail) {
        mutableStateOf(state.petProfile.linkedAccountEmail ?: "")
    }

    fun launchGoogleAccountPicker() {
        try {
            val intent = AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf("com.google"),
                null,
                null,
                null,
                null
            )
            googleAccountLauncher.launch(intent)
        } catch (e: Exception) {
            isEditingEmailDialog = true
        }
    }

    // Persisted Notification Toggles
    var pushNotificationsEnabled by remember {
        mutableStateOf(prefs.getBoolean("pref_push_notifications_enabled", true))
    }
    var expiryAlertsEnabled by remember {
        mutableStateOf(prefs.getBoolean("pref_expiry_alerts_enabled", true))
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ProfileBgColor,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ───────────────────────────────────────────────
            // 1. Pinned Top App Bar
            // ───────────────────────────────────────────────
            Surface(
                color = ProfileBgColor,
                tonalElevation = 2.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderColor),
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = InkSlate,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Text(
                        text = "Profile & Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = InkSlate,
                        modifier = Modifier.semantics { heading() },
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderColor),
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(onClick = onNavigateToTutorial) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = "Help & Tutorial",
                                tint = MutedSage,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = CardBorderColor.copy(alpha = 0.5f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 32.dp),
            ) {

            // Status Banner if any
            if (bannerMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFDCFCE7),
                    border = BorderStroke(1.dp, MintBorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = bannerMessage!!,
                            color = MintTextDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "✕",
                            color = MintTextDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { bannerMessage = null },
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // ───────────────────────────────────────────────
                // 2. Pet Hero Card
                // ───────────────────────────────────────────────
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorderColor),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Avatar with Level Badge Overlay
                            Box(
                                modifier = Modifier.size(76.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MintContainerColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FridgePetAvatar(
                                        petState = state.mood.state,
                                        evolutionStage = state.mood.evolutionStage,
                                        species = state.species,
                                        hasCozyScarf = state.mood.hasCozyScarf,
                                        size = 62.dp,
                                        interactive = false,
                                        showBackdrop = false,
                                    )
                                }

                                // Level Badge
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF1B4332),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp),
                                ) {
                                    Text(
                                        text = "Lv. ${state.mood.evolutionStage.stageNumber.coerceAtLeast(1)}",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            // Pet Info Column
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = state.petProfile.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF111827),
                                        )
                                        IconButton(
                                            onClick = {
                                                renameInput = state.petProfile.name
                                                showRenameDialog = true
                                            },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Rename companion",
                                                tint = SubtitleColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    // Stage Title Badge
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFE8F5E9),
                                        border = BorderStroke(1.dp, MintBorderColor),
                                    ) {
                                        Text(
                                            text = state.mood.evolutionStage.title,
                                            color = MintTextDark,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                // Species & Evolution Subtitle
                                Text(
                                    text = "${state.species.title} • Stage ${state.mood.evolutionStage.stageNumber} Evolution",
                                    fontSize = 12.sp,
                                    color = SubtitleColor,
                                )

                                // Affinity Pill
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = PrimaryEmerald,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "Affinity: ${state.species.foodAffinity}",
                                            color = MintTextDark,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                        // Option to Change Companion Character
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showSpeciesDialog = true }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MintContainerColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = null,
                                        tint = PrimaryEmerald,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Change Character",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF111827),
                                    )
                                    Text(
                                        text = "Switch between 10 cute companion species",
                                        fontSize = 11.sp,
                                        color = SubtitleColor,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF0FDF4),
                                border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Switch",
                                        color = MintTextDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MintTextDark,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 2.5 Owner Profile Card
                // ───────────────────────────────────────────────
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorderColor),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // User Initials Badge
                        val initials = listOfNotNull(
                            state.petProfile.ownerFirstName.trim().firstOrNull(),
                            state.petProfile.ownerLastName.trim().firstOrNull()
                        ).joinToString("").uppercase().ifBlank {
                            if (state.petProfile.ownerFirstName.isNotBlank()) {
                                state.petProfile.ownerFirstName.take(2).uppercase()
                            } else {
                                "FP"
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFDCFCE7),
                            border = BorderStroke(1.dp, MintBorderColor),
                            modifier = Modifier.size(52.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initials,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MintTextDark,
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            val displayName = listOf(state.petProfile.ownerFirstName, state.petProfile.ownerLastName)
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                                .ifBlank { "Household Chef" }

                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111827),
                            )
                            Text(
                                text = state.petProfile.linkedAccountEmail?.ifBlank { null }
                                    ?: "Local Account (Tap Edit to add details)",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubtitleColor,
                                maxLines = 1,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                ownerFirstInput = state.petProfile.ownerFirstName
                                ownerLastInput = state.petProfile.ownerLastName
                                ownerEmailInput = state.petProfile.linkedAccountEmail ?: ""
                                showEditOwnerDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Owner Profile",
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit", fontSize = 12.sp)
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 3. PREFERENCES
                // ───────────────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PREFERENCES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = SectionHeaderColor,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { heading() },
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            // Item 1: Daily Alert Time
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccessTime,
                                        contentDescription = null,
                                        tint = PrimaryEmerald,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Daily Alert Time",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                        Text(
                                            text = "When ${state.petProfile.name} nudges you about short-shelf items.",
                                            fontSize = 11.sp,
                                            color = SubtitleColor,
                                            lineHeight = 15.sp,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = BorderStroke(1.dp, MintBorderColor),
                                    modifier = Modifier.clickable {
                                        android.app.TimePickerDialog(
                                            context,
                                            { _, hourOfDay, minute ->
                                                onUpdateNotificationTime(hourOfDay, minute)
                                                FridgePetApp.scheduleExactDailyAlarm(context, hourOfDay, minute)
                                                bannerMessage = "Daily alert set for ${formatTime(hourOfDay, minute)}"
                                            },
                                            state.petProfile.notificationHour,
                                            state.petProfile.notificationMinute,
                                            false,
                                        ).show()
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccessTime,
                                            contentDescription = null,
                                            tint = PrimaryEmerald,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = formatTime(
                                                state.petProfile.notificationHour,
                                                state.petProfile.notificationMinute,
                                            ),
                                            color = MintTextDark,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                            // Item 2: Primary Currency
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = null,
                                        tint = PrimaryEmerald,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Primary Currency",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                        Text(
                                            text = "Track weekly grocery savings",
                                            fontSize = 11.sp,
                                            color = SubtitleColor,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF9FAFB),
                                    border = BorderStroke(1.dp, CardBorderColor),
                                    modifier = Modifier.clickable { showCurrencyDialog = true },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "${currentCurrency.code} (${currentCurrency.symbol})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF374151),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Currency selector",
                                            tint = SubtitleColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 4. NOTIFICATIONS
                // ───────────────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "NOTIFICATIONS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = SectionHeaderColor,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { heading() },
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            // Row 1: Push Notifications
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Push Notifications",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF111827),
                                    )
                                    Text(
                                        text = "${state.petProfile.name} feeding reminders & health alerts",
                                        fontSize = 11.sp,
                                        color = SubtitleColor,
                                    )
                                }
                                Switch(
                                    checked = pushNotificationsEnabled,
                                    onCheckedChange = { enabled ->
                                        pushNotificationsEnabled = enabled
                                        prefs.edit().putBoolean("pref_push_notifications_enabled", enabled).apply()
                                        bannerMessage = if (enabled) {
                                            "Push notifications enabled."
                                        } else {
                                            "Push notifications paused."
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = PrimaryEmerald,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = Color(0xFFD1D5DB),
                                        uncheckedBorderColor = Color.Transparent,
                                    ),
                                )
                            }

                            HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                            // Row 2: Expiry Alerts
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Expiry Alerts",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF111827),
                                    )
                                    Text(
                                        text = "24h & 48h before ingredients spoil",
                                        fontSize = 11.sp,
                                        color = SubtitleColor,
                                    )
                                }
                                Switch(
                                    checked = expiryAlertsEnabled,
                                    onCheckedChange = { enabled ->
                                        expiryAlertsEnabled = enabled
                                        prefs.edit().putBoolean("pref_expiry_alerts_enabled", enabled).apply()
                                        bannerMessage = if (enabled) {
                                            "Expiry alerts enabled."
                                        } else {
                                            "Expiry alerts paused."
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = PrimaryEmerald,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = Color(0xFFD1D5DB),
                                        uncheckedBorderColor = Color.Transparent,
                                    ),
                                )
                            }

                            HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                            // Row 3: Test Push Notification
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Test Push Notification",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF111827),
                                    )
                                    Text(
                                        text = "Send an instant heads-up alert to verify lock screen & popup",
                                        fontSize = 11.sp,
                                        color = SubtitleColor,
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            sendTestAlert()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = PrimaryEmerald,
                                    ),
                                    border = BorderStroke(1.dp, PrimaryEmerald),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Test Now",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 5. PRIVACY & SECURITY
                // ───────────────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PRIVACY & SECURITY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = SectionHeaderColor,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { heading() },
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            // Item 1: Zero Photo Retention Policy
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = PrimaryEmerald,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Zero Photo Retention Policy",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF111827),
                                    )
                                    Text(
                                        text = "Receipt photos and shelf scans are processed entirely in transient memory and immediately wiped after text extraction.",
                                        fontSize = 11.sp,
                                        color = SubtitleColor,
                                        lineHeight = 16.sp,
                                    )
                                }
                            }

                            HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                            // Item 2: Manage Camera & Photo Access
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                        context.startActivity(intent)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Manage Camera & Photo Access",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF374151),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Manage access",
                                    tint = Color(0xFF9CA3AF),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                            // Item 3: Reset Button
                            Box(modifier = Modifier.padding(14.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = DangerBg,
                                    border = BorderStroke(1.dp, DangerBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showResetConfirmDialog = true },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = DangerRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Reset Sample Groceries & Clear Cache",
                                            color = DangerRed,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 6. ACCOUNT & STORAGE
                // ───────────────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACCOUNT & STORAGE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = SectionHeaderColor,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { heading() },
                    )

                    if (isAccountLinked) {
                        // Linked state card
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MintBorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Top Row: Connected Account + Cloud Sync Status badge
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = PrimaryEmerald,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CloudDone,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Connected Account",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                    }

                                    val badgeBg = when (state.syncStatus) {
                                        is SyncStatus.Synced -> Color(0xFFDCFCE7)
                                        is SyncStatus.Syncing, SyncStatus.Connecting -> Color(0xFFEFF6FF)
                                        is SyncStatus.AwaitingConfig -> Color(0xFFFEF3C7)
                                        is SyncStatus.Error -> Color(0xFFFEE2E2)
                                        else -> Color(0xFFDCFCE7)
                                    }
                                    val badgeBorder = when (state.syncStatus) {
                                        is SyncStatus.Synced -> MintBorderColor
                                        is SyncStatus.Syncing, SyncStatus.Connecting -> Color(0xFFBFDBFE)
                                        is SyncStatus.AwaitingConfig -> Color(0xFFFDE68A)
                                        is SyncStatus.Error -> Color(0xFFFECACA)
                                        else -> MintBorderColor
                                    }
                                    val badgeText = when (state.syncStatus) {
                                        is SyncStatus.Synced -> "Cloud Synced"
                                        is SyncStatus.Syncing, SyncStatus.Connecting -> "Syncing..."
                                        is SyncStatus.AwaitingConfig -> "Setup Needed"
                                        is SyncStatus.Error -> "Offline"
                                        else -> "Cloud Ready"
                                    }
                                    val badgeDotColor = when (state.syncStatus) {
                                        is SyncStatus.Synced -> PrimaryEmerald
                                        is SyncStatus.Syncing, SyncStatus.Connecting -> Color(0xFF3B82F6)
                                        is SyncStatus.AwaitingConfig -> Color(0xFFD97706)
                                        is SyncStatus.Error -> Color(0xFFEF4444)
                                        else -> PrimaryEmerald
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = badgeBg,
                                        border = BorderStroke(1.dp, badgeBorder),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(badgeDotColor),
                                            )
                                            Text(
                                                text = badgeText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1F2937),
                                            )
                                        }
                                    }
                                }

                                // Middle: Email & Change
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = linkedEmail,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(0xFF1F2937),
                                        )
                                        Text(
                                            text = "Change",
                                            color = PrimaryEmerald,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { launchGoogleAccountPicker() },
                                        )
                                    }
                                    Text(
                                        text = when (state.syncStatus) {
                                            is SyncStatus.Synced -> "Free Cloud Firestore • Live Multi-Device Sync Active"
                                            is SyncStatus.AwaitingConfig -> "Action Required: Add google-services.json to android/app/"
                                            is SyncStatus.Syncing -> "Synchronizing your inventory with cloud..."
                                            is SyncStatus.Error -> (state.syncStatus as SyncStatus.Error).message
                                            else -> "Free Spark Plan • Cross-device inventory & companion sync"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (state.syncStatus is SyncStatus.AwaitingConfig) Color(0xFFD97706) else PrimaryEmerald,
                                    )
                                    Text(
                                        text = when (state.syncStatus) {
                                            is SyncStatus.AwaitingConfig -> "Download your free google-services.json from Firebase Console to enable instant sync between phone & emulator."
                                            else -> "Add items on any phone or emulator signed in with $linkedEmail — they sync instantly and stay backed up for free."
                                        },
                                        fontSize = 11.sp,
                                        color = SubtitleColor,
                                        lineHeight = 15.sp,
                                    )
                                }

                                // Sync Now Action Banner
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF9FAFB),
                                    border = BorderStroke(1.dp, CardBorderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = PrimaryEmerald,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = when (state.syncStatus) {
                                                    is SyncStatus.Synced -> "Synced (${(state.syncStatus as SyncStatus.Synced).itemCount} items)"
                                                    is SyncStatus.Syncing -> "Sync in progress..."
                                                    is SyncStatus.AwaitingConfig -> "Offline Cache (Room Active)"
                                                    else -> "Offline & Cloud Hybrid Active"
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF374151),
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                onSyncNow()
                                                bannerMessage = "Sync triggered with cloud..."
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryEmerald),
                                            border = BorderStroke(1.dp, MintBorderColor),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Sync Now",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Unlinked state: Local Only
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardBorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Top Row: Shield icon + Stored on Device pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFFF3F4F6),
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Shield,
                                                    contentDescription = null,
                                                    tint = Color(0xFF6B7280),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Account & Storage",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF3F4F6),
                                        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF9CA3AF)),
                                            )
                                            Text(
                                                text = "Stored on Device",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF4B5563),
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "All groceries and pet levels are stored 100% locally and privately on this phone. Link an account to tag your profile and enable Android OS system restore.",
                                    fontSize = 12.sp,
                                    color = SubtitleColor,
                                    lineHeight = 17.sp,
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    // Primary: Connect Google Account (triggers device account chooser)
                                    Button(
                                        onClick = { launchGoogleAccountPicker() },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryEmerald),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Connect Google Account",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }

                                    // Secondary: Use Email Address
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ProfileBgColor,
                                        border = BorderStroke(1.dp, CardBorderColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clickable {
                                                emailInput = ""
                                                isEditingEmailDialog = true
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Mail,
                                                contentDescription = null,
                                                tint = Color(0xFF374151),
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Use Email Address",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF374151),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 7. ABOUT THE APPLICATION
                // ───────────────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ABOUT THE APPLICATION",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = SectionHeaderColor,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { heading() },
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            // Row 1: App Walkthrough
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFFFEF3C7),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = null,
                                                tint = Color(0xFFD97706),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "How Fridge Pet Works",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                        Text(
                                            text = "Replay the 4-step app walkthrough",
                                            fontSize = 11.sp,
                                            color = SubtitleColor,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF3F4F6),
                                    modifier = Modifier.clickable(onClick = onNavigateToTutorial),
                                ) {
                                    Text(
                                        text = "View",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF374151),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            HorizontalDivider(color = Color(0xFFF3F4F6), thickness = 1.dp)

                            // Row 2: Home Screen Tour Bubbles
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFFDCFCE7),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lightbulb,
                                                contentDescription = null,
                                                tint = Color(0xFF166534),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Home Tutorial Tour",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                        Text(
                                            text = "Replay guide bubbles on Home screen",
                                            fontSize = 11.sp,
                                            color = SubtitleColor,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF3F4F6),
                                    modifier = Modifier.clickable(onClick = onReplayTour),
                                ) {
                                    Text(
                                        text = "Tour",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF374151),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // ───────────────────────────────────────────────
                // 8. Sign Out Row (shown only when account is connected)
                // ───────────────────────────────────────────────
                if (isAccountLinked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSignOutConfirmDialog = true }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign Out",
                            tint = DangerRed,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign Out & Disconnect",
                            color = DangerRed,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // ───────────────────────────────────────────────
                // 9. Footer Version & Legal
                // ───────────────────────────────────────────────
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Fridge Pet / Yuzu AI • Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        fontSize = 11.sp,
                        color = Color(0xFF9CA3AF),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Terms of Service",
                            fontSize = 11.sp,
                            color = Color(0xFF9CA3AF),
                            modifier = Modifier.clickable {
                                bannerMessage = "Fridge Pet Terms of Service: UAE consumer food waste companion v${BuildConfig.VERSION_NAME}"
                            },
                        )
                        Text(
                            text = "•",
                            fontSize = 11.sp,
                            color = Color(0xFF9CA3AF),
                        )
                        Text(
                            text = "Privacy Policy",
                            fontSize = 11.sp,
                            color = Color(0xFF9CA3AF),
                            modifier = Modifier.clickable {
                                bannerMessage = "Zero-retention privacy: scans are processed locally and discarded immediately."
                            },
                        )
                    }
                }
            }
        }
    }
    }

    // ───────────────────────────────────────────────
    // Dialogs
    // ───────────────────────────────────────────────

    // Edit Owner Profile Dialog
    if (showEditOwnerDialog) {
        AlertDialog(
            onDismissRequest = { showEditOwnerDialog = false },
            title = { Text("Edit Owner Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Customize your profile details for personalized tips and cloud sync:",
                        fontSize = 13.sp,
                        color = SubtitleColor,
                    )
                    OutlinedTextField(
                        value = ownerFirstInput,
                        onValueChange = { if (it.length <= 24) ownerFirstInput = it },
                        label = { Text("First Name *") },
                        placeholder = { Text("e.g. Sachin") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ownerLastInput,
                        onValueChange = { if (it.length <= 24) ownerLastInput = it },
                        label = { Text("Last Name") },
                        placeholder = { Text("e.g. Salim") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ownerEmailInput,
                        onValueChange = { ownerEmailInput = it },
                        label = { Text("Email Address") },
                        placeholder = { Text("name@example.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanFirst = ownerFirstInput.trim()
                        val cleanLast = ownerLastInput.trim()
                        val cleanEmail = ownerEmailInput.trim()
                        onUpdateOwnerDetails(cleanFirst, cleanLast, cleanEmail)
                        bannerMessage = "Profile updated for ${cleanFirst.ifBlank { "Household Chef" }}!"
                        showEditOwnerDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryEmerald),
                ) {
                    Text("Save Details")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditOwnerDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
        )
    }

    // Rename Pet Dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Companion", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Give ${state.petProfile.name} a new name:", fontSize = 13.sp, color = SubtitleColor)
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { if (it.length <= 24) renameInput = it },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameInput.isNotBlank()) {
                            onUpdateName(renameInput.trim())
                            bannerMessage = "Companion renamed to ${renameInput.trim()}!"
                            showRenameDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryEmerald),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
        )
    }

    // Switch Character / Species Selection Dialog
    if (showSpeciesDialog) {
        AlertDialog(
            onDismissRequest = { showSpeciesDialog = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Choose Your Companion",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    Text(
                        text = "Select a character to join your zero-waste kitchen",
                        fontSize = 12.sp,
                        color = SubtitleColor,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PetSpecies.entries.forEach { species ->
                        val isSelected = species == state.species
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) Color(0xFFE8F5E9) else Color(0xFFF9FAFB),
                            border = BorderStroke(
                                1.5.dp,
                                if (isSelected) PrimaryEmerald else Color(0xFFE5E7EB),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSpecies(species)
                                    bannerMessage = "Companion switched to ${species.displayName}!"
                                    showSpeciesDialog = false
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(species.primaryColorHex).copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FridgePetAvatar(
                                        petState = com.fridgepet.app.domain.PetState.CONTENT,
                                        evolutionStage = state.mood.evolutionStage,
                                        species = species,
                                        size = 38.dp,
                                        interactive = false,
                                        showBackdrop = false,
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = species.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF111827),
                                        )
                                        Text(
                                            text = "· ${species.title}",
                                            fontSize = 12.sp,
                                            color = SubtitleColor,
                                        )
                                    }
                                    Text(
                                        text = "Affinity: ${species.foodAffinity}",
                                        fontSize = 11.sp,
                                        color = MintTextDark,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Active Companion",
                                        tint = PrimaryEmerald,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSpeciesDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = Color.White,
        )
    }

    // Edit / Connect Linked Email Dialog
    if (isEditingEmailDialog) {
        AlertDialog(
            onDismissRequest = { isEditingEmailDialog = false },
            title = {
                Text(
                    text = if (isAccountLinked) "Update Account Email" else "Connect Account Email",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your email address to safely back up your pantry data and pet evolution across devices:",
                        fontSize = 13.sp,
                        color = SubtitleColor,
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        placeholder = { Text("e.g. name@example.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = emailInput.trim()
                        if (clean.isNotBlank() && clean.contains("@")) {
                            onLinkGoogle(clean)
                            bannerMessage = "Account connected: $clean"
                            isEditingEmailDialog = false
                        } else {
                            bannerMessage = "Please enter a valid email address."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryEmerald),
                ) {
                    Text("Link & Sync")
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditingEmailDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
        )
    }

    // Currency Selection Dialog
    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            title = {
                Text(
                    text = "Select Primary Currency",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SupportedCurrencies.forEach { option ->
                        val isSelected = option.code == currentCurrency.code
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFFE8F5E9) else Color(0xFFF9FAFB),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) PrimaryEmerald else Color(0xFFE5E7EB),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefs.edit().putString("primary_currency_code", option.code).apply()
                                    onUpdateCurrency(option.code)
                                    bannerMessage = "Primary currency updated to ${option.code} (${option.symbol})"
                                    showCurrencyDialog = false
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) PrimaryEmerald else Color(0xFFE5E7EB),
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = option.symbol,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else Color(0xFF374151),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "${option.code} · ${option.symbol}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(0xFF111827),
                                        )
                                        Text(
                                            text = option.name,
                                            fontSize = 11.sp,
                                            color = SubtitleColor,
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = PrimaryEmerald,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showCurrencyDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
            confirmButton = {},
        )
    }

    // Reset Confirmation Dialog
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset Sample Groceries?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text(
                    "This will restore your active pantry to initial UAE sample groceries and clear cached scan history. Your pet level and evolution progress will be kept.",
                    fontSize = 13.sp,
                    color = SubtitleColor,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetInventory()
                        bannerMessage = "Sample groceries restored and cache cleared!"
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
        )
    }

    // Sign Out Confirmation Dialog
    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = { Text("Sign Out of Account?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Signing out will disconnect cloud backup. Your pantry groceries and pet level will remain safe locally on this phone.",
                    fontSize = 13.sp,
                    color = SubtitleColor,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSignOut()
                        showSignOutConfirmDialog = false
                        bannerMessage = "Signed out. Cloud sync disconnected."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text("Cancel", color = SubtitleColor)
                }
            },
        )
    }
}

private fun formatTime(hour: Int, minute: Int = 0): String {
    val h = hour.coerceIn(0, 23)
    val m = minute.coerceIn(0, 59)
    val period = if (h < 12) "AM" else "PM"
    val displayHour = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    val displayMinute = String.format("%02d", m)
    return "$displayHour:$displayMinute $period"
}
