package com.example.voice

sealed interface WakeWordMatchResult {
    data object NoMatch : WakeWordMatchResult
    data class WakeOnly(val matchedPhrase: String) : WakeWordMatchResult
    data class WakeWithCommand(val matchedPhrase: String, val command: String) : WakeWordMatchResult
}

object WakeWordMatcher {
    private val defaultArushiTriggers = setOf(
        "hey arushi",
        "hay arushi",
        "hey aarushi",
        "hey arooshi",
        "hey arusi",
        "हे अरुशी",
        "हे आरुशी",
        "हे आरुसी",
        "हे आरुषी",
    )

    private val defaultArushiAliases = listOf(
        "hey arushi",
        "hey aarushi",
        "hey arooshi",
        "hey arusi",
        "hey rushi",
        "hay arushi",
        "hey sushi",
        "a arushi",
        "हे अरुशी",
        "हे आरुशी",
        "हे आरुसी",
        "हे आरुषी",
        "हे अरुशि",
        "ओके आरुसी",
        "ओके आरुशी",
        "ओके अरुशी",
        "अरे अरुशी",
        "अरे आरुसी",
        "अरे आरुशी",
        "सुनो अरुशी",
        "सुनो आरुसी",
        "सुनो आरुशी",
        "आरुसी",
        "आरुशी",
        "आरुषी",
        "अरुशी",
        "अरुषि",
        "आर्शी",
        "arushi",
        "aarushi",
        "arooshi",
        "arusi",
    )

    private val okArushiTriggers = setOf(
        "ok arushi",
        "okay arushi",
        "ओके अरुशी",
        "ओके आरुशी",
        "ओके आरुसी",
    )

    private val okArushiAliases = listOf(
        "ok arushi",
        "okay arushi",
        "ok aarushi",
        "okay aarushi",
        "ok arooshi",
        "okay arooshi",
        "ok arusi",
        "okay arusi",
        "ओके अरुशी",
        "ओके आरुशी",
        "ओके आरुसी",
        "ओके आरुषी",
    )

    private val directArushiAliases = listOf(
        "arushi",
        "aarushi",
        "arooshi",
        "arusi",
        "अरुशी",
        "आरुशी",
        "आरुसी",
        "आरुषी",
        "अरुषि",
        "आर्शी",
    )

    private val bareNameSet = directArushiAliases.toSet()

    const val MAX_PHRASE_LENGTH = 40

    private val leadingWakeFillers = setOf(
        "",
        "hey",
        "hay",
        "ok",
        "okay",
        "हे",
        "ओके",
        "अरे",
        "सुनो",
    )

    fun sanitizePhrase(raw: String): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ").take(MAX_PHRASE_LENGTH).trim()
        val alphanumericCount = collapsed.count { it.isLetterOrDigit() }
        return if (alphanumericCount >= 2) collapsed else ""
    }

    fun match(transcript: String, configuredWakeWord: String): WakeWordMatchResult {
        return matchInternal(
            transcript = transcript,
            configuredWakeWord = configuredWakeWord,
            leadingOnly = false,
        )
    }

    /**
     * Used when the user speaks directly into an already-active foreground mic session.
     * Matches only when the wake word opens the utterance (optionally after a brief greeting
     * like "Hey" or "OK"), avoiding false matches when the keyword appears mid-sentence.
     */
    fun extractForegroundVoiceCommand(
        transcript: String,
        configuredWakeWord: String,
    ): WakeWordMatchResult {
        return matchInternal(
            transcript = transcript,
            configuredWakeWord = configuredWakeWord,
            leadingOnly = true,
        )
    }

    private fun matchInternal(
        transcript: String,
        configuredWakeWord: String,
        leadingOnly: Boolean,
    ): WakeWordMatchResult {
        val cleaned = normalizeText(transcript)
        if (cleaned.isBlank()) return WakeWordMatchResult.NoMatch

        val targetNormalized = normalizeText(configuredWakeWord)
        if (targetNormalized.isBlank()) return WakeWordMatchResult.NoMatch

        val customBareTail = extractPrefixedCustomTail(targetNormalized)
        val candidates = buildCandidates(targetNormalized, customBareTail)

        for (candidate in candidates) {
            val idx = findWordBoundaryMatch(cleaned, candidate)
            if (idx >= 0) {
                val isBareNameInPrefixedTrigger = (candidate in bareNameSet && targetNormalized !in bareNameSet) ||
                    (customBareTail != null && candidate == customBareTail)
                if (isBareNameInPrefixedTrigger && idx > 0) {
                    // Do not break mid-sentence phrases like "who made arushi" or "tell me about nova"
                    continue
                }
                if (leadingOnly) {
                    val leadingText = cleaned.substring(0, idx).trim()
                    if (leadingText !in leadingWakeFillers) {
                        continue
                    }
                }
                val remainder = cleaned.substring(idx + candidate.length).trim()
                val isBareCandidate = candidate in bareNameSet || (customBareTail != null && candidate == customBareTail) ||
                    targetNormalized == candidate
                val followedByPostposition = isBareCandidate && idx == 0 &&
                    Regex("^(को|ने|का|की|के|से|में|पर|is|was)(\\s|$)").containsMatchIn(remainder)
                if (followedByPostposition) {
                    return WakeWordMatchResult.WakeWithCommand(
                        matchedPhrase = configuredWakeWord,
                        command = cleaned,
                    )
                }
                return if (remainder.isBlank()) {
                    WakeWordMatchResult.WakeOnly(matchedPhrase = configuredWakeWord)
                } else {
                    WakeWordMatchResult.WakeWithCommand(
                        matchedPhrase = configuredWakeWord,
                        command = remainder,
                    )
                }
            }
        }
        return WakeWordMatchResult.NoMatch
    }

    private fun extractPrefixedCustomTail(targetNormalized: String): String? {
        if (targetNormalized in defaultArushiTriggers ||
            targetNormalized in okArushiTriggers ||
            targetNormalized in directArushiAliases
        ) {
            return null
        }
        val tail = when {
            targetNormalized.startsWith("hey ") -> targetNormalized.removePrefix("hey ").trim()
            targetNormalized.startsWith("hay ") -> targetNormalized.removePrefix("hay ").trim()
            targetNormalized.startsWith("ok ") -> targetNormalized.removePrefix("ok ").trim()
            targetNormalized.startsWith("okay ") -> targetNormalized.removePrefix("okay ").trim()
            targetNormalized.startsWith("हे ") -> targetNormalized.removePrefix("हे ").trim()
            targetNormalized.startsWith("ओके ") -> targetNormalized.removePrefix("ओके ").trim()
            else -> null
        }
        return tail?.takeIf { candidate -> candidate.count { it.isLetterOrDigit() } >= 2 }
    }

    private fun buildCandidates(targetNormalized: String, customBareTail: String?): List<String> {
        return when {
            targetNormalized in defaultArushiTriggers ->
                (listOf(targetNormalized) + defaultArushiAliases).distinct()
            targetNormalized in okArushiTriggers ->
                (listOf(targetNormalized) + okArushiAliases).distinct()
            targetNormalized in directArushiAliases ->
                (listOf(targetNormalized) + directArushiAliases).distinct()
            else -> buildCustomCandidates(targetNormalized, customBareTail)
        }
    }

    private fun buildCustomCandidates(targetNormalized: String, customBareTail: String?): List<String> {
        val variants = linkedSetOf(targetNormalized)
        when {
            targetNormalized.startsWith("hey ") -> {
                val tail = targetNormalized.removePrefix("hey ").trim()
                if (tail.isNotBlank()) {
                    variants.add("hay $tail")
                    variants.add("ok $tail")
                    variants.add("okay $tail")
                }
            }
            targetNormalized.startsWith("ok ") -> {
                val tail = targetNormalized.removePrefix("ok ").trim()
                if (tail.isNotBlank()) {
                    variants.add("okay $tail")
                    variants.add("hey $tail")
                }
            }
            targetNormalized.startsWith("okay ") -> {
                val tail = targetNormalized.removePrefix("okay ").trim()
                if (tail.isNotBlank()) {
                    variants.add("ok $tail")
                    variants.add("hey $tail")
                }
            }
        }
        if (customBareTail != null) {
            variants.add(customBareTail)
        }
        return variants.toList()
    }

    private fun normalizeText(raw: String): String {
        return raw
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun findWordBoundaryMatch(text: String, candidate: String): Int {
        if (candidate.isBlank()) return -1
        val regex = Regex("(^|\\s)${Regex.escape(candidate)}(\\s|$)")
        val match = regex.find(text) ?: return -1
        val leadingSpaceOffset = if (match.value.startsWith(" ")) 1 else 0
        return match.range.first + leadingSpaceOffset
    }
}
