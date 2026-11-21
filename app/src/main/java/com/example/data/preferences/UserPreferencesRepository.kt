package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "streamix_prefs")

enum class AppBackgroundPreset(
    val label: String,
    val startHex: Long,
    val endHex: Long,
    val isLight: Boolean = false
) {
    OBSIDIAN("Obsidian", 0xFF0B0B0F, 0xFF14141D),
    AMOLED("OLED Puro", 0xFF000000, 0xFF050508),
    MIDNIGHT_INDIGO("Índigo Nocturno", 0xFF0E1538, 0xFF060812),
    CRIMSON_NEBULA("Nebulosa Carmesí", 0xFF2B0A16, 0xFF0B0910),
    CYBER_TEAL("Teal Cyber", 0xFF06242C, 0xFF070B10),
    AURORA_VIOLET("Aurora Violeta", 0xFF1E0B36, 0xFF090812),
    DAYLIGHT("Claro Nieve", 0xFFF5F6FA, 0xFFE9ECF5, isLight = true),
    CUSTOM_IMAGE("Foto Propia", 0xFF0B0B0F, 0xFF0B0F18),
    CUSTOM_VIDEO("Video Propio", 0xFF0B0B0F, 0xFF0B0B0F);

    companion object {
        fun fromName(name: String?): AppBackgroundPreset =
            entries.firstOrNull { it.name == name } ?: OBSIDIAN
    }
}

data class ModSettings(
    val adBlockEnabled: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val returnDislikeEnabled: Boolean = true,
    val hideShortsEnabled: Boolean = false,
    val hideCommentsEnabled: Boolean = false,
    val oledThemeEnabled: Boolean = true,
    val backgroundPlayEnabled: Boolean = true,
    val modAccentHex: Long = 0xFFFF2E4C,
    val forcedSpeed: Float = 1.0f,
    val customCssPatch: String = ""
)

data class SyncedYouTubeChannel(
    val name: String,
    val url: String,
    val avatarUrl: String
)

data class SyncedYouTubeAccount(
    val isSignedIn: Boolean = false,
    val accountName: String = "",
    val accountHandle: String = "",
    val avatarUrl: String = "",
    val channels: List<SyncedYouTubeChannel> = emptyList(),
    val lastSyncedAtMs: Long = 0L
)

data class UserPreferences(
    val offlineModeEnabled: Boolean = false,
    val autoplayNext: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val preferredSpeed: Float = 1.0f,
    val backgroundPreset: AppBackgroundPreset = AppBackgroundPreset.OBSIDIAN,
    val customBackgroundImagePath: String? = null,
    val customBackgroundVideoPath: String? = null,
    val backgroundDimAlpha: Float = 0.58f,
    val profileName: String = "Usuario YouMod",
    val profileHandle: String = "@youmod_user",
    val profileBio: String = "Streaming sin anuncios, SponsorBlock y fondo personalizado.",
    val profileAvatarPath: String? = null,
    val customLogoPath: String? = null,
    val customBrandName: String = "YouMod",
    val customBrandNameColorHex: Long? = null,
    val searchIconColorHex: Long? = null,
    val syncedYouTube: SyncedYouTubeAccount = SyncedYouTubeAccount(),
    val modSettings: ModSettings = ModSettings()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode_enabled")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val PLAYBACK_SPEED = floatPreferencesKey("preferred_playback_speed")

        val BG_PRESET = stringPreferencesKey("app_background_preset")
        val BG_IMAGE_PATH = stringPreferencesKey("app_background_image_path")
        val BG_VIDEO_PATH = stringPreferencesKey("app_background_video_path")
        val BG_DIM_ALPHA = floatPreferencesKey("app_background_dim_alpha")

        val MOD_ADBLOCK = booleanPreferencesKey("mod_adblock_enabled")
        val MOD_SPONSORBLOCK = booleanPreferencesKey("mod_sponsorblock_enabled")
        val MOD_RETURN_DISLIKE = booleanPreferencesKey("mod_return_dislike_enabled")
        val MOD_HIDE_SHORTS = booleanPreferencesKey("mod_hide_shorts_enabled")
        val MOD_HIDE_COMMENTS = booleanPreferencesKey("mod_hide_comments_enabled")
        val MOD_OLED_THEME = booleanPreferencesKey("mod_oled_theme_enabled")
        val MOD_BACKGROUND_PLAY = booleanPreferencesKey("mod_background_play_enabled")
        val MOD_ACCENT_HEX = longPreferencesKey("mod_accent_hex")
        val MOD_FORCED_SPEED = floatPreferencesKey("mod_forced_speed")
        val MOD_CUSTOM_CSS = stringPreferencesKey("mod_custom_css_patch")

        val PROFILE_NAME = stringPreferencesKey("user_profile_name")
        val PROFILE_HANDLE = stringPreferencesKey("user_profile_handle")
        val PROFILE_BIO = stringPreferencesKey("user_profile_bio")
        val PROFILE_AVATAR_PATH = stringPreferencesKey("user_profile_avatar_path")

        val CUSTOM_LOGO_PATH = stringPreferencesKey("custom_brand_logo_path")
        val CUSTOM_BRAND_NAME = stringPreferencesKey("custom_brand_name")
        val CUSTOM_BRAND_NAME_COLOR = longPreferencesKey("custom_brand_name_color_hex")
        val SEARCH_ICON_COLOR = longPreferencesKey("search_icon_color_hex")

        val YT_IS_SIGNED_IN = booleanPreferencesKey("yt_sync_signed_in")
        val YT_ACCOUNT_NAME = stringPreferencesKey("yt_sync_account_name")
        val YT_ACCOUNT_HANDLE = stringPreferencesKey("yt_sync_account_handle")
        val YT_AVATAR_URL = stringPreferencesKey("yt_sync_avatar_url")
        val YT_CHANNELS_JSON = stringPreferencesKey("yt_sync_channels_json")
        val YT_LAST_SYNCED_AT = longPreferencesKey("yt_sync_last_at")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            offlineModeEnabled = prefs[Keys.OFFLINE_MODE] ?: false,
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
            preferredSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            backgroundPreset = AppBackgroundPreset.fromName(prefs[Keys.BG_PRESET]),
            customBackgroundImagePath = prefs[Keys.BG_IMAGE_PATH],
            customBackgroundVideoPath = prefs[Keys.BG_VIDEO_PATH],
            backgroundDimAlpha = prefs[Keys.BG_DIM_ALPHA] ?: 0.58f,
            profileName = prefs[Keys.PROFILE_NAME] ?: "Usuario YouMod",
            profileHandle = prefs[Keys.PROFILE_HANDLE] ?: "@youmod_user",
            profileBio = prefs[Keys.PROFILE_BIO] ?: "Streaming sin anuncios, SponsorBlock y fondo personalizado.",
            profileAvatarPath = prefs[Keys.PROFILE_AVATAR_PATH],
            customLogoPath = prefs[Keys.CUSTOM_LOGO_PATH],
            customBrandName = prefs[Keys.CUSTOM_BRAND_NAME] ?: "YouMod",
            customBrandNameColorHex = prefs[Keys.CUSTOM_BRAND_NAME_COLOR],
            searchIconColorHex = prefs[Keys.SEARCH_ICON_COLOR],
            syncedYouTube = SyncedYouTubeAccount(
                isSignedIn = prefs[Keys.YT_IS_SIGNED_IN] ?: false,
                accountName = prefs[Keys.YT_ACCOUNT_NAME] ?: "",
                accountHandle = prefs[Keys.YT_ACCOUNT_HANDLE] ?: "",
                avatarUrl = prefs[Keys.YT_AVATAR_URL] ?: "",
                channels = decodeChannels(prefs[Keys.YT_CHANNELS_JSON]),
                lastSyncedAtMs = prefs[Keys.YT_LAST_SYNCED_AT] ?: 0L
            ),
            modSettings = ModSettings(
                adBlockEnabled = prefs[Keys.MOD_ADBLOCK] ?: true,
                sponsorBlockEnabled = prefs[Keys.MOD_SPONSORBLOCK] ?: true,
                returnDislikeEnabled = prefs[Keys.MOD_RETURN_DISLIKE] ?: true,
                hideShortsEnabled = prefs[Keys.MOD_HIDE_SHORTS] ?: false,
                hideCommentsEnabled = prefs[Keys.MOD_HIDE_COMMENTS] ?: false,
                oledThemeEnabled = prefs[Keys.MOD_OLED_THEME] ?: true,
                backgroundPlayEnabled = prefs[Keys.MOD_BACKGROUND_PLAY] ?: true,
                modAccentHex = prefs[Keys.MOD_ACCENT_HEX] ?: 0xFFFF2E4C,
                forcedSpeed = prefs[Keys.MOD_FORCED_SPEED] ?: 1.0f,
                customCssPatch = prefs[Keys.MOD_CUSTOM_CSS] ?: ""
            )
        )
    }

    suspend fun setOfflineModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setWifiOnlyDownloads(wifiOnly: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY] = wifiOnly }
    }

    suspend fun setPreferredSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setBackgroundPreset(preset: AppBackgroundPreset) {
        context.dataStore.edit { it[Keys.BG_PRESET] = preset.name }
    }

    suspend fun setCustomBackgroundImage(path: String?) {
        context.dataStore.edit { prefs ->
            if (path == null) {
                prefs.remove(Keys.BG_IMAGE_PATH)
                if (AppBackgroundPreset.fromName(prefs[Keys.BG_PRESET]) == AppBackgroundPreset.CUSTOM_IMAGE) {
                    prefs[Keys.BG_PRESET] = AppBackgroundPreset.OBSIDIAN.name
                }
            } else {
                prefs[Keys.BG_IMAGE_PATH] = path
                prefs[Keys.BG_PRESET] = AppBackgroundPreset.CUSTOM_IMAGE.name
            }
        }
    }

    suspend fun setCustomBackgroundVideo(path: String?) {
        context.dataStore.edit { prefs ->
            if (path == null) {
                prefs.remove(Keys.BG_VIDEO_PATH)
                if (AppBackgroundPreset.fromName(prefs[Keys.BG_PRESET]) == AppBackgroundPreset.CUSTOM_VIDEO) {
                    prefs[Keys.BG_PRESET] = AppBackgroundPreset.OBSIDIAN.name
                }
            } else {
                prefs[Keys.BG_VIDEO_PATH] = path
                prefs[Keys.BG_PRESET] = AppBackgroundPreset.CUSTOM_VIDEO.name
            }
        }
    }

    suspend fun setBackgroundDimAlpha(alpha: Float) {
        context.dataStore.edit { it[Keys.BG_DIM_ALPHA] = alpha.coerceIn(0.20f, 0.90f) }
    }

    suspend fun updateModSettings(transform: (ModSettings) -> ModSettings) {
        context.dataStore.edit { prefs ->
            val current = ModSettings(
                adBlockEnabled = prefs[Keys.MOD_ADBLOCK] ?: true,
                sponsorBlockEnabled = prefs[Keys.MOD_SPONSORBLOCK] ?: true,
                returnDislikeEnabled = prefs[Keys.MOD_RETURN_DISLIKE] ?: true,
                hideShortsEnabled = prefs[Keys.MOD_HIDE_SHORTS] ?: false,
                hideCommentsEnabled = prefs[Keys.MOD_HIDE_COMMENTS] ?: false,
                oledThemeEnabled = prefs[Keys.MOD_OLED_THEME] ?: true,
                backgroundPlayEnabled = prefs[Keys.MOD_BACKGROUND_PLAY] ?: true,
                modAccentHex = prefs[Keys.MOD_ACCENT_HEX] ?: 0xFFFF2E4C,
                forcedSpeed = prefs[Keys.MOD_FORCED_SPEED] ?: 1.0f,
                customCssPatch = prefs[Keys.MOD_CUSTOM_CSS] ?: ""
            )
            val updated = transform(current)
            prefs[Keys.MOD_ADBLOCK] = updated.adBlockEnabled
            prefs[Keys.MOD_SPONSORBLOCK] = updated.sponsorBlockEnabled
            prefs[Keys.MOD_RETURN_DISLIKE] = updated.returnDislikeEnabled
            prefs[Keys.MOD_HIDE_SHORTS] = updated.hideShortsEnabled
            prefs[Keys.MOD_HIDE_COMMENTS] = updated.hideCommentsEnabled
            prefs[Keys.MOD_OLED_THEME] = updated.oledThemeEnabled
            prefs[Keys.MOD_BACKGROUND_PLAY] = updated.backgroundPlayEnabled
            prefs[Keys.MOD_ACCENT_HEX] = updated.modAccentHex
            prefs[Keys.MOD_FORCED_SPEED] = updated.forcedSpeed
            prefs[Keys.MOD_CUSTOM_CSS] = updated.customCssPatch
        }
    }

    suspend fun updateUserProfile(name: String, handle: String, bio: String) {
        val cleanName = name.trim().ifBlank { "Usuario YouMod" }
        val rawHandle = handle.trim().ifBlank { "youmod_user" }
        val cleanHandle = if (rawHandle.startsWith("@")) rawHandle else "@$rawHandle"
        val cleanBio = bio.trim()
        context.dataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = cleanName
            prefs[Keys.PROFILE_HANDLE] = cleanHandle
            prefs[Keys.PROFILE_BIO] = cleanBio
        }
    }

    suspend fun setProfileAvatarPath(path: String?) {
        context.dataStore.edit { prefs ->
            if (path == null) {
                prefs.remove(Keys.PROFILE_AVATAR_PATH)
            } else {
                prefs[Keys.PROFILE_AVATAR_PATH] = path
            }
        }
    }

    suspend fun setCustomLogo(path: String?, brandName: String, brandNameColorHex: Long?) {
        context.dataStore.edit { prefs ->
            if (path == null) {
                prefs.remove(Keys.CUSTOM_LOGO_PATH)
            } else {
                prefs[Keys.CUSTOM_LOGO_PATH] = path
            }
            prefs[Keys.CUSTOM_BRAND_NAME] = brandName.trim()
            if (brandNameColorHex == null) {
                prefs.remove(Keys.CUSTOM_BRAND_NAME_COLOR)
            } else {
                prefs[Keys.CUSTOM_BRAND_NAME_COLOR] = brandNameColorHex
            }
        }
    }

    suspend fun setCustomBrandNameColor(colorHex: Long?) {
        context.dataStore.edit { prefs ->
            if (colorHex == null) {
                prefs.remove(Keys.CUSTOM_BRAND_NAME_COLOR)
            } else {
                prefs[Keys.CUSTOM_BRAND_NAME_COLOR] = colorHex
            }
        }
    }

    suspend fun setSearchIconColor(colorHex: Long?) {
        context.dataStore.edit { prefs ->
            if (colorHex == null) {
                prefs.remove(Keys.SEARCH_ICON_COLOR)
            } else {
                prefs[Keys.SEARCH_ICON_COLOR] = colorHex
            }
        }
    }

    suspend fun clearCustomLogo() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_LOGO_PATH)
            prefs.remove(Keys.CUSTOM_BRAND_NAME_COLOR)
            prefs[Keys.CUSTOM_BRAND_NAME] = "YouMod"
        }
    }

    suspend fun saveSyncedYouTubeAccount(
        isSignedIn: Boolean,
        name: String,
        handle: String,
        avatarUrl: String,
        channels: List<SyncedYouTubeChannel>
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.YT_IS_SIGNED_IN] = isSignedIn
            if (name.isNotBlank()) prefs[Keys.YT_ACCOUNT_NAME] = name.trim()
            if (handle.isNotBlank()) prefs[Keys.YT_ACCOUNT_HANDLE] = handle.trim()
            if (avatarUrl.isNotBlank()) prefs[Keys.YT_AVATAR_URL] = avatarUrl.trim()
            if (channels.isNotEmpty()) {
                prefs[Keys.YT_CHANNELS_JSON] = encodeChannels(channels)
            }
            prefs[Keys.YT_LAST_SYNCED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearSyncedYouTubeAccount() {
        context.dataStore.edit { prefs ->
            prefs[Keys.YT_IS_SIGNED_IN] = false
            prefs.remove(Keys.YT_ACCOUNT_NAME)
            prefs.remove(Keys.YT_ACCOUNT_HANDLE)
            prefs.remove(Keys.YT_AVATAR_URL)
            prefs.remove(Keys.YT_CHANNELS_JSON)
            prefs.remove(Keys.YT_LAST_SYNCED_AT)
        }
    }

    private fun encodeChannels(channels: List<SyncedYouTubeChannel>): String {
        val arr = JSONArray()
        channels.take(24).forEach { ch ->
            arr.put(
                JSONObject().apply {
                    put("name", ch.name)
                    put("url", ch.url)
                    put("avatar", ch.avatarUrl)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeChannels(raw: String?): List<SyncedYouTubeChannel> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val url = obj.optString("url").trim()
                    val avatar = obj.optString("avatar").trim()
                    if (name.isNotBlank() && url.isNotBlank()) {
                        add(SyncedYouTubeChannel(name = name, url = url, avatarUrl = avatar))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
