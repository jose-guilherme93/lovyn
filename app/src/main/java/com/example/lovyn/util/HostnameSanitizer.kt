package com.example.lovyn.util

object HostnameSanitizer {

    private val MAX_LENGTH = 63
    private val VALID_CHARS = Regex("[^a-z0-9-]")

    data class SanitizedResult(
        val hostname: String,
        val wasSanitized: Boolean,
        val originalInput: String
    )

    fun sanitize(input: String): SanitizedResult {
        val trimmed = input.trim()
        val originalForComparison = trimmed

        val lowered = trimmed.lowercase()
        val replaced = lowered.replace(VALID_CHARS, "-")
        val collapsed = replaced.replace(Regex("-{2,}"), "-")
        val trimmedDashes = collapsed.trim('-')
        val truncated = trimmedDashes.take(MAX_LENGTH)

        val result = if (truncated.isEmpty()) generateDefault() else truncated

        return SanitizedResult(
            hostname = result,
            wasSanitized = result != originalForComparison.lowercase().replace(VALID_CHARS, "-").replace(Regex("-{2,}"), "-").trim('-').take(MAX_LENGTH),
            originalInput = input
        )
    }

    fun sanitizeSimple(input: String): String {
        return sanitize(input).hostname
    }

    fun generateDefault(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val random = (1..4).map { chars.random() }.joinToString("")
        return "lovyn-$random"
    }
}
