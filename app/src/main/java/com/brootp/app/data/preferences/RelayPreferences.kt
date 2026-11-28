package com.brootp.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bro_otp_prefs")

enum class FilterMode(val label: String, val description: String) {
    ALL("Forward All SMS", "Relay every incoming SMS immediately"),
    OTP_ONLY("OTP-Only Messages", "Relay only messages containing a detected verification code"),
    KEYWORD("Keyword Matched", "Relay messages matching any active keyword filter")
}

data class RelaySettings(
    val relayEnabled: Boolean = false,
    val simLabel: String = "SIM 1",
    val filterMode: FilterMode = FilterMode.ALL,
    val keywords: Set<String> = DEFAULT_KEYWORDS,
    val blockedSenders: Set<String> = emptySet(),
    val migratedChatId: String? = null,
    val deviceId: String = "",
    val isDeviceRevoked: Boolean = false,
    val adminUserId: String? = null,
    val adminPasswordHash: String? = null,
    val adminPasswordSalt: String? = null,
    val adminSecurityQuestion: String? = null,
    val adminSecurityAnswerHash: String? = null,
    val adminSecurityAnswerSalt: String? = null,
    val failedLoginAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
) {
    companion object {
        val DEFAULT_KEYWORDS = setOf("otp", "code", "verification", "pin", "2fa")
    }
}

class RelayPreferences(private val context: Context) {

    private object Keys {
        val RELAY_ENABLED = booleanPreferencesKey("relay_enabled")
        val SIM_LABEL = stringPreferencesKey("sim_label")
        val FILTER_MODE = stringPreferencesKey("filter_mode")
        val KEYWORDS = stringSetPreferencesKey("keywords")
        val BLOCKED_SENDERS = stringSetPreferencesKey("blocked_senders")
        val MIGRATED_CHAT_ID = stringPreferencesKey("migrated_chat_id")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DEVICE_REVOKED = booleanPreferencesKey("device_revoked")

        val ADMIN_USER_ID = stringPreferencesKey("admin_user_id")
        val ADMIN_PASSWORD_HASH = stringPreferencesKey("admin_password_hash")
        val ADMIN_PASSWORD_SALT = stringPreferencesKey("admin_password_salt")
        val ADMIN_SECURITY_QUESTION = stringPreferencesKey("admin_security_question")
        val ADMIN_SECURITY_ANSWER_HASH = stringPreferencesKey("admin_security_answer_hash")
        val ADMIN_SECURITY_ANSWER_SALT = stringPreferencesKey("admin_security_answer_salt")
        val FAILED_LOGIN_ATTEMPTS = intPreferencesKey("failed_login_attempts")
        val LOCKOUT_UNTIL_EPOCH_MS = longPreferencesKey("lockout_until_epoch_ms")
    }

    val settingsFlow: Flow<RelaySettings> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.FILTER_MODE]?.let { raw ->
            FilterMode.entries.firstOrNull { it.name == raw }
        } ?: FilterMode.ALL

        RelaySettings(
            relayEnabled = prefs[Keys.RELAY_ENABLED] ?: false,
            simLabel = prefs[Keys.SIM_LABEL] ?: "SIM 1",
            filterMode = mode,
            keywords = prefs[Keys.KEYWORDS] ?: RelaySettings.DEFAULT_KEYWORDS,
            blockedSenders = prefs[Keys.BLOCKED_SENDERS] ?: emptySet(),
            migratedChatId = prefs[Keys.MIGRATED_CHAT_ID],
            deviceId = prefs[Keys.DEVICE_ID] ?: "",
            isDeviceRevoked = prefs[Keys.DEVICE_REVOKED] ?: false,
            adminUserId = prefs[Keys.ADMIN_USER_ID],
            adminPasswordHash = prefs[Keys.ADMIN_PASSWORD_HASH],
            adminPasswordSalt = prefs[Keys.ADMIN_PASSWORD_SALT],
            adminSecurityQuestion = prefs[Keys.ADMIN_SECURITY_QUESTION],
            adminSecurityAnswerHash = prefs[Keys.ADMIN_SECURITY_ANSWER_HASH],
            adminSecurityAnswerSalt = prefs[Keys.ADMIN_SECURITY_ANSWER_SALT],
            failedLoginAttempts = prefs[Keys.FAILED_LOGIN_ATTEMPTS] ?: 0,
            lockoutUntilEpochMs = prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] ?: 0L
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.dataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = "BRO-${UUID.randomUUID().toString().take(8).uppercase()}"
        context.dataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun setRelayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RELAY_ENABLED] = enabled }
    }

    suspend fun setSimLabel(label: String) {
        val sanitized = label.trim().ifBlank { "SIM 1" }.take(28)
        context.dataStore.edit { it[Keys.SIM_LABEL] = sanitized }
    }

    suspend fun setFilterMode(mode: FilterMode) {
        context.dataStore.edit { it[Keys.FILTER_MODE] = mode.name }
    }

    suspend fun addKeyword(keyword: String) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.KEYWORDS] ?: RelaySettings.DEFAULT_KEYWORDS
            prefs[Keys.KEYWORDS] = current + normalized
        }
    }

    suspend fun removeKeyword(keyword: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.KEYWORDS] ?: RelaySettings.DEFAULT_KEYWORDS
            prefs[Keys.KEYWORDS] = current - keyword
        }
    }

    suspend fun addBlockedSender(sender: String) {
        val normalized = sender.trim()
        if (normalized.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_SENDERS] ?: emptySet()
            prefs[Keys.BLOCKED_SENDERS] = current + normalized
        }
    }

    suspend fun removeBlockedSender(sender: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_SENDERS] ?: emptySet()
            prefs[Keys.BLOCKED_SENDERS] = current - sender
        }
    }

    suspend fun setMigratedChatId(chatId: String) {
        context.dataStore.edit { it[Keys.MIGRATED_CHAT_ID] = chatId }
    }

    suspend fun setDeviceRevoked(revoked: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEVICE_REVOKED] = revoked
            if (revoked) {
                prefs[Keys.RELAY_ENABLED] = false
            }
        }
    }

    suspend fun saveAdminCredentials(
        userId: String,
        passwordHash: String,
        passwordSalt: String,
        securityQuestion: String,
        securityAnswerHash: String,
        securityAnswerSalt: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ADMIN_USER_ID] = userId.trim()
            prefs[Keys.ADMIN_PASSWORD_HASH] = passwordHash
            prefs[Keys.ADMIN_PASSWORD_SALT] = passwordSalt
            prefs[Keys.ADMIN_SECURITY_QUESTION] = securityQuestion.trim()
            prefs[Keys.ADMIN_SECURITY_ANSWER_HASH] = securityAnswerHash
            prefs[Keys.ADMIN_SECURITY_ANSWER_SALT] = securityAnswerSalt
            prefs[Keys.FAILED_LOGIN_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = 0L
        }
    }

    suspend fun recordFailedLoginAttempt(attempts: Int, lockoutUntilEpochMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_LOGIN_ATTEMPTS] = attempts
            prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = lockoutUntilEpochMs
        }
    }

    suspend fun resetLoginAttempts() {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_LOGIN_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = 0L
        }
    }
}
