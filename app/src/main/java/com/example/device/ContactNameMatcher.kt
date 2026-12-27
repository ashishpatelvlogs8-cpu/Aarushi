package com.example.device

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class ContactEntry(
    val displayName: String,
    val phoneNumber: String,
)

data class ContactMatchEvaluation(
    val bestMatch: ContactEntry?,
    val tiedCandidates: List<ContactEntry>,
)

/**
 * Bilingual Hindi (Devanagari) <-> Hinglish / English contact name matcher so voice commands
 * recognized in Devanagari (e.g., "राहुल", "आशीष पटेल", "मम्मी") match Latin phonebook entries
 * (e.g., "Rahul", "Ashish Patel", "Mummy") and vice versa.
 */
object ContactNameMatcher {

    private val relationshipAliases = mapOf(
        "mom" to listOf("mother", "maa", "ma", "mummy", "ammi", "mumma", "माँ", "मां", "मम्मी", "अम्मी"),
        "maa" to listOf("mom", "mother", "mummy", "माँ", "मां", "मम्मी"),
        "mummy" to listOf("mom", "mother", "maa", "mumma", "मम्मी", "माँ"),
        "dad" to listOf("father", "papa", "baba", "abbu", "पापा", "पिताजी", "डैड", "अब्बू"),
        "papa" to listOf("dad", "father", "baba", "पापा", "डैड", "पिताजी"),
        "bhai" to listOf("brother", "bhaiya", "bhaiyya", "bro", "भाई", "भैया"),
        "bhaiya" to listOf("brother", "bhai", "भैया", "भाई"),
        "didi" to listOf("sister", "di", "sis", "behen", "दीदी", "बहन"),
    )

    fun evaluate(queryName: String, contacts: List<ContactEntry>): ContactMatchEvaluation {
        val rawQuery = queryName.trim()
        if (rawQuery.isBlank() || contacts.isEmpty()) {
            return ContactMatchEvaluation(bestMatch = null, tiedCandidates = emptyList())
        }

        val deduplicated = contacts
            .filter { it.displayName.isNotBlank() && it.phoneNumber.isNotBlank() }
            .distinctBy { "${it.displayName.lowercase(Locale.ROOT)}|${normalizePhone(it.phoneNumber)}" }

        val queryForms = buildNormalizedForms(rawQuery)
        val scored = deduplicated.mapNotNull { entry ->
            val score = scoreMatch(queryForms, entry.displayName)
            if (score >= 0.62) entry to score else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) {
            return ContactMatchEvaluation(bestMatch = null, tiedCandidates = emptyList())
        }

        val topScore = scored.first().second
        val closeCompetitors = scored
            .filter { topScore - it.second <= 0.04 }
            .map { it.first }
            .distinctBy { it.displayName.lowercase(Locale.ROOT) }

        return if (closeCompetitors.size > 1 && topScore < 0.98) {
            ContactMatchEvaluation(
                bestMatch = null,
                tiedCandidates = closeCompetitors.take(4),
            )
        } else if (closeCompetitors.size > 1 && topScore >= 0.98) {
            // Multiple contacts share the exact same name; if identical display name, dial the primary entry
            ContactMatchEvaluation(
                bestMatch = scored.first().first,
                tiedCandidates = emptyList(),
            )
        } else {
            ContactMatchEvaluation(
                bestMatch = scored.first().first,
                tiedCandidates = emptyList(),
            )
        }
    }

    internal fun scoreMatch(queryForms: Set<String>, candidateDisplayName: String): Double {
        val candidateForms = buildNormalizedForms(candidateDisplayName)
        var best = 0.0

        for (q in queryForms) {
            for (c in candidateForms) {
                if (q.isBlank() || c.isBlank()) continue
                val score = when {
                    q == c -> 1.0
                    q.replace(" ", "") == c.replace(" ", "") -> 0.99
                    c.startsWith("$q ") || q.startsWith("$c ") -> 0.93
                    c.split(" ").any { it == q } -> 0.90
                    c.split(" ").any { token ->
                        token.length >= 3 && q.length >= 3 && similarity(token, q) >= 0.84
                    } -> {
                        val bestTokenSim = c.split(" ").maxOfOrNull { similarity(it, q) } ?: 0.0
                        0.72 + (bestTokenSim * 0.16)
                    }
                    else -> {
                        val sim = similarity(q, c)
                        val skeletonSim = similarity(consonantSkeleton(q), consonantSkeleton(c))
                        max(sim, skeletonSim * 0.92)
                    }
                }
                if (score > best) best = score
            }
        }
        return best
    }

    internal fun buildNormalizedForms(raw: String): Set<String> {
        val cleaned = raw
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return emptySet()

        val stripHonorifics = cleaned
            .split(" ")
            .filter { it !in setOf("ji", "जी", "sir", "madam", "bhaiya", "bhai") || cleaned.split(" ").size == 1 }
            .joinToString(" ")
            .trim()

        val forms = linkedSetOf(cleaned)
        if (stripHonorifics.isNotBlank()) forms.add(stripHonorifics)

        val baseList = forms.toList()
        for (form in baseList) {
            if (form.any { it in '\u0900'..'\u097F' }) {
                val roman = transliterateDevanagariToLatin(form)
                if (roman.isNotBlank()) forms.add(roman)
            }
            relationshipAliases[form]?.forEach { alias ->
                forms.add(alias)
                if (alias.any { it in '\u0900'..'\u097F' }) {
                    forms.add(transliterateDevanagariToLatin(alias))
                }
            }
        }
        return forms
    }

    /**
     * Converts Hindi Devanagari words into clean phonetic ASCII so e.g. "राहुल" -> "rahul",
     * "आशीष" -> "ashish", "अमित" -> "amit", "प्रिया" -> "priya".
     */
    internal fun transliterateDevanagariToLatin(input: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            val next = input.getOrNull(i + 1)

            when (ch) {
                'अ' -> out.append('a')
                'आ' -> out.append("aa")
                'इ', 'ई' -> out.append('i')
                'उ', 'ऊ' -> out.append('u')
                'ऋ' -> out.append("ri")
                'ए', 'ऐ' -> out.append('e')
                'ओ', 'औ' -> out.append('o')
                'ं', 'ँ' -> out.append('n')
                'ः' -> out.append('h')
                ' ' -> out.append(' ')
                in '\u0915'..'\u0939', in '\u0958'..'\u095F' -> {
                    val cons = consonantLatin(ch, next)
                    val step = if (next == '\u093C') 2 else 1
                    val afterCons = input.getOrNull(i + step)
                    out.append(cons)
                    when {
                        afterCons == '\u094D' -> {
                            // Halant suppresses inherent vowel 'a'
                            i += step + 1
                            continue
                        }
                        afterCons != null && isMatra(afterCons) -> {
                            out.append(matraLatin(afterCons))
                            i += step + 1
                            continue
                        }
                        else -> {
                            // Inherent 'a' unless at end of word
                            val isWordEnd = afterCons == null || afterCons == ' '
                            if (!isWordEnd) {
                                out.append('a')
                            }
                        }
                    }
                    i += step
                    continue
                }
                else -> {
                    if (ch in 'a'..'z' || ch in '0'..'9') {
                        out.append(ch)
                    }
                }
            }
            i++
        }
        return out.toString()
            .replace("aa", "a")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun consonantLatin(ch: Char, next: Char?): String {
        if (next == '\u093C') {
            when (ch) {
                'क' -> return "q"
                'ख' -> return "kh"
                'ग' -> return "gh"
                'ज' -> return "z"
                'फ' -> return "f"
                'ड' -> return "d"
                'ढ' -> return "dh"
            }
        }
        return when (ch) {
            'क', '\u0958' -> "k"
            'ख', '\u0959' -> "kh"
            'ग', '\u095A' -> "g"
            'घ' -> "gh"
            'ङ' -> "n"
            'च' -> "ch"
            'छ' -> "chh"
            'ज' -> "j"
            '\u095B' -> "z"
            'झ' -> "jh"
            'ञ' -> "n"
            'ट', 'त' -> "t"
            'ठ', 'थ' -> "th"
            'ड', 'द', '\u095C' -> "d"
            'ढ', 'ध', '\u095D' -> "dh"
            'ण', 'न' -> "n"
            'प' -> "p"
            'फ' -> "ph"
            '\u095E' -> "f"
            'ब' -> "b"
            'भ' -> "bh"
            'म' -> "m"
            'य', '\u095F' -> "y"
            'र' -> "r"
            'ल' -> "l"
            'व' -> "v"
            'श', 'ष' -> "sh"
            'स' -> "s"
            'ह' -> "h"
            else -> ""
        }
    }

    private fun isMatra(ch: Char): Boolean = ch in '\u093E'..'\u094C' || ch in '\u0962'..'\u0963'

    private fun matraLatin(ch: Char): String = when (ch) {
        'ा' -> "a"
        'ि', 'ी' -> "i"
        'ु', 'ू' -> "u"
        'ृ' -> "ri"
        'े', 'ै' -> "e"
        'ो', 'ौ' -> "o"
        else -> ""
    }

    private fun consonantSkeleton(s: String): String {
        return s.lowercase(Locale.ROOT)
            .replace("ph", "f")
            .replace("w", "v")
            .replace("oo", "u")
            .replace("ee", "i")
            .replace(Regex("[aeiou\\s]"), "")
    }

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dist = levenshtein(a, b)
        return (maxLen - dist).toDouble() / maxLen.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        val dp = IntArray(n + 1) { it }
        for (i in 1..m) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..n) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[n]
    }

    fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }
}
