package com.securecall.offline.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.securecall.offline.model.AppLanguage
import com.securecall.offline.model.UserProfilePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "securecall_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val SELF_PHONE = stringPreferencesKey("self_phone")
        val HAS_ACCOUNT = booleanPreferencesKey("has_account")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val SHARE_PHONE = booleanPreferencesKey("share_phone_with_peers")
        val LANGUAGE = stringPreferencesKey("app_language")
        val BATTERY_OPT = booleanPreferencesKey("battery_optimization_mode")
        val RINGTONE = booleanPreferencesKey("ringtone_enabled")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val NOISE_SUPPRESSION = booleanPreferencesKey("noise_suppression_enabled")
        val DEFAULT_SPEAKER = booleanPreferencesKey("default_speaker_on")
    }

    val prefsFlow: Flow<UserProfilePrefs> = context.dataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code
        UserProfilePrefs(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            selfPhoneNumber = prefs[Keys.SELF_PHONE] ?: "",
            hasAccount = prefs[Keys.HAS_ACCOUNT] ?: false,
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            sharePhoneWithPeers = prefs[Keys.SHARE_PHONE] ?: false,
            language = if (langCode == AppLanguage.NE.code) AppLanguage.NE else AppLanguage.EN,
            batteryOptimizationMode = prefs[Keys.BATTERY_OPT] ?: false,
            ringtoneEnabled = prefs[Keys.RINGTONE] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            noiseSuppressionEnabled = prefs[Keys.NOISE_SUPPRESSION] ?: true,
            defaultSpeakerOn = prefs[Keys.DEFAULT_SPEAKER] ?: false
        )
    }

    suspend fun createOrUpdateAccount(fullName: String, phoneNumber: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = fullName.trim()
            prefs[Keys.SELF_PHONE] = phoneNumber.trim()
            prefs[Keys.HAS_ACCOUNT] = true
            prefs[Keys.IS_LOGGED_IN] = true
        }
    }

    suspend fun setLoggedIn(loggedIn: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = loggedIn
        }
    }

    suspend fun deleteAccount() {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = ""
            prefs[Keys.SELF_PHONE] = ""
            prefs[Keys.HAS_ACCOUNT] = false
            prefs[Keys.IS_LOGGED_IN] = false
            prefs[Keys.SHARE_PHONE] = false
        }
    }

    suspend fun setSharePhoneWithPeers(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHARE_PHONE] = enabled
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setBatteryOptimization(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BATTERY_OPT] = enabled
        }
    }

    suspend fun setRingtoneEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.RINGTONE] = enabled
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VIBRATION] = enabled
        }
    }

    suspend fun setNoiseSuppressionEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOISE_SUPPRESSION] = enabled
        }
    }

    suspend fun setDefaultSpeakerOn(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SPEAKER] = enabled
        }
    }
}
