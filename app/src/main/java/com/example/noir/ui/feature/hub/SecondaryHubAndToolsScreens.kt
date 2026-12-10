package com.example.noir.ui.feature.hub

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.noir.core.database.AutomationRuleEntity
import com.example.noir.core.model.ExperienceProfile
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.PrimaryTab
import com.example.noir.core.model.UniversalSearchResult
import com.example.noir.ui.AiUiState
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.feature.files.formatSize
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HubDestination {
    HUB_HOME,
    UNIVERSAL_SEARCH,
    AI_ASSISTANT,
    DASHBOARD,
    VAULT,
    RECYCLE_BIN,
    DOWNLOADS,
    BOOKMARKS,
    AUTOMATION_AND_PROJECTS,
    QUICK_CONTROLS,
    CAR_MODE,
    PERSONALIZATION,
    PRIVACY_GUARDIAN,
    BACKUP_AND_SYNC,
    SETTINGS_DIAGNOSTICS
}

@Composable
fun OnboardingWizardScreen(
    viewModel: NoirEcosystemViewModel,
    onRequestMediaPermission: () -> Unit,
    onFinish: () -> Unit
) {
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val settings by viewModel.settings.collectAsState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_noir_onboarding_hero_1796930136967),
                contentDescription = "NOIR Media Ecosystem Hero",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp))
            )
            Text(strings.appName, style = MaterialTheme.typography.displaySmall, color = glass.accentPrimary)
            Text(
                "Offline-First Liquid Glass Media Ecosystem • Music, Photos, Videos, Files & On-Device AI.",
                style = MaterialTheme.typography.bodyLarge,
                color = glass.textSecondary
            )

            LiquidGlassCard {
                Text("1. Language / ভাষা", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.languageCode == "en",
                        onClick = { scope.launch { viewModel.prefs.setLanguage("en") } },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = settings.languageCode == "bn",
                        onClick = { scope.launch { viewModel.prefs.setLanguage("bn") } },
                        label = { Text("বাংলা (Bangla)") }
                    )
                }
            }

            LiquidGlassCard {
                Text("2. Experience Profile", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ExperienceProfile.PREMIUM,
                        ExperienceProfile.MINIMAL,
                        ExperienceProfile.CREATOR,
                        ExperienceProfile.PRIVACY
                    ).forEach { prof ->
                        FilterChip(
                            selected = settings.experienceProfile == prof,
                            onClick = { scope.launch { viewModel.prefs.applyExperienceProfile(prof) } },
                            label = { Text(prof.label) }
                        )
                    }
                }
            }

            LiquidGlassCard {
                Text("3. Media Access (Optional — Pickers Always Work)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text("Grant local media scanning permission or use zero-permission System Pickers at any time.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onRequestMediaPermission) {
                    Text(strings.grantAccess)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                scope.launch {
                    viewModel.prefs.setOnboardingCompleted(true)
                    viewModel.scanAllMedia()
                    onFinish()
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_continue_btn")
        ) {
            Text("Enter ${strings.appName}", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun HubTopBar(title: String, onBack: () -> Unit) {
    val glass = LocalNoirGlass.current
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize().testTag("hub_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary)
        }
        Spacer(Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EcosystemHubScreen(
    viewModel: NoirEcosystemViewModel,
    onNavigate: (HubDestination) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current

    val tiles: List<Triple<HubDestination, String, ImageVector>> = listOf(
        Triple(HubDestination.UNIVERSAL_SEARCH, "Universal Search", Icons.Default.Search),
        Triple(HubDestination.AI_ASSISTANT, strings.aiAssistantTitle, Icons.Default.AutoAwesome),
        Triple(HubDestination.DASHBOARD, strings.dashboardTitle, Icons.Default.Analytics),
        Triple(HubDestination.VAULT, strings.vaultTitle, Icons.Default.Lock),
        Triple(HubDestination.RECYCLE_BIN, strings.recycleBinTitle, Icons.Default.DeleteOutline),
        Triple(HubDestination.DOWNLOADS, strings.downloadsTitle, Icons.Default.Download),
        Triple(HubDestination.BOOKMARKS, strings.bookmarksTitle, Icons.Default.Bookmarks),
        Triple(HubDestination.AUTOMATION_AND_PROJECTS, "Automation & Studio", Icons.Default.Workspaces),
        Triple(HubDestination.QUICK_CONTROLS, strings.quickControlsTitle, Icons.Default.Tune),
        Triple(HubDestination.CAR_MODE, strings.carMode, Icons.Default.DirectionsCar),
        Triple(HubDestination.PERSONALIZATION, strings.personalization, Icons.Default.Palette),
        Triple(HubDestination.PRIVACY_GUARDIAN, strings.privacyCenter, Icons.Default.Shield),
        Triple(HubDestination.BACKUP_AND_SYNC, "${strings.backupRestore} & Sync", Icons.Default.CloudSync),
        Triple(HubDestination.SETTINGS_DIAGNOSTICS, "Diagnostics & Info", Icons.Default.Info)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar("${strings.appName} Hub", onBack)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tiles, key = { it.first.name }) { (dest, label, icon) ->
                LiquidGlassCard(
                    onClick = { onNavigate(dest) },
                    modifier = Modifier.testTag("hub_tile_${dest.name.lowercase()}"),
                    padding = PaddingValues(16.dp)
                ) {
                    Icon(icon, contentDescription = label, tint = glass.accentPrimary, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(label, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun UniversalSearchScreen(
    viewModel: NoirEcosystemViewModel,
    onResultClick: (UniversalSearchResult) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val results by viewModel.searchResults.collectAsState()
    val parsedIntent by viewModel.parsedIntentInfo.collectAsState()
    val history by viewModel.searchHistory.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var query by remember { mutableStateOf("") }
    var useCloudAi by remember { mutableStateOf(settings.cloudAiConsent) }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                viewModel.executeUniversalSearch(spoken, useCloudAi)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar("Universal & Voice Search", onBack)
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("universal_search_input")
                )
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in English or বাংলা")
                    }
                    runCatching { voiceLauncher.launch(intent) }.onFailure {
                        viewModel.showBanner("Speech recognizer unavailable on this device")
                    }
                }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice Search", tint = glass.accentPrimary)
                }
                Button(onClick = { viewModel.executeUniversalSearch(query, useCloudAi) }, modifier = Modifier.testTag("universal_search_go")) {
                    Text("Go")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Natural Language Cloud AI Parsing", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Switch(checked = useCloudAi && settings.cloudAiConsent, onCheckedChange = {
                    if (!settings.cloudAiConsent) viewModel.showBanner("Enable Cloud AI Consent in AI Assistant or Privacy first")
                    else useCloudAi = it
                })
            }

            parsedIntent?.let { info ->
                Text(info.explanation, style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                Spacer(Modifier.height(6.dp))
            }

            if (results.isEmpty() && history.isNotEmpty()) {
                Text("Recent Searches", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    history.take(8).forEach { h ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                query = h.query
                                viewModel.executeUniversalSearch(h.query, useCloudAi)
                            },
                            label = { Text(h.query) }
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(results, key = { it.id }) { res ->
                    LiquidGlassCard(onClick = { onResultClick(res) }, padding = PaddingValues(12.dp)) {
                        Text("[${res.mediaType.name}] ${res.title}", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("${res.subtitle} • ${res.matchReason}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun AiAssistantScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val aiState by viewModel.aiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val tracks by viewModel.tracks.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val videos by viewModel.videos.collectAsState()
    val scope = rememberCoroutineScope()

    var prompt by remember { mutableStateOf("") }
    var visionReply by remember { mutableStateOf<String?>(null) }
    var visionLoading by remember { mutableStateOf(false) }

    val photoVisionPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (!settings.cloudAiConsent) {
                viewModel.showBanner("Enable Cloud Gemini AI Consent to analyze images with Gemini.")
                return@rememberLauncherForActivityResult
            }
            visionLoading = true
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { viewModel.vision.decodeSampledBitmap(uri, 768) }
                if (bmp != null) {
                    viewModel.aiRepo.analyzePhotoCreativeAdvice(bmp, "Describe this photo concisely and suggest ideal NOIR color grading edits.")
                        .onSuccess { visionReply = it }
                        .onFailure { visionReply = "Vision error: ${it.localizedMessage}" }
                }
                visionLoading = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.aiAssistantTitle, onBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cloud Gemini AI Consent", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(
                            "Offline intent search works without cloud. Enable Gemini (App Check protected) for conversational answers & multimodal vision advice.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.cloudAiConsent,
                        onCheckedChange = { scope.launch { viewModel.prefs.setCloudAiConsent(it) } },
                        modifier = Modifier.testTag("ai_consent_switch")
                    )
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Build a mood playlist from my songs",
                    "Suggest cleanup & photo organization tips",
                    "আমার সবচেয়ে বেশি শোনা গানগুলো বিশ্লেষণ করো"
                ).forEach { suggestion ->
                    FilterChip(selected = false, onClick = {
                        prompt = suggestion
                        viewModel.askAiAssistant(
                            suggestion,
                            "Tracks=${tracks.size}, Photos=${photos.size}, Videos=${videos.size}"
                        )
                    }, label = { Text(suggestion, maxLines = 1) })
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = { Text("Ask about your library, edits, or Bangla/English help...") },
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )
                IconButton(onClick = {
                    if (prompt.isNotBlank()) {
                        viewModel.askAiAssistant(
                            prompt,
                            "Tracks=${tracks.size}, Photos=${photos.size}, Videos=${videos.size}"
                        )
                    }
                }, modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_send_btn")) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to AI", tint = glass.accentPrimary)
                }
            }

            OutlinedButton(onClick = {
                photoVisionPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Analyze a Photo with Gemini Vision")
            }

            if (visionLoading) CircularProgressIndicator(color = glass.accentPrimary)
            visionReply?.let { reply ->
                LiquidGlassCard {
                    Text("Photo Creative Insight", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(reply, style = MaterialTheme.typography.bodyLarge, color = glass.textPrimary)
                }
            }

            when (val st = aiState) {
                AiUiState.Idle -> {}
                AiUiState.Loading -> LiquidGlassCard { CircularProgressIndicator(color = glass.accentPrimary) }
                is AiUiState.Streaming -> LiquidGlassCard {
                    Text("Streaming Response...", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(st.text, style = MaterialTheme.typography.bodyLarge, color = glass.textPrimary)
                }
                is AiUiState.Success -> LiquidGlassCard {
                    Text(st.text, style = MaterialTheme.typography.bodyLarge, color = glass.textPrimary)
                }
                is AiUiState.Error -> LiquidGlassCard {
                    Text(st.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun MediaIntelligenceDashboardScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val tracks by viewModel.tracks.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val videos by viewModel.videos.collectAsState()
    val totalListenMs by viewModel.totalListeningMs.collectAsState()
    val totalVideoMs by viewModel.totalVideoWatchMs.collectAsState()
    val breakdown by viewModel.storageBreakdown.collectAsState()
    val events by viewModel.listeningEvents.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar("Media Intelligence Dashboard", onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LiquidGlassCard {
                    Text("Ecosystem Snapshot", style = MaterialTheme.typography.titleLarge, color = glass.accentPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text("• Music Tracks Indexed: ${tracks.size}", color = glass.textPrimary)
                    Text("• Photos Indexed: ${photos.size}", color = glass.textPrimary)
                    Text("• Videos Indexed: ${videos.size}", color = glass.textPrimary)
                    Text("• Listening Time Logged: ${totalListenMs / 60000L} min", color = glass.textPrimary)
                    Text("• Video Watch Time Logged: ${totalVideoMs / 60000L} min", color = glass.textPrimary)
                    breakdown?.let { b ->
                        Text("• Storage Free: ${formatSize(b.availableBytes)} / ${formatSize(b.totalBytes)}", color = glass.accentSecondary)
                    }
                }
            }
            item {
                val topTracks = tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(5)
                LiquidGlassCard {
                    Text("Top Played Tracks", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    if (topTracks.isEmpty()) Text("Play tracks to populate real analytics.", color = glass.textSecondary)
                    topTracks.forEach { t ->
                        Text("• ${t.title} — ${t.artist} (${t.playCount} plays)", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                    }
                }
            }
            item {
                LiquidGlassCard {
                    Text("Recent Listening Events (${events.size})", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    events.take(8).forEach { ev ->
                        Text("• ${ev.title} (${ev.artist})", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun RecycleBinScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val items by viewModel.recycleBin.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.recycleBinTitle, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text("Recycle Bin is empty. Deleted items stay recoverable here before permanent removal.", color = glass.textSecondary)
                    }
                }
            }
            items(items, key = { it.id }) { entry ->
                LiquidGlassCard(padding = PaddingValues(12.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("${entry.mediaType} • ${formatSize(entry.sizeBytes)}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.restoreFromRecycleBin(entry) }) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.restore)
                        }
                        OutlinedButton(onClick = { viewModel.deletePermanentlyFromRecycleBin(entry) }) {
                            Text(strings.permanentDelete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadsManagerScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val downloads by viewModel.downloads.collectAsState()
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.downloadsTitle, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (downloads.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text("No downloads queued yet. Download previews, Wikimedia Commons art, or Internet Archive videos from Discover/Stream tabs.", color = glass.textSecondary)
                    }
                }
            }
            items(downloads, key = { it.id }) { dl ->
                LiquidGlassCard(padding = PaddingValues(12.dp)) {
                    Text(dl.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("${dl.category} • ${dl.status} • ${formatSize(dl.downloadedBytes)}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    if (dl.totalBytes > 0L) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { (dl.downloadedBytes.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    }
                    dl.errorMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (dl.status == "COMPLETED") {
                            OutlinedButton(onClick = {
                                viewModel.fileEngine.shareFile(java.io.File(dl.localPath), dl.mimeType)
                            }) { Text(strings.share) }
                        }
                        TextButton(onClick = { scope.launch { viewModel.dao.deleteDownload(dl.id) } }) { Text("Remove") }
                    }
                }
            }
        }
    }
}

@Composable
fun BookmarksScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val bookmarks by viewModel.bookmarks.collectAsState()
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.bookmarksTitle, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (bookmarks.isEmpty()) {
                item { LiquidGlassCard { Text("No bookmarks saved yet. Tap Bookmark inside Music, Photos, or Video players.", color = glass.textSecondary) } }
            }
            items(bookmarks, key = { it.id }) { bm ->
                LiquidGlassCard(padding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("[${bm.mediaType}] ${bm.title}", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text("${bm.collectionTag} • ${bm.note}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                        }
                        TextButton(onClick = { scope.launch { viewModel.dao.deleteBookmark(bm.id) } }) { Text("Delete") }
                    }
                }
            }
        }
    }
}

@Composable
fun AutomationAndProjectsScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val rules by viewModel.automationRules.collectAsState()
    val projects by viewModel.creativeProjects.collectAsState()
    val scope = rememberCoroutineScope()
    var newRuleName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar("Smart Automation & Projects", onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LiquidGlassCard {
                    Text("Create Automation Rule", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newRuleName, onValueChange = { newRuleName = it }, label = { Text("Rule Name") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (newRuleName.isNotBlank()) {
                                scope.launch {
                                    viewModel.dao.upsertAutomationRule(
                                        AutomationRuleEntity(
                                            name = newRuleName.trim(),
                                            triggerType = "CUSTOM_MEDIA_RULE",
                                            conditionValue = "On Library Scan",
                                            actionDescription = "Auto-index & alert"
                                        )
                                    )
                                    newRuleName = ""
                                }
                            }
                        }) { Text("Add") }
                    }
                }
            }
            items(rules, key = { "rule_${it.id}" }) { rule ->
                LiquidGlassCard(padding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.name, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text("${rule.conditionValue} → ${rule.actionDescription}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                        }
                        Switch(checked = rule.isEnabled, onCheckedChange = {
                            scope.launch { viewModel.dao.setAutomationRuleEnabled(rule.id, it) }
                        })
                    }
                }
            }
            item {
                Text("Saved Creative Studio Drafts (${projects.size})", style = MaterialTheme.typography.titleLarge, color = glass.accentPrimary)
            }
            items(projects, key = { "proj_${it.id}" }) { p ->
                LiquidGlassCard(padding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("[${p.projectType}] ${p.title}", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text(p.notes, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                        }
                        TextButton(onClick = { scope.launch { viewModel.dao.deleteCreativeProject(p.id) } }) { Text("Delete") }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickControlCenterScreen(
    viewModel: NoirEcosystemViewModel,
    onNavigate: (HubDestination) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val strings = LocalNoirStrings.current
    val settings by viewModel.settings.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        HubTopBar(strings.quickControlsTitle, onBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard {
                Text("Instant Controls", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isPlaying) "Playback Active" else "Playback Paused", color = glass.textPrimary)
                    Button(onClick = { viewModel.togglePlayPause() }) { Text(if (isPlaying) "Pause" else "Play") }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.privateListening, color = glass.textPrimary)
                    Switch(checked = settings.privateListeningMode, onCheckedChange = { scope.launch { viewModel.prefs.setPrivateListening(it) } })
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Bangla / English", color = glass.textPrimary)
                    Switch(checked = settings.languageCode == "bn", onCheckedChange = {
                        scope.launch { viewModel.prefs.setLanguage(if (it) "bn" else "en") }
                    })
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { viewModel.scanAllMedia(); onBack() }, modifier = Modifier.weight(1f)) { Text(strings.rescanMedia) }
                Button(onClick = { onNavigate(HubDestination.VAULT) }, modifier = Modifier.weight(1f)) { Text(strings.vaultTitle) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { onNavigate(HubDestination.CAR_MODE) }, modifier = Modifier.weight(1f)) { Text(strings.carMode) }
                OutlinedButton(onClick = { onNavigate(HubDestination.AI_ASSISTANT) }, modifier = Modifier.weight(1f)) { Text("AI Assistant") }
            }
        }
    }
}

@Composable
fun CarModeScreen(
    viewModel: NoirEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalNoirGlass.current
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val tracks by viewModel.tracks.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04060A))
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("𝗡Ø𝗜𝗥 🏴 CAR MODE", style = MaterialTheme.typography.titleLarge, color = glass.accentPrimary)
            OutlinedButton(onClick = onBack, modifier = Modifier.height(48.dp)) { Text("Exit") }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                currentTrack?.title ?: "Ready to Drive",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                currentTrack?.artist ?: "Tap Play to start your queue",
                style = MaterialTheme.typography.titleLarge,
                color = glass.textSecondary
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = glass.glassElevated,
                modifier = Modifier.size(84.dp).clickable { viewModel.skipPrevious() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(44.dp))
                }
            }
            Surface(
                shape = CircleShape,
                color = glass.accentPrimary,
                modifier = Modifier.size(104.dp).clickable {
                    if (currentTrack == null && tracks.isNotEmpty()) viewModel.playTrack(tracks.first(), tracks)
                    else viewModel.togglePlayPause()
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = Color(0xFF061018), modifier = Modifier.size(54.dp))
                }
            }
            Surface(
                shape = CircleShape,
                color = glass.glassElevated,
                modifier = Modifier.size(84.dp).clickable { viewModel.skipNext() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(44.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
