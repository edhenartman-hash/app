package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.radioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "retro_sigma_preferences"
)

data class SocialLinks(
    val whatsapp: String = "",
    val instagram: String = "",
    val facebook: String = "",
)

enum class SocialPlatform {
    WHATSAPP,
    INSTAGRAM,
    FACEBOOK,
}

class RadioPreferencesRepository(private val context: Context) {

    private object Keys {
        val WHATSAPP = stringPreferencesKey("whatsapp_link")
        val INSTAGRAM = stringPreferencesKey("instagram_link")
        val FACEBOOK = stringPreferencesKey("facebook_link")
        val VOLUME = floatPreferencesKey("player_volume")
    }

    val socialLinksFlow: Flow<SocialLinks> = context.radioDataStore.data.map { prefs ->
        SocialLinks(
            whatsapp = prefs[Keys.WHATSAPP] ?: "",
            instagram = prefs[Keys.INSTAGRAM] ?: "",
            facebook = prefs[Keys.FACEBOOK] ?: "",
        )
    }

    val volumeFlow: Flow<Float> = context.radioDataStore.data.map { prefs ->
        (prefs[Keys.VOLUME] ?: 1.0f).coerceIn(0f, 1f)
    }

    suspend fun saveSocialLinks(links: SocialLinks) {
        context.radioDataStore.edit { prefs ->
            prefs[Keys.WHATSAPP] = links.whatsapp.trim()
            prefs[Keys.INSTAGRAM] = links.instagram.trim()
            prefs[Keys.FACEBOOK] = links.facebook.trim()
        }
    }

    suspend fun saveVolume(volume: Float) {
        context.radioDataStore.edit { prefs ->
            prefs[Keys.VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    companion object {
        const val STREAM_URL = "http://cast5.midiazdx.com.br:6834/stream"
        const val STATION_NAME = "Retrô Sigma"

        fun resolveSocialUrl(platform: SocialPlatform, rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) {
                return when (platform) {
                    SocialPlatform.WHATSAPP -> "https://wa.me/"
                    SocialPlatform.INSTAGRAM -> "https://www.instagram.com/"
                    SocialPlatform.FACEBOOK -> "https://www.facebook.com/"
                }
            }

            if (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
            ) {
                return trimmed
            }

            return when (platform) {
                SocialPlatform.WHATSAPP -> {
                    val digits = trimmed.filter { it.isDigit() }
                    if (digits.isNotEmpty()) {
                        "https://wa.me/$digits"
                    } else {
                        "https://wa.me/"
                    }
                }
                SocialPlatform.INSTAGRAM -> {
                    val handle = trimmed.removePrefix("@").trim('/')
                    "https://www.instagram.com/$handle"
                }
                SocialPlatform.FACEBOOK -> {
                    val page = trimmed.removePrefix("@").trim('/')
                    "https://www.facebook.com/$page"
                }
            }
        }
    }
}
