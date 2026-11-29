package com.brootp.app.security

import android.util.Base64
import com.brootp.app.BuildConfig
import com.brootp.app.data.preferences.RelayPreferences
import com.brootp.app.data.preferences.RelaySettings
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class GeneratedAdminCredentials(
    val userId: String,
    val password: String,
    val securityQuestion: String,
    val securityAnswer: String
)

sealed interface AuthStepResult {
    data object Success : AuthStepResult
    data class Invalid(val remainingAttempts: Int) : AuthStepResult
    data class LockedOut(val remainingSeconds: Long) : AuthStepResult
    data object NotConfigured : AuthStepResult
}

class AdminAuthManager(private val preferences: RelayPreferences) {

    private val secureRandom = SecureRandom()

    private fun String.isConfiguredOverride(): Boolean {
        val trimmed = trim()
        return trimmed.isNotBlank() && trimmed != "UNCONFIGURED"
    }

    fun hasBuildTimeOverride(): Boolean {
        return BuildConfig.ADMIN_USER_ID.isConfiguredOverride() &&
            BuildConfig.ADMIN_PASSWORD.isConfiguredOverride() &&
            BuildConfig.ADMIN_SECURITY_QUESTION.isConfiguredOverride() &&
            BuildConfig.ADMIN_SECURITY_ANSWER.isConfiguredOverride()
    }

    fun isConfigured(settings: RelaySettings): Boolean {
        if (hasBuildTimeOverride()) return true
        return !settings.adminUserId.isNullOrBlank() &&
            !settings.adminPasswordHash.isNullOrBlank() &&
            !settings.adminPasswordSalt.isNullOrBlank() &&
            !settings.adminSecurityQuestion.isNullOrBlank() &&
            !settings.adminSecurityAnswerHash.isNullOrBlank() &&
            !settings.adminSecurityAnswerSalt.isNullOrBlank()
    }

    fun getSecurityQuestion(settings: RelaySettings): String {
        return if (hasBuildTimeOverride()) {
            BuildConfig.ADMIN_SECURITY_QUESTION
        } else {
            settings.adminSecurityQuestion.orEmpty()
        }
    }

    fun generateHighSecurityCredentials(): GeneratedAdminCredentials {
        val idSuffix = randomToken(length = 8, alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789")
        val password = randomToken(
            length = 16,
            alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#\$%^&*"
        )
        val recoveryCode = randomToken(length = 10, alphabet = "abcdefghjkmnpqrstuvwxyz23456789")
        return GeneratedAdminCredentials(
            userId = "ADMIN-$idSuffix",
            password = password,
            securityQuestion = "What is your device recovery passphrase?",
            securityAnswer = recoveryCode
        )
    }

    suspend fun setupInAppAdmin(
        userId: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String
    ) {
        val passwordSalt = generateSalt()
        val passwordHash = pbkdf2Hash(password.trim(), passwordSalt)
        val answerSalt = generateSalt()
        val answerHash = pbkdf2Hash(normalizeAnswer(securityAnswer), answerSalt)

        preferences.saveAdminCredentials(
            userId = userId.trim(),
            passwordHash = passwordHash,
            passwordSalt = passwordSalt,
            securityQuestion = securityQuestion.trim(),
            securityAnswerHash = answerHash,
            securityAnswerSalt = answerSalt
        )
    }

    suspend fun verifyStepOne(userIdInput: String, passwordInput: String): AuthStepResult {
        val settings = preferences.settingsFlow.first()
        if (!isConfigured(settings)) return AuthStepResult.NotConfigured

        val now = System.currentTimeMillis()
        if (settings.lockoutUntilEpochMs > now) {
            val remainingSec = ((settings.lockoutUntilEpochMs - now) + 999L) / 1000L
            return AuthStepResult.LockedOut(remainingSec)
        }

        val matches = if (hasBuildTimeOverride()) {
            constantTimeEquals(userIdInput.trim(), BuildConfig.ADMIN_USER_ID.trim()) &&
                constantTimeEquals(passwordInput, BuildConfig.ADMIN_PASSWORD)
        } else {
            val storedId = settings.adminUserId.orEmpty()
            val storedHash = settings.adminPasswordHash.orEmpty()
            val storedSalt = settings.adminPasswordSalt.orEmpty()
            val candidateHash = pbkdf2Hash(passwordInput.trim(), storedSalt)
            constantTimeEquals(userIdInput.trim(), storedId) &&
                constantTimeBase64Equals(candidateHash, storedHash)
        }

        return if (matches) {
            preferences.resetLoginAttempts()
            AuthStepResult.Success
        } else {
            val previousAttempts = if (settings.lockoutUntilEpochMs in 1L..now) 0 else settings.failedLoginAttempts
            val nextAttempts = previousAttempts + 1
            if (nextAttempts >= MAX_ATTEMPTS) {
                val lockUntil = now + LOCKOUT_DURATION_MS
                preferences.recordFailedLoginAttempt(nextAttempts, lockUntil)
                AuthStepResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                preferences.recordFailedLoginAttempt(nextAttempts, 0L)
                AuthStepResult.Invalid(MAX_ATTEMPTS - nextAttempts)
            }
        }
    }

    suspend fun verifyStepTwo(answerInput: String): AuthStepResult {
        val settings = preferences.settingsFlow.first()
        if (!isConfigured(settings)) return AuthStepResult.NotConfigured

        val matches = if (hasBuildTimeOverride()) {
            constantTimeEquals(
                normalizeAnswer(answerInput),
                normalizeAnswer(BuildConfig.ADMIN_SECURITY_ANSWER)
            )
        } else {
            val storedHash = settings.adminSecurityAnswerHash.orEmpty()
            val storedSalt = settings.adminSecurityAnswerSalt.orEmpty()
            val candidateHash = pbkdf2Hash(normalizeAnswer(answerInput), storedSalt)
            constantTimeBase64Equals(candidateHash, storedHash)
        }

        return if (matches) {
            AuthStepResult.Success
        } else {
            AuthStepResult.Invalid(remainingAttempts = 1)
        }
    }

    private fun normalizeAnswer(raw: String): String = raw.trim().lowercase()

    private fun generateSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    private fun pbkdf2Hash(secret: String, base64Salt: String): String {
        val salt = Base64.decode(base64Salt, Base64.NO_WRAP)
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(derived, Base64.NO_WRAP)
    }

    private fun constantTimeBase64Equals(a: String, b: String): Boolean {
        return try {
            val bytesA = Base64.decode(a, Base64.NO_WRAP)
            val bytesB = Base64.decode(b, Base64.NO_WRAP)
            bytesA.isNotEmpty() && MessageDigest.isEqual(bytesA, bytesB)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }

    private fun randomToken(length: Int, alphabet: String): String {
        return buildString(length) {
            repeat(length) {
                append(alphabet[secureRandom.nextInt(alphabet.length)])
            }
        }
    }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L
        private const val SALT_BYTES = 16
        private const val PBKDF2_ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
    }
}
