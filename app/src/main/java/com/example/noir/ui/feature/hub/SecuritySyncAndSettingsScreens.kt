package com.example.noir.ui.feature.hub

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.R
import com.example.noir.core.model.AccentPreset
import com.example.noir.core.model.ExperienceProfile
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.ThemeMode
import com.example.noir.core.security.NoirCryptoManager
import com.example.noir.core.sync.attemptSilentGoogleSignIn
import com.example.noir.core.sync.launchInteractiveGoogleSignIn
import com.example.noir.core.sync.signOutNoirCloud
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.feature.files.formatSize
import com.example.noir.ui.theme.LocalNoirGlass
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun AppLockGateScreen(
    viewModel: NoirEcosystemViewModel
) {
    val glass = LocalNoirGlass.current
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val settings by viewModel.settings.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text("𝗡Ø𝗜𝗥 🏴 App Lock", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it },
                label = { Text("Enter App Lock PIN") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            errorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (!viewModel.unlockAppWithPin(pinInput)) {
                        errorText = "Incorrect PIN"
                    }
                }) { Text("Unlock") }
                if (settings.biometricEnabled && NoirCryptoManager.isBiometricAvailable(context)) {
                    OutlinedButton(onClick = {
                        val act = context as? FragmentActivity ?: return@OutlinedButton
                        NoirCryptoManager.showBiometricPrompt(
                            activity = act,
                            title = "Unlock 𝗡Ø𝗜𝗥 🏴",
                            subtitle = "Verify your identity",
                            onSuccess = { viewModel.unlockAppBiometric() },
                            onError = { errorText = it }
                        )
                    }) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Biometric")
                    }
                }
            }
        }
    }
}

@Composable
fun SecureVaultScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsState()
    val vaultItems by viewModel.vaultItems.collectAsState()

    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val vaultFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "vault_item_${System.currentTimeMillis()}"
            val mediaType = when {
                mime.startsWith("image/") -> MediaType.PHOTO
                mime.startsWith("video/") -> MediaType.VIDEO
                mime.startsWith("audio/") -> MediaType.MUSIC
                else -> MediaType.FILE
            }
            viewModel.importToSecureVault(uri, name, mediaType, mime)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.vaultTitle, onBack)

        if (!vaultUnlocked) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_noir_vault_shield_1796930137013),
                    contentDescription = "Secure AES-256-GCM Vault Shield",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(160.dp).clip(RoundedCornerShape(24.dp))
                )
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    val hasPin = settings.vaultPinHash.isNotBlank()
                    Text(if (hasPin) strings.unlockVault else strings.setPin, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                    Text("Files in NOIR Vault are encrypted with Android Keystore AES-256-GCM.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        label = { Text(if (hasPin) strings.enterPin else "Set 4+ Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vault_pin_input")
                    )
                    pinError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (hasPin) {
                                if (!viewModel.verifyVaultPin(pinInput)) pinError = "Invalid Vault PIN"
                            } else {
                                if (pinInput.length < 4) pinError = "PIN must be at least 4 characters"
                                else viewModel.setupVaultPin(pinInput)
                            }
                        }, modifier = Modifier.testTag("vault_unlock_btn")) {
                            Text(if (hasPin) strings.unlockVault else strings.setPin)
                        }
                        if (hasPin && NoirCryptoManager.isBiometricAvailable(context)) {
                            OutlinedButton(onClick = {
                                val act = context as? FragmentActivity ?: return@OutlinedButton
                                NoirCryptoManager.showBiometricPrompt(
                                    activity = act,
                                    title = "Unlock NOIR Vault",
                                    subtitle = "Authenticate to access AES-256-GCM files",
                                    onSuccess = { viewModel.unlockVaultBiometric() },
                                    onError = { pinError = it }
                                )
                            }) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Biometric")
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vaultFilePicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Encrypt & Import File")
                        }
                        OutlinedButton(onClick = { viewModel.lockVaultNow() }) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lock")
                        }
                    }
                }
                if (vaultItems.isEmpty()) {
                    item {
                        LiquidGlassCard { Text("Vault is unlocked and empty. Import any photo, video, audio, or document to encrypt it with AES-256-GCM.", color = glass.textSecondary) }
                    }
                }
                items(vaultItems, key = { it.id }) { item ->
                    LiquidGlassCard(padding = PaddingValues(12.dp)) {
                        Text(item.displayName, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("${item.mediaType} • ${formatSize(item.originalSizeBytes)} • AES-256-GCM", style = MaterialTheme.typography.bodyMedium, color = glass.accentPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.exportFromVault(item) }) { Text("Decrypt & Export") }
                            TextButton(onClick = { viewModel.deleteVaultItem(item) }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalizationStudioScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val settings by viewModel.settings.collectAsState()
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.personalization, onBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard {
                Text("${strings.languageLabel} / ভাষা", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = settings.languageCode == "en", onClick = { scope.launch { viewModel.prefs.setLanguage("en") } }, label = { Text(strings.englishLabel) })
                    FilterChip(selected = settings.languageCode == "bn", onClick = { scope.launch { viewModel.prefs.setLanguage("bn") } }, label = { Text(strings.banglaLabel) })
                }
            }

            LiquidGlassCard {
                Text("Experience Profiles", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExperienceProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = settings.experienceProfile == prof,
                            onClick = { scope.launch { viewModel.prefs.applyExperienceProfile(prof) } },
                            label = { Text(prof.label) }
                        )
                    }
                }
            }

            LiquidGlassCard {
                Text("Theme & Accent Presets", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(selected = settings.themeMode == mode, onClick = { scope.launch { viewModel.prefs.setThemeMode(mode) } }, label = { Text(mode.name) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccentPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.accentPreset == preset,
                            onClick = { scope.launch { viewModel.prefs.setAccentPreset(preset) } },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            LiquidGlassCard {
                Text("Liquid Glass & Typography", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text("Glass Intensity (${(settings.glassIntensity * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Slider(value = settings.glassIntensity, onValueChange = { scope.launch { viewModel.prefs.setGlassIntensity(it) } }, valueRange = 0f..1f)
                Text("Glass Transparency (${(settings.glassTransparency * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Slider(value = settings.glassTransparency, onValueChange = { scope.launch { viewModel.prefs.setGlassTransparency(it) } }, valueRange = 0.25f..0.96f)
                Text("Font Scale (${"%.2f".format(settings.fontScaleMultiplier)}x)", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Slider(value = settings.fontScaleMultiplier, onValueChange = { scope.launch { viewModel.prefs.setFontScale(it) } }, valueRange = 0.85f..1.35f)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Reduced Motion", color = glass.textPrimary)
                    Switch(checked = settings.reducedMotion, onCheckedChange = { scope.launch { viewModel.prefs.setReducedMotion(it) } })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("High Contrast", color = glass.textPrimary)
                    Switch(checked = settings.highContrast, onCheckedChange = { scope.launch { viewModel.prefs.setHighContrast(it) } })
                }
            }

            LiquidGlassCard {
                Text("Floating Bottom Navigation Customization", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Icons Only Mode", color = glass.textPrimary)
                    Switch(checked = settings.navIconsOnly, onCheckedChange = { scope.launch { viewModel.prefs.setNavIconsOnly(it) } })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Active Icon Animation", color = glass.textPrimary)
                    Switch(checked = settings.navActiveAnimation, onCheckedChange = { scope.launch { viewModel.prefs.setNavActiveAnimation(it) } })
                }
                Text("Icon Size: ${settings.navIconSizeDp} dp", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Slider(value = settings.navIconSizeDp.toFloat(), onValueChange = { scope.launch { viewModel.prefs.setNavIconSize(it.toInt()) } }, valueRange = 18f..30f)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun PrivacyGuardianScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val settings by viewModel.settings.collectAsState()
    val auditLogs by viewModel.accessAuditLogs.collectAsState()
    val scope = rememberCoroutineScope()
    var appPinDraft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.privacyCenter, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LiquidGlassCard {
                    Text("Privacy & Security Toggles", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Screenshot & Screen Recording Guard", color = glass.textPrimary)
                        Switch(checked = settings.screenshotProtection, onCheckedChange = { scope.launch { viewModel.prefs.setScreenshotProtection(it) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Private Listening Mode (Pause History)", color = glass.textPrimary)
                        Switch(checked = settings.privateListeningMode, onCheckedChange = { scope.launch { viewModel.prefs.setPrivateListening(it) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("On-Device Face Clustering", color = glass.textPrimary)
                        Switch(checked = settings.faceRecognitionEnabled, onCheckedChange = { scope.launch { viewModel.prefs.setFaceRecognition(it) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Cloud Gemini AI Consent", color = glass.textPrimary)
                        Switch(checked = settings.cloudAiConsent, onCheckedChange = { scope.launch { viewModel.prefs.setCloudAiConsent(it) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Biometric Prompt Support", color = glass.textPrimary)
                        Switch(checked = settings.biometricEnabled, onCheckedChange = { scope.launch { viewModel.prefs.setBiometricEnabled(it) } })
                    }
                }
            }
            item {
                LiquidGlassCard {
                    Text("App Launch Lock", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = appPinDraft,
                            onValueChange = { appPinDraft = it },
                            label = { Text("App Lock PIN (4+ digits)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (appPinDraft.length >= 4) {
                                scope.launch {
                                    viewModel.prefs.setAppLockPinHash(NoirCryptoManager.hashPin(appPinDraft))
                                    viewModel.prefs.setAppLockEnabled(true)
                                    viewModel.unlockAppBiometric()
                                    viewModel.showBanner("App Lock enabled")
                                    appPinDraft = ""
                                }
                            }
                        }) { Text("Enable") }
                    }
                    if (settings.appLockEnabled) {
                        TextButton(onClick = { scope.launch { viewModel.prefs.setAppLockEnabled(false) } }) {
                            Text("Disable App Lock")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = {
                        scope.launch {
                            viewModel.dao.clearAllActivityHistory()
                            viewModel.showBanner("Cleared playback, search, and operation history")
                        }
                    }) { Text("Clear Activity & Search History") }
                }
            }
            item {
                Text("Security Audit Log (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
            }
            items(auditLogs.take(15), key = { it.id }) { log ->
                LiquidGlassCard(padding = PaddingValues(10.dp)) {
                    Text("${log.eventType} • ${if (log.success) "OK" else "DENIED"}", style = MaterialTheme.typography.labelMedium, color = if (log.success) glass.accentPrimary else MaterialTheme.colorScheme.error)
                    Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
fun BackupAndCloudSyncScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var syncStatus by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> firebaseUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val backupRestorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importLocalBackupJson(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar("${strings.backupRestore} & ${strings.cloudSync}", onBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard {
                Text("Offline Local Backup (JSON)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text("Export or restore playlists, bookmarks, and preferences locally without any account.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val file = viewModel.exportLocalBackupJson()
                        viewModel.fileEngine.shareFile(file, "application/json")
                    }) { Text("Export & Share JSON") }
                    OutlinedButton(onClick = { backupRestorePicker.launch(arrayOf("application/json", "*/*")) }) {
                        Text("Restore JSON")
                    }
                }
            }

            // Cross-Device Cloud Sync gated strictly behind Google Sign-In
            val activeUser = firebaseUser
            if (activeUser == null) {
                LiquidGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, tint = glass.accentPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Optional Cross-Device Cloud Sync", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Sign in with Google via Credential Manager to sync playlists, bookmarks, and preferences across devices.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = {
                        launchInteractiveGoogleSignIn(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onSuccess = { syncStatus = "Signed in with Google" },
                            onCancelled = { syncStatus = "Sign-in cancelled" },
                            onError = { syncStatus = "Sign-in error: $it" }
                        )
                    }, modifier = Modifier.testTag("google_signin_sync_btn")) {
                        Text("Sign in with Google")
                    }
                    syncStatus?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = glass.accentSecondary)
                    }
                }
            } else {
                key(activeUser.uid) {
                    val syncedPlaylists by viewModel.cloudSync.observeSyncedPlaylists(activeUser.uid).collectAsState(initial = emptyList())
                    val syncedBookmarks by viewModel.cloudSync.observeSyncedBookmarks(activeUser.uid).collectAsState(initial = emptyList())

                    LiquidGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Connected: ${activeUser.email ?: activeUser.uid}", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                                Text("Cloud Playlists: ${syncedPlaylists.size} • Cloud Bookmarks: ${syncedBookmarks.size}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                            }
                            IconButton(onClick = {
                                signOutNoirCloud(credentialManager, scope) { syncStatus = "Signed out" }
                            }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Default.Logout, contentDescription = "Sign Out", tint = glass.textPrimary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            enabled = !syncing,
                            onClick = {
                                syncing = true
                                scope.launch {
                                    viewModel.pushCloudSyncSnapshot()
                                        .onSuccess { syncStatus = it }
                                        .onFailure { syncStatus = "Sync failed: ${it.localizedMessage}" }
                                    syncing = false
                                }
                            }
                        ) {
                            if (syncing) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("Sync Snapshot Now")
                        }
                        syncStatus?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = glass.accentPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsAndSettingsScreen(
    viewModel: NoirEcosystemViewModel,
    onNavigate: (HubDestination) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val ops by viewModel.operationHistory.collectAsState()
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar("${strings.appName} Diagnostics & Info", onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LiquidGlassCard {
                    Text(strings.appName, style = MaterialTheme.typography.headlineMedium, color = glass.accentPrimary)
                    Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Offline-First Liquid Glass Media Ecosystem", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onNavigate(HubDestination.PERSONALIZATION) }) { Text(strings.personalization) }
                        OutlinedButton(onClick = { onNavigate(HubDestination.PRIVACY_GUARDIAN) }) { Text(strings.privacyCenter) }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        scope.launch {
                            viewModel.prefs.resetAllDefaults()
                            viewModel.showBanner("Restored UI preferences to factory defaults")
                        }
                    }) { Text("Reset UI Preferences") }
                }
            }
            item {
                Text("Recent Background Operations (${ops.size})", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
            }
            items(ops.take(15), key = { it.id }) { op ->
                LiquidGlassCard(padding = PaddingValues(10.dp)) {
                    Text("${op.operationType} • ${op.status}", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                    Text(op.summary, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                }
            }
        }
    }
}
