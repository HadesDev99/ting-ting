package com.tuan.tingting.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tuan.tingting.speech.ChimeSound
import com.tuan.tingting.util.QuietHoursSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tingting_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class SettingsRepository(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data
        .catch { e ->
            if (e is IOException) {
                emit(emptyPreferences())
            } else {
                throw e
            }
        }
        .map { prefs ->
        AppSettings(
            isEnabled = prefs[KEY_IS_ENABLED] ?: true,
            playChime = prefs[KEY_PLAY_CHIME] ?: true,
            chimeSoundCode = prefs[KEY_CHIME_SOUND_CODE] ?: ChimeSound.TING_TING.code,
            customChimePath = prefs[KEY_CUSTOM_CHIME_PATH],
            customChimeName = prefs[KEY_CUSTOM_CHIME_NAME],
            readNote = prefs[KEY_READ_NOTE] ?: true,
            speechRate = prefs[KEY_SPEECH_RATE] ?: 1.0f,
            autoBoostVolume = prefs[KEY_AUTO_BOOST_VOLUME] ?: false,
            targetVolumePercent = prefs[KEY_TARGET_VOLUME_PERCENT] ?: 75,
            speechTemplate = prefs[KEY_SPEECH_TEMPLATE] ?: AppSettings.DEFAULT_TEMPLATE,
            outgoingTemplate = prefs[KEY_OUTGOING_TEMPLATE] ?: AppSettings.DEFAULT_OUTGOING_TEMPLATE,
            blockOtp = prefs[KEY_BLOCK_OTP] ?: true,
            pauseDuringCalls = prefs[KEY_PAUSE_DURING_CALLS] ?: true,
            quietHoursEnabled = prefs[KEY_QUIET_HOURS_ENABLED] ?: false,
            quietStartMinutes = prefs[KEY_QUIET_START_MINUTES]
                ?: QuietHoursSchedule.DEFAULT_START_MINUTES,
            quietEndMinutes = prefs[KEY_QUIET_END_MINUTES]
                ?: QuietHoursSchedule.DEFAULT_END_MINUTES,
            globalExcludeKeywords = prefs[KEY_GLOBAL_EXCLUDE_KEYWORDS]
                ?: AppSettings.DEFAULT_GLOBAL_EXCLUDE,
            keepForegroundService = prefs[KEY_KEEP_FOREGROUND_SERVICE] ?: true
        )
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_IS_ENABLED] = enabled }
    }

    suspend fun setPlayChime(playChime: Boolean) {
        context.settingsDataStore.edit { it[KEY_PLAY_CHIME] = playChime }
    }

    suspend fun setChimeSound(sound: ChimeSound) {
        context.settingsDataStore.edit { it[KEY_CHIME_SOUND_CODE] = sound.code }
    }

    suspend fun setCustomChime(path: String, name: String) {
        context.settingsDataStore.edit {
            it[KEY_CHIME_SOUND_CODE] = ChimeSound.CUSTOM.code
            it[KEY_CUSTOM_CHIME_PATH] = path
            it[KEY_CUSTOM_CHIME_NAME] = name
        }
    }

    suspend fun setReadNote(readNote: Boolean) {
        context.settingsDataStore.edit { it[KEY_READ_NOTE] = readNote }
    }

    suspend fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.5f)
        context.settingsDataStore.edit { it[KEY_SPEECH_RATE] = clamped }
    }

    suspend fun setAutoBoostVolume(autoBoost: Boolean) {
        context.settingsDataStore.edit { it[KEY_AUTO_BOOST_VOLUME] = autoBoost }
    }

    suspend fun setTargetVolumePercent(percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        context.settingsDataStore.edit { it[KEY_TARGET_VOLUME_PERCENT] = clamped }
    }

    suspend fun setSpeechTemplate(template: String) {
        context.settingsDataStore.edit {
            it[KEY_SPEECH_TEMPLATE] = template.ifBlank { AppSettings.DEFAULT_TEMPLATE }
        }
    }

    suspend fun setOutgoingTemplate(template: String) {
        context.settingsDataStore.edit {
            it[KEY_OUTGOING_TEMPLATE] = template.ifBlank { AppSettings.DEFAULT_OUTGOING_TEMPLATE }
        }
    }

    suspend fun setBlockOtp(blockOtp: Boolean) {
        context.settingsDataStore.edit { it[KEY_BLOCK_OTP] = blockOtp }
    }

    suspend fun setPauseDuringCalls(pause: Boolean) {
        context.settingsDataStore.edit { it[KEY_PAUSE_DURING_CALLS] = pause }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietHoursRange(startMinutes: Int, endMinutes: Int) {
        val safeStart = startMinutes.coerceIn(0, 1439)
        val safeEnd = endMinutes.coerceIn(0, 1439)
        context.settingsDataStore.edit {
            it[KEY_QUIET_START_MINUTES] = safeStart
            it[KEY_QUIET_END_MINUTES] = safeEnd
        }
    }

    suspend fun setGlobalExcludeKeywords(keywords: String) {
        context.settingsDataStore.edit { it[KEY_GLOBAL_EXCLUDE_KEYWORDS] = keywords.trim() }
    }

    suspend fun setKeepForegroundService(keep: Boolean) {
        context.settingsDataStore.edit { it[KEY_KEEP_FOREGROUND_SERVICE] = keep }
    }

    private companion object {
        val KEY_IS_ENABLED = booleanPreferencesKey("is_enabled")
        val KEY_PLAY_CHIME = booleanPreferencesKey("play_chime")
        val KEY_CHIME_SOUND_CODE = stringPreferencesKey("chime_sound_code")
        val KEY_CUSTOM_CHIME_PATH = stringPreferencesKey("custom_chime_path")
        val KEY_CUSTOM_CHIME_NAME = stringPreferencesKey("custom_chime_name")
        val KEY_READ_NOTE = booleanPreferencesKey("read_note")
        val KEY_SPEECH_RATE = floatPreferencesKey("speech_rate")
        val KEY_AUTO_BOOST_VOLUME = booleanPreferencesKey("auto_boost_volume")
        val KEY_TARGET_VOLUME_PERCENT = intPreferencesKey("target_volume_percent")
        val KEY_SPEECH_TEMPLATE = stringPreferencesKey("speech_template")
        val KEY_OUTGOING_TEMPLATE = stringPreferencesKey("outgoing_template")
        val KEY_BLOCK_OTP = booleanPreferencesKey("block_otp")
        val KEY_PAUSE_DURING_CALLS = booleanPreferencesKey("pause_during_calls")
        val KEY_QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val KEY_QUIET_START_MINUTES = intPreferencesKey("quiet_start_minutes")
        val KEY_QUIET_END_MINUTES = intPreferencesKey("quiet_end_minutes")
        val KEY_GLOBAL_EXCLUDE_KEYWORDS = stringPreferencesKey("global_exclude_keywords")
        val KEY_KEEP_FOREGROUND_SERVICE = booleanPreferencesKey("keep_foreground_service")
    }
}
