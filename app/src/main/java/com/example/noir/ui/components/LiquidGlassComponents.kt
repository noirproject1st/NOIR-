package com.example.noir.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.noir.core.datastore.NoirSettingsState
import com.example.noir.core.model.AudioTrack
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.PrimaryTab
import com.example.noir.ui.theme.LocalNoirGlass

@Composable
fun NoirAmbientCanvas(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val glass = LocalNoirGlass.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(glass.backgroundTop, glass.backgroundBottom)
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glass.accentPrimary.copy(alpha = if (glass.isDark) 0.14f else 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.08f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.18f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glass.accentSecondary.copy(alpha = if (glass.isDark) 0.12f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.72f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.88f, size.height * 0.72f)
                )
            }
    ) {
        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalNoirGlass.current
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(
                    glass.glassElevated,
                    glass.glassSurface
                )
            )
        )
        .border(BorderStroke(1.dp, glass.glassBorder), shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(padding)

    Column(modifier = baseModifier, content = content)
}

@Composable
fun NoirTopHeader(
    activeTab: PrimaryTab,
    isPrivateMode: Boolean,
    onOpenSearch: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenQuickControls: () -> Unit,
    onOpenHub: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenHub)
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("noir_brand_hub_button")
        ) {
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = glass.accentPrimary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, glass.accentPrimary.copy(alpha = 0.35f))
            ) {
                Text(
                    text = when (activeTab) {
                        PrimaryTab.MUSIC -> strings.tabMusic
                        PrimaryTab.PHOTOS -> strings.tabPhotos
                        PrimaryTab.VIDEOS -> strings.tabVideos
                        PrimaryTab.FILES -> strings.tabFiles
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (isPrivateMode) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Private Listening Active",
                    tint = glass.accentSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("header_search_btn")
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = glass.textPrimary)
            }
            IconButton(
                onClick = onOpenAiAssistant,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("header_ai_btn")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = strings.aiAssistantTitle, tint = glass.accentPrimary)
            }
            IconButton(
                onClick = onOpenQuickControls,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("header_quick_controls_btn")
            ) {
                Icon(Icons.Default.Tune, contentDescription = strings.quickControlsTitle, tint = glass.textPrimary)
            }
            IconButton(
                onClick = onOpenHub,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("header_hub_btn")
            ) {
                Icon(Icons.Default.GridView, contentDescription = "Ecosystem Hub", tint = glass.textPrimary)
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("header_settings_btn")
            ) {
                Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle, tint = glass.textPrimary)
            }
        }
    }
}

@Composable
fun NoirNowBar(
    track: AudioTrack?,
    isPlaying: Boolean,
    progressFraction: Float,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (track == null) return
    val glass = LocalNoirGlass.current

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = glass.accentPrimary.copy(alpha = 0.25f))
            .testTag("noir_now_bar"),
        cornerRadius = 22.dp,
        onClick = onOpenNowPlaying,
        padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(glass.accentPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (!track.albumArtUri.isNullOrBlank()) {
                    AsyncImage(
                        model = track.albumArtUri,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = glass.accentPrimary)
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("now_bar_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = glass.accentPrimary
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("now_bar_next")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = glass.textPrimary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progressFraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = glass.accentPrimary,
            trackColor = glass.glassBorder
        )
    }
}

@Composable
fun LiquidGlassFloatingNavBar(
    activeTab: PrimaryTab,
    settings: NoirSettingsState,
    onSelectTab: (PrimaryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current
    val haptic = LocalHapticFeedback.current

    val items: List<Triple<PrimaryTab, String, Pair<ImageVector, ImageVector>>> = listOf(
        Triple(PrimaryTab.MUSIC, strings.tabMusic, Icons.Filled.MusicNote to Icons.Outlined.MusicNote),
        Triple(PrimaryTab.PHOTOS, strings.tabPhotos, Icons.Filled.PhotoLibrary to Icons.Outlined.PhotoLibrary),
        Triple(PrimaryTab.VIDEOS, strings.tabVideos, Icons.Filled.VideoLibrary to Icons.Outlined.VideoLibrary),
        Triple(PrimaryTab.FILES, strings.tabFiles, Icons.AutoMirrored.Filled.InsertDriveFile to Icons.AutoMirrored.Outlined.InsertDriveFile)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = settings.navFloatingOffsetDp.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = glass.accentPrimary.copy(alpha = 0.25f),
                    spotColor = glass.accentSecondary.copy(alpha = 0.25f)
                )
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(glass.glassElevated, glass.glassSurface, glass.glassElevated)
                    )
                )
                .border(BorderStroke(1.dp, glass.glassBorder), RoundedCornerShape(28.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, label, icons) ->
                val selected = tab == activeTab
                val scale by animateFloatAsState(
                    targetValue = if (selected && settings.navActiveAnimation && !settings.reducedMotion) 1.08f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "nav_scale"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (selected) glass.accentPrimary.copy(alpha = 0.18f) else Color.Transparent,
                    label = "nav_pill"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) glass.accentPrimary else glass.textSecondary,
                    label = "nav_tint"
                )
                val indicatorWidth by animateDpAsState(
                    targetValue = if (selected) 24.dp else 0.dp,
                    label = "nav_indicator"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(22.dp))
                        .background(pillColor)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        }
                        .padding(vertical = 7.dp, horizontal = 4.dp)
                        .scale(scale)
                        .testTag("nav_tab_${tab.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = if (selected) icons.first else icons.second,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(settings.navIconSizeDp.dp)
                    )
                    AnimatedVisibility(visible = !settings.navIconsOnly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(indicatorWidth)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(if (selected) glass.accentPrimary else Color.Transparent)
                    )
                }
            }
        }
    }
}
