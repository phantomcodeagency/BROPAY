package com.brootp.app.domain

import com.brootp.app.data.preferences.FilterMode
import com.brootp.app.data.preferences.RelaySettings

object OtpExtractor {

    private val contextOtpRegex = Regex(
        pattern = """(?i)(?:otp|code|pin|verification|verify|passcode|2fa|auth|login|confirm|token|secret)[\s:is#-]*([A-Z0-9]{4,8}|[0-9]{4,8})"""
    )
    private val trailingContextOtpRegex = Regex(
        pattern = """(?i)\b([0-9]{4,8})\b[\s\S]{0,24}(?:is your|verification|otp|code|pin|passcode|expires)"""
    )
    private val standaloneDigitsRegex = Regex("""\b([0-9]{4,8})\b""")

    fun extractOtp(body: String): String? {
        contextOtpRegex.find(body)?.groupValues?.getOrNull(1)?.let { candidate ->
            if (candidate.any { it.isDigit() }) return candidate
        }
        trailingContextOtpRegex.find(body)?.groupValues?.getOrNull(1)?.let { return it }

        val digitMatches = standaloneDigitsRegex.findAll(body).map { it.groupValues[1] }.toList()
        if (digitMatches.size == 1) {
            val code = digitMatches.first()
            val asInt = code.toIntOrNull()
            if (asInt == null || asInt !in 1900..2100) {
                return code
            }
        }
        return null
    }

    fun shouldForward(
        sender: String,
        body: String,
        extractedOtp: String?,
        settings: RelaySettings
    ): Boolean {
        val senderNormalized = sender.trim().lowercase()
        val isBlocked = settings.blockedSenders.any { blocked ->
            val b = blocked.trim().lowercase()
            b.isNotEmpty() && (senderNormalized == b || senderNormalized.contains(b))
        }
        if (isBlocked) return false

        return when (settings.filterMode) {
            FilterMode.ALL -> true
            FilterMode.OTP_ONLY -> extractedOtp != null
            FilterMode.KEYWORD -> {
                val lowerBody = body.lowercase()
                settings.keywords.any { kw ->
                    kw.isNotBlank() && lowerBody.contains(kw.lowercase())
                }
            }
        }
    }
}
