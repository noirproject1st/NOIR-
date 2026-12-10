package com.example.noir.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.noir.core.model.AccentPreset
import com.example.noir.core.model.ExperienceProfile
import com.example.noir.core.model.GestureConfig
import com.example.noir.core.model.PhotoFilterCategory
import com.example.noir.core.model.SortField
import com.example.noir.core.model.SortOrder
import com.example.noir.core.model.ThemeMode
import com.example.noir.core.model.ViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.noirDataStore: DataStore<Preferences> by preferencesDataStore(name = "noir_preferences")

data class ModuleDisplayPrefs(
    val viewMode: ViewMode = ViewMode.GRID,
    val sortField: SortField = SortField.DATE,
    val sortOrder: SortOrder = SortOrder.DESC,
    val showHidden: Boolean = false,
    val showExtensions: Boolean = true,
    val gridColumns: Int = 3
)

data class NoirSettingsState(
    val onboardingCompleted: Boolean = false,
    val languageCode: String = "en",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.OBSIDIAN_CYAN,
    val glassIntensity: Float = 0.78f,
    val glassTransparency: Float = 0.65f,
    val blurEnabled: Boolean = true,
    val animationIntensity: Float = 1.0f,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val fontScaleMultiplier: Float = 1.0f,
    val experienceProfile: ExperienceProfile = ExperienceProfile.PREMIUM,
    // Bottom Navigation Customization
    val navIconsOnly: Boolean = false,
    val navIconSizeDp: Int = 24,
    val navActiveAnimation: Boolean = true,
    val navFloatingOffsetDp: Int = 12,
    // Playback & Privacy
    val privateListeningMode: Boolean = false,
    val resumeVideoPlayback: Boolean = true,
    val backgroundPlayback: Boolean = true,
    val autoCarModeBluetooth: Boolean = false,
    val cloudAiConsent: Boolean = false,
    val faceRecognitionEnabled: Boolean = true,
    val locationFeaturesEnabled: Boolean = true,
    val activityTrackingEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val screenshotProtection: Boolean = false,
    val vaultPinHash: String = "",
    val appLockPinHash: String = "",
    val recycleRetentionDays: Int = 30,
    val excludedFoldersCsv: String = "",
    val safMountedTreeUrisCsv: String = "",
    val learningEnabled: Boolean = true,
    // Per-module independent preferences
    val musicPrefs: ModuleDisplayPrefs = ModuleDisplayPrefs(viewMode = ViewMode.LIST, sortField = SortField.DATE, sortOrder = SortOrder.DESC),
    val photoPrefs: ModuleDisplayPrefs = ModuleDisplayPrefs(viewMode = ViewMode.GRID, sortField = SortField.DATE, sortOrder = SortOrder.DESC, gridColumns = 3),
    val videoPrefs: ModuleDisplayPrefs = ModuleDisplayPrefs(viewMode = ViewMode.GRID, sortField = SortField.DATE, sortOrder = SortOrder.DESC, gridColumns = 2),
    val filePrefs: ModuleDisplayPrefs = ModuleDisplayPrefs(viewMode = ViewMode.LIST, sortField = SortField.NAME, sortOrder = SortOrder.ASC),
    val photoFilterCategory: PhotoFilterCategory = PhotoFilterCategory.ALL,
    val hideCustomPhotoAlbums: Boolean = false,
    // Gestures
    val musicGesture: GestureConfig = GestureConfig(
        swipeHorizontalAction = "NEXT_PREV",
        swipeVerticalLeftAction = "VOLUME",
        swipeVerticalRightAction = "VOLUME",
        doubleTapAction = "PLAY_PAUSE",
        longPressAction = "OPTIONS"
    ),
    val videoGesture: GestureConfig = GestureConfig(),
    val quickControlsOrderCsv: String = "PLAY_PAUSE,AUDIO_LAB,PRIVATE_MODE,THEME,RESCAN,VAULT,CAR_MODE,AI_SEARCH",
    val lastSleepTimerMinutes: Int = 0,
    val lastSyncTimestampMs: Long = 0L
)

class NoirPreferencesStore(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val GLASS_TRANSPARENCY = floatPreferencesKey("glass_transparency")
        val BLUR_ENABLED = booleanPreferencesKey("blur_enabled")
        val ANIMATION_INTENSITY = floatPreferencesKey("animation_intensity")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val EXPERIENCE_PROFILE = stringPreferencesKey("experience_profile")
        val NAV_ICONS_ONLY = booleanPreferencesKey("nav_icons_only")
        val NAV_ICON_SIZE = intPreferencesKey("nav_icon_size")
        val NAV_ACTIVE_ANIM = booleanPreferencesKey("nav_active_anim")
        val NAV_OFFSET = intPreferencesKey("nav_offset")
        val PRIVATE_LISTENING = booleanPreferencesKey("private_listening")
        val RESUME_VIDEO = booleanPreferencesKey("resume_video")
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val AUTO_CAR_MODE = booleanPreferencesKey("auto_car_mode")
        val CLOUD_AI_CONSENT = booleanPreferencesKey("cloud_ai_consent")
        val FACE_RECOGNITION = booleanPreferencesKey("face_recognition")
        val LOCATION_FEATURES = booleanPreferencesKey("location_features")
        val ACTIVITY_TRACKING = booleanPreferencesKey("activity_tracking")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val RECYCLE_RETENTION_DAYS = intPreferencesKey("recycle_retention_days")
        val EXCLUDED_FOLDERS = stringPreferencesKey("excluded_folders")
        val SAF_TREES = stringPreferencesKey("saf_trees")
        val LEARNING_ENABLED = booleanPreferencesKey("learning_enabled")
        val PHOTO_FILTER = stringPreferencesKey("photo_filter")
        val HIDE_CUSTOM_ALBUMS = booleanPreferencesKey("hide_custom_albums")
        val QUICK_CONTROLS_ORDER = stringPreferencesKey("quick_controls_order")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")

        fun moduleViewMode(prefix: String) = stringPreferencesKey("${prefix}_view_mode")
        fun moduleSortField(prefix: String) = stringPreferencesKey("${prefix}_sort_field")
        fun moduleSortOrder(prefix: String) = stringPreferencesKey("${prefix}_sort_order")
        fun moduleShowHidden(prefix: String) = booleanPreferencesKey("${prefix}_show_hidden")
        fun moduleGridCols(prefix: String) = intPreferencesKey("${prefix}_grid_cols")
    }

    val settingsFlow: Flow<NoirSettingsState> = context.noirDataStore.data.map { p ->
        NoirSettingsState(
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            languageCode = p[Keys.LANGUAGE_CODE] ?: "en",
            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == p[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            accentPreset = enumValues<AccentPreset>().firstOrNull { it.name == p[Keys.ACCENT_PRESET] } ?: AccentPreset.OBSIDIAN_CYAN,
            glassIntensity = p[Keys.GLASS_INTENSITY] ?: 0.78f,
            glassTransparency = p[Keys.GLASS_TRANSPARENCY] ?: 0.65f,
            blurEnabled = p[Keys.BLUR_ENABLED] ?: true,
            animationIntensity = p[Keys.ANIMATION_INTENSITY] ?: 1.0f,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
            highContrast = p[Keys.HIGH_CONTRAST] ?: false,
            fontScaleMultiplier = p[Keys.FONT_SCALE] ?: 1.0f,
            experienceProfile = enumValues<ExperienceProfile>().firstOrNull { it.name == p[Keys.EXPERIENCE_PROFILE] } ?: ExperienceProfile.PREMIUM,
            navIconsOnly = p[Keys.NAV_ICONS_ONLY] ?: false,
            navIconSizeDp = p[Keys.NAV_ICON_SIZE] ?: 24,
            navActiveAnimation = p[Keys.NAV_ACTIVE_ANIM] ?: true,
            navFloatingOffsetDp = p[Keys.NAV_OFFSET] ?: 12,
            privateListeningMode = p[Keys.PRIVATE_LISTENING] ?: false,
            resumeVideoPlayback = p[Keys.RESUME_VIDEO] ?: true,
            backgroundPlayback = p[Keys.BACKGROUND_PLAYBACK] ?: true,
            autoCarModeBluetooth = p[Keys.AUTO_CAR_MODE] ?: false,
            cloudAiConsent = p[Keys.CLOUD_AI_CONSENT] ?: false,
            faceRecognitionEnabled = p[Keys.FACE_RECOGNITION] ?: true,
            locationFeaturesEnabled = p[Keys.LOCATION_FEATURES] ?: true,
            activityTrackingEnabled = p[Keys.ACTIVITY_TRACKING] ?: true,
            appLockEnabled = p[Keys.APP_LOCK_ENABLED] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
            screenshotProtection = p[Keys.SCREENSHOT_PROTECTION] ?: false,
            vaultPinHash = p[Keys.VAULT_PIN_HASH] ?: "",
            appLockPinHash = p[Keys.APP_LOCK_PIN_HASH] ?: "",
            recycleRetentionDays = p[Keys.RECYCLE_RETENTION_DAYS] ?: 30,
            excludedFoldersCsv = p[Keys.EXCLUDED_FOLDERS] ?: "",
            safMountedTreeUrisCsv = p[Keys.SAF_TREES] ?: "",
            learningEnabled = p[Keys.LEARNING_ENABLED] ?: true,
            musicPrefs = readModulePrefs(p, "music", ViewMode.LIST, SortField.DATE, SortOrder.DESC, 2),
            photoPrefs = readModulePrefs(p, "photo", ViewMode.GRID, SortField.DATE, SortOrder.DESC, 3),
            videoPrefs = readModulePrefs(p, "video", ViewMode.GRID, SortField.DATE, SortOrder.DESC, 2),
            filePrefs = readModulePrefs(p, "file", ViewMode.LIST, SortField.NAME, SortOrder.ASC, 2),
            photoFilterCategory = enumValues<PhotoFilterCategory>().firstOrNull { it.name == p[Keys.PHOTO_FILTER] } ?: PhotoFilterCategory.ALL,
            hideCustomPhotoAlbums = p[Keys.HIDE_CUSTOM_ALBUMS] ?: false,
            quickControlsOrderCsv = p[Keys.QUICK_CONTROLS_ORDER] ?: "PLAY_PAUSE,AUDIO_LAB,PRIVATE_MODE,THEME,RESCAN,VAULT,CAR_MODE,AI_SEARCH",
            lastSyncTimestampMs = p[Keys.LAST_SYNC_MS] ?: 0L
        )
    }

    private fun readModulePrefs(
        p: Preferences,
        prefix: String,
        defaultView: ViewMode,
        defaultSort: SortField,
        defaultOrder: SortOrder,
        defaultCols: Int
    ): ModuleDisplayPrefs {
        return ModuleDisplayPrefs(
            viewMode = enumValues<ViewMode>().firstOrNull { it.name == p[Keys.moduleViewMode(prefix)] } ?: defaultView,
            sortField = enumValues<SortField>().firstOrNull { it.name == p[Keys.moduleSortField(prefix)] } ?: defaultSort,
            sortOrder = enumValues<SortOrder>().firstOrNull { it.name == p[Keys.moduleSortOrder(prefix)] } ?: defaultOrder,
            showHidden = p[Keys.moduleShowHidden(prefix)] ?: false,
            gridColumns = p[Keys.moduleGridCols(prefix)] ?: defaultCols
        )
    }

    suspend fun update(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.noirDataStore.edit(transform)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) = update { it[Keys.ONBOARDING_DONE] = completed }
    suspend fun setLanguage(code: String) = update { it[Keys.LANGUAGE_CODE] = code }
    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAccentPreset(preset: AccentPreset) = update { it[Keys.ACCENT_PRESET] = preset.name }
    suspend fun setGlassIntensity(value: Float) = update { it[Keys.GLASS_INTENSITY] = value.coerceIn(0f, 1f) }
    suspend fun setGlassTransparency(value: Float) = update { it[Keys.GLASS_TRANSPARENCY] = value.coerceIn(0.2f, 1f) }
    suspend fun setBlurEnabled(enabled: Boolean) = update { it[Keys.BLUR_ENABLED] = enabled }
    suspend fun setAnimationIntensity(value: Float) = update { it[Keys.ANIMATION_INTENSITY] = value.coerceIn(0f, 1.5f) }
    suspend fun setReducedMotion(reduced: Boolean) = update { it[Keys.REDUCED_MOTION] = reduced }
    suspend fun setHighContrast(enabled: Boolean) = update { it[Keys.HIGH_CONTRAST] = enabled }
    suspend fun setFontScale(scale: Float) = update { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.4f) }
    suspend fun setNavIconsOnly(iconsOnly: Boolean) = update { it[Keys.NAV_ICONS_ONLY] = iconsOnly }
    suspend fun setNavIconSize(dp: Int) = update { it[Keys.NAV_ICON_SIZE] = dp.coerceIn(18, 30) }
    suspend fun setNavActiveAnimation(enabled: Boolean) = update { it[Keys.NAV_ACTIVE_ANIM] = enabled }
    suspend fun setPrivateListening(enabled: Boolean) = update { it[Keys.PRIVATE_LISTENING] = enabled }
    suspend fun setResumeVideo(enabled: Boolean) = update { it[Keys.RESUME_VIDEO] = enabled }
    suspend fun setBackgroundPlayback(enabled: Boolean) = update { it[Keys.BACKGROUND_PLAYBACK] = enabled }
    suspend fun setCloudAiConsent(consent: Boolean) = update { it[Keys.CLOUD_AI_CONSENT] = consent }
    suspend fun setFaceRecognition(enabled: Boolean) = update { it[Keys.FACE_RECOGNITION] = enabled }
    suspend fun setLocationFeatures(enabled: Boolean) = update { it[Keys.LOCATION_FEATURES] = enabled }
    suspend fun setActivityTracking(enabled: Boolean) = update { it[Keys.ACTIVITY_TRACKING] = enabled }
    suspend fun setAppLockEnabled(enabled: Boolean) = update { it[Keys.APP_LOCK_ENABLED] = enabled }
    suspend fun setBiometricEnabled(enabled: Boolean) = update { it[Keys.BIOMETRIC_ENABLED] = enabled }
    suspend fun setScreenshotProtection(enabled: Boolean) = update { it[Keys.SCREENSHOT_PROTECTION] = enabled }
    suspend fun setVaultPinHash(hash: String) = update { it[Keys.VAULT_PIN_HASH] = hash }
    suspend fun setAppLockPinHash(hash: String) = update { it[Keys.APP_LOCK_PIN_HASH] = hash }
    suspend fun setRecycleRetentionDays(days: Int) = update { it[Keys.RECYCLE_RETENTION_DAYS] = days.coerceIn(1, 90) }
    suspend fun setPhotoFilterCategory(cat: PhotoFilterCategory) = update { it[Keys.PHOTO_FILTER] = cat.name }
    suspend fun setHideCustomPhotoAlbums(hide: Boolean) = update { it[Keys.HIDE_CUSTOM_ALBUMS] = hide }
    suspend fun setLastSyncTimestamp(ms: Long) = update { it[Keys.LAST_SYNC_MS] = ms }
    suspend fun setExcludedFoldersCsv(csv: String) = update { it[Keys.EXCLUDED_FOLDERS] = csv }
    suspend fun setQuickControlsOrder(csv: String) = update { it[Keys.QUICK_CONTROLS_ORDER] = csv }

    suspend fun addSafTreeUri(uriString: String) = update { prefs ->
        val existing = prefs[Keys.SAF_TREES].orEmpty().split("|").filter { it.isNotBlank() }.toMutableSet()
        existing.add(uriString)
        prefs[Keys.SAF_TREES] = existing.joinToString("|")
    }

    suspend fun updateModulePrefs(prefix: String, prefsModel: ModuleDisplayPrefs) = update { p ->
        p[Keys.moduleViewMode(prefix)] = prefsModel.viewMode.name
        p[Keys.moduleSortField(prefix)] = prefsModel.sortField.name
        p[Keys.moduleSortOrder(prefix)] = prefsModel.sortOrder.name
        p[Keys.moduleShowHidden(prefix)] = prefsModel.showHidden
        p[Keys.moduleGridCols(prefix)] = prefsModel.gridColumns
    }

    suspend fun applyExperienceProfile(profile: ExperienceProfile) = update { p ->
        p[Keys.EXPERIENCE_PROFILE] = profile.name
        when (profile) {
            ExperienceProfile.PREMIUM -> {
                p[Keys.GLASS_INTENSITY] = 0.82f
                p[Keys.BLUR_ENABLED] = true
                p[Keys.ANIMATION_INTENSITY] = 1.0f
                p[Keys.REDUCED_MOTION] = false
            }
            ExperienceProfile.MINIMAL -> {
                p[Keys.GLASS_INTENSITY] = 0.45f
                p[Keys.BLUR_ENABLED] = false
                p[Keys.NAV_ICONS_ONLY] = true
                p[Keys.ANIMATION_INTENSITY] = 0.65f
            }
            ExperienceProfile.PERFORMANCE -> {
                p[Keys.GLASS_INTENSITY] = 0.35f
                p[Keys.BLUR_ENABLED] = false
                p[Keys.REDUCED_MOTION] = true
                p[Keys.ANIMATION_INTENSITY] = 0.3f
            }
            ExperienceProfile.BATTERY_SAVER -> {
                p[Keys.THEME_MODE] = ThemeMode.DARK.name
                p[Keys.GLASS_INTENSITY] = 0.3f
                p[Keys.BLUR_ENABLED] = false
                p[Keys.REDUCED_MOTION] = true
                p[Keys.ANIMATION_INTENSITY] = 0.25f
            }
            ExperienceProfile.CREATOR -> {
                p[Keys.GLASS_INTENSITY] = 0.72f
                p[Keys.BLUR_ENABLED] = true
                p[Keys.ANIMATION_INTENSITY] = 0.9f
                p[Keys.NAV_ICONS_ONLY] = false
            }
            ExperienceProfile.PRIVACY -> {
                p[Keys.PRIVATE_LISTENING] = true
                p[Keys.ACTIVITY_TRACKING] = false
                p[Keys.CLOUD_AI_CONSENT] = false
                p[Keys.SCREENSHOT_PROTECTION] = true
                p[Keys.FACE_RECOGNITION] = false
            }
        }
    }

    suspend fun resetAllDefaults() = update { it.clear(); it[Keys.ONBOARDING_DONE] = true }
}
