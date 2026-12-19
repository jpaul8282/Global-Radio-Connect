package com.example.security

import java.net.URI

object UrlValidator {
    private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

    fun isSafeHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val trimmed = rawUrl.trim()
        if (trimmed.length > 500) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "https") return false
            val host = uri.host?.lowercase() ?: return false
            if (isPrivateOrLoopbackHost(host)) return false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeId(raw: String, fallback: String = "global_lounge"): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(64)
            .trim('_')
        return if (cleaned.isNotBlank() && ID_REGEX.matches(cleaned)) cleaned else fallback
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local")) return true
        if (host == "127.0.0.1" || host == "::1" || host == "0.0.0.0") return true
        if (host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) {
            return true
        }
        val parts = host.split(".")
        if (parts.size == 4 && parts[0] == "172") {
            val second = parts[1].toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }
}
