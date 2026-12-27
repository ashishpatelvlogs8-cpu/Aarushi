package com.example.device

import com.example.data.local.VoiceRoutineEntity
import com.example.data.preferences.AppLanguage
import com.example.security.SensitiveCommandClassifier
import com.example.security.SensitiveCommandMatch
import java.util.Locale
import java.util.UUID

enum class RoutineStepType {
    DEVICE_COMMAND,
    AI_QUERY,
}

data class RoutineStep(
    val id: String = UUID.randomUUID().toString(),
    val type: RoutineStepType,
    val commandText: String,
    val delayAfterMs: Long = 0L,
)

data class RoutineExecutionProgress(
    val routineId: Long,
    val routineName: String,
    val currentStepIndex: Int,
    val totalSteps: Int,
    val currentStepCommand: String,
    val currentStepType: RoutineStepType,
)

data class RoutinePresetStep(
    val label: String,
    val type: RoutineStepType,
    val commandText: String,
)

data class RoutineSeedSpec(
    val name: String,
    val triggerPhrase: String,
    val iconKey: String,
    val steps: List<RoutineStep>,
)

object RoutineEngineLogic {

    private val triggerPrefixes = listOf(
        "run routine ",
        "start routine ",
        "execute routine ",
        "launch routine ",
        "trigger routine ",
        "activate routine ",
        "run the routine ",
        "start the routine ",
        "run my ",
        "start my ",
        "activate ",
        "trigger ",
        "रूटीन चलाओ ",
        "रुटीन चलाओ ",
        "रूटीन शुरू करो ",
        "रुटीन शुरू करो ",
        "रूटीन ",
        "रुटीन ",
    )

    private val triggerSuffixes = listOf(
        " routine",
        " रूटीन",
        " रुटीन",
    )

    fun normalizeTrigger(raw: String): String {
        var text = raw.trim().lowercase(Locale.ROOT)
        text = text.replace(Regex("[.,!?।\"'`~:;]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        var strippedPrefix = true
        while (strippedPrefix) {
            strippedPrefix = false
            for (prefix in triggerPrefixes) {
                if (text.startsWith(prefix)) {
                    text = text.removePrefix(prefix).trim()
                    strippedPrefix = true
                    break
                }
            }
        }
        for (suffix in triggerSuffixes) {
            if (text.endsWith(suffix) && text.length > suffix.length + 1) {
                text = text.removeSuffix(suffix).trim()
                break
            }
        }
        return text
    }

    fun sanitizeTriggerPhrase(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .take(64)
    }

    fun findMatchingRoutine(
        utterance: String,
        routines: List<VoiceRoutineEntity>,
    ): VoiceRoutineEntity? {
        val cleanedUtterance = utterance.trim()
        if (cleanedUtterance.isBlank()) return null

        val normalizedInput = normalizeTrigger(cleanedUtterance)
        val rawLower = cleanedUtterance.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?।\"'`~:;]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val enabledRoutines = routines.filter { it.isEnabled }
        if (enabledRoutines.isEmpty()) return null

        // Pass 1: exact normalized match against trigger phrase
        val exactMatch = enabledRoutines.firstOrNull { routine ->
            val target = normalizeTrigger(routine.triggerPhrase)
            target.isNotEmpty() && (target == normalizedInput || target == rawLower)
        }
        if (exactMatch != null) return exactMatch

        // Pass 2: explicit "routine" invocation phrase containing trigger
        val mentionsRoutineKeyword = rawLower.contains("routine") ||
            rawLower.contains("रूटीन") ||
            rawLower.contains("रुटीन")
        if (mentionsRoutineKeyword) {
            return enabledRoutines
                .sortedByDescending { normalizeTrigger(it.triggerPhrase).length }
                .firstOrNull { routine ->
                    val target = normalizeTrigger(routine.triggerPhrase)
                    target.length >= 2 && normalizedInput.contains(target)
                }
        }
        return null
    }

    fun findSensitiveMatches(steps: List<RoutineStep>): List<SensitiveCommandMatch> {
        return steps
            .filter { it.type == RoutineStepType.DEVICE_COMMAND }
            .mapNotNull { SensitiveCommandClassifier.classify(it.commandText) }
            .distinctBy { it.category }
    }

    fun hasTriggerConflict(
        candidateTrigger: String,
        existingRoutines: List<VoiceRoutineEntity>,
        excludeRoutineId: Long?,
    ): Boolean {
        val normalizedCandidate = normalizeTrigger(candidateTrigger)
        if (normalizedCandidate.isBlank()) return false
        return existingRoutines.any { existing ->
            existing.id != excludeRoutineId &&
                normalizeTrigger(existing.triggerPhrase) == normalizedCandidate
        }
    }

    fun presetSteps(language: AppLanguage): List<RoutinePresetStep> {
        return if (language == AppLanguage.HINDI) {
            listOf(
                RoutinePresetStep("फ्लैशलाइट चालू", RoutineStepType.DEVICE_COMMAND, "फ्लैशलाइट चालू करो"),
                RoutinePresetStep("फ्लैशलाइट बंद", RoutineStepType.DEVICE_COMMAND, "फ्लैशलाइट बंद करो"),
                RoutinePresetStep("वॉल्यूम 80%", RoutineStepType.DEVICE_COMMAND, "वॉल्यूम 80% करो"),
                RoutinePresetStep("वॉल्यूम 30%", RoutineStepType.DEVICE_COMMAND, "वॉल्यूम 30% करो"),
                RoutinePresetStep("म्यूट करें", RoutineStepType.DEVICE_COMMAND, "म्यूट करो"),
                RoutinePresetStep("वाई-फ़ाई पैनल", RoutineStepType.DEVICE_COMMAND, "वाई-फ़ाई खोलो"),
                RoutinePresetStep("ब्लूटूथ", RoutineStepType.DEVICE_COMMAND, "ब्लूटूथ खोलो"),
                RoutinePresetStep("समय व तारीख", RoutineStepType.DEVICE_COMMAND, "अभी समय क्या है?"),
                RoutinePresetStep("सिस्टम स्टेटस", RoutineStepType.DEVICE_COMMAND, "सिस्टम स्टेटस"),
                RoutinePresetStep("25 मि टाइमर", RoutineStepType.DEVICE_COMMAND, "25 मिनट का टाइमर सेट करो"),
                RoutinePresetStep("दैनिक ब्रीफिंग", RoutineStepType.AI_QUERY, "मुझे आज के लिए एक संक्षिप्त JARVIS दैनिक ब्रीफिंग दो"),
                RoutinePresetStep("मौसम सलाह", RoutineStepType.AI_QUERY, "आज के मौसम और दिन की योजना पर संक्षिप्त सलाह दो"),
                RoutinePresetStep("फोकस मंत्र", RoutineStepType.AI_QUERY, "गहरे काम के लिए एक संक्षिप्त प्रेरणादायक मंत्र बताओ"),
                RoutinePresetStep("नोट्स सारांश", RoutineStepType.AI_QUERY, "मेरे हाल के सहेजे गए नोट्स का संक्षिप्त सारांश दो"),
            )
        } else {
            listOf(
                RoutinePresetStep("Flashlight On", RoutineStepType.DEVICE_COMMAND, "Turn on flashlight"),
                RoutinePresetStep("Flashlight Off", RoutineStepType.DEVICE_COMMAND, "Turn off flashlight"),
                RoutinePresetStep("Volume 80%", RoutineStepType.DEVICE_COMMAND, "Set volume to 80%"),
                RoutinePresetStep("Volume 30%", RoutineStepType.DEVICE_COMMAND, "Set volume to 30%"),
                RoutinePresetStep("Mute Audio", RoutineStepType.DEVICE_COMMAND, "Mute volume"),
                RoutinePresetStep("Wi-Fi Panel", RoutineStepType.DEVICE_COMMAND, "Toggle Wi-Fi"),
                RoutinePresetStep("Bluetooth", RoutineStepType.DEVICE_COMMAND, "Open Bluetooth settings"),
                RoutinePresetStep("Time & Date", RoutineStepType.DEVICE_COMMAND, "What time is it?"),
                RoutinePresetStep("System Status", RoutineStepType.DEVICE_COMMAND, "System status"),
                RoutinePresetStep("25m Timer", RoutineStepType.DEVICE_COMMAND, "Set a timer for 25 minutes"),
                RoutinePresetStep("Daily Briefing", RoutineStepType.AI_QUERY, "Give me a crisp JARVIS-style daily briefing"),
                RoutinePresetStep("Weather Advice", RoutineStepType.AI_QUERY, "What should I plan around for today's weather and comfort?"),
                RoutinePresetStep("Focus Mantra", RoutineStepType.AI_QUERY, "Give me one concise, motivating focus mantra before deep work"),
                RoutinePresetStep("Summarize Notes", RoutineStepType.AI_QUERY, "Summarize key priorities from my recent saved notes"),
            )
        }
    }

    fun defaultRoutines(language: AppLanguage): List<RoutineSeedSpec> {
        return if (language == AppLanguage.HINDI) {
            listOf(
                RoutineSeedSpec(
                    name = "सुबह की ब्रीफिंग",
                    triggerPhrase = "सुप्रभात",
                    iconKey = "weather",
                    steps = listOf(
                        RoutineStep("morning_1", RoutineStepType.DEVICE_COMMAND, "अभी समय क्या है?"),
                        RoutineStep("morning_2", RoutineStepType.DEVICE_COMMAND, "सिस्टम स्टेटस"),
                        RoutineStep("morning_3", RoutineStepType.AI_QUERY, "मुझे आज के लिए एक संक्षिप्त JARVIS दैनिक ब्रीफिंग दो"),
                    ),
                ),
                RoutineSeedSpec(
                    name = "डीप फोकस",
                    triggerPhrase = "फोकस मोड",
                    iconKey = "timer",
                    steps = listOf(
                        RoutineStep("focus_1", RoutineStepType.DEVICE_COMMAND, "म्यूट करो"),
                        RoutineStep("focus_2", RoutineStepType.DEVICE_COMMAND, "25 मिनट का टाइमर सेट करो"),
                        RoutineStep("focus_3", RoutineStepType.AI_QUERY, "गहरे काम के लिए एक संक्षिप्त प्रेरणादायक मंत्र बताओ"),
                    ),
                ),
                RoutineSeedSpec(
                    name = "नाइट चेक",
                    triggerPhrase = "नाइट मोड",
                    iconKey = "flashlight",
                    steps = listOf(
                        RoutineStep("night_1", RoutineStepType.DEVICE_COMMAND, "वॉल्यूम 30% करो"),
                        RoutineStep("night_2", RoutineStepType.DEVICE_COMMAND, "फ्लैशलाइट चालू करो"),
                        RoutineStep("night_3", RoutineStepType.DEVICE_COMMAND, "सिस्टम स्टेटस"),
                    ),
                ),
            )
        } else {
            listOf(
                RoutineSeedSpec(
                    name = "Morning Briefing",
                    triggerPhrase = "Good morning",
                    iconKey = "weather",
                    steps = listOf(
                        RoutineStep("morning_1", RoutineStepType.DEVICE_COMMAND, "What time is it?"),
                        RoutineStep("morning_2", RoutineStepType.DEVICE_COMMAND, "System status"),
                        RoutineStep("morning_3", RoutineStepType.AI_QUERY, "Give me a crisp JARVIS-style daily briefing"),
                    ),
                ),
                RoutineSeedSpec(
                    name = "Deep Focus",
                    triggerPhrase = "Focus mode",
                    iconKey = "timer",
                    steps = listOf(
                        RoutineStep("focus_1", RoutineStepType.DEVICE_COMMAND, "Mute volume"),
                        RoutineStep("focus_2", RoutineStepType.DEVICE_COMMAND, "Set a timer for 25 minutes"),
                        RoutineStep("focus_3", RoutineStepType.AI_QUERY, "Give me one concise, motivating focus mantra before deep work"),
                    ),
                ),
                RoutineSeedSpec(
                    name = "Night Check",
                    triggerPhrase = "Night mode",
                    iconKey = "flashlight",
                    steps = listOf(
                        RoutineStep("night_1", RoutineStepType.DEVICE_COMMAND, "Set volume to 30%"),
                        RoutineStep("night_2", RoutineStepType.DEVICE_COMMAND, "Turn on flashlight"),
                        RoutineStep("night_3", RoutineStepType.DEVICE_COMMAND, "System status"),
                    ),
                ),
            )
        }
    }

    fun encodeSteps(steps: List<RoutineStep>): String {
        val sb = StringBuilder("[")
        steps.forEachIndexed { index, step ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escapeJson(step.id)).append("\",")
            sb.append("\"type\":\"").append(step.type.name).append("\",")
            sb.append("\"commandText\":\"").append(escapeJson(step.commandText)).append("\",")
            sb.append("\"delayAfterMs\":").append(step.delayAfterMs.coerceIn(0L, 10_000L))
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeSteps(json: String): List<RoutineStep> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) return emptyList()
        val parser = MinimalJsonArrayParser(trimmed)
        return runCatching { parser.parseSteps() }.getOrDefault(emptyList())
    }

    private fun escapeJson(value: String): String {
        val out = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> out.append("\\\\")
                '"' -> out.append("\\\"")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private class MinimalJsonArrayParser(private val src: String) {
        private var pos = 0

        fun parseSteps(): List<RoutineStep> {
            val result = mutableListOf<RoutineStep>()
            skipWs()
            if (peek() != '[') return result
            pos++
            skipWs()
            if (peek() == ']') return result
            while (pos < src.length) {
                skipWs()
                if (peek() == '{') {
                    result.add(parseStepObject())
                }
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        break
                    }
                    else -> break
                }
            }
            return result
        }

        private fun parseStepObject(): RoutineStep {
            pos++ // '{'
            var id = UUID.randomUUID().toString()
            var type = RoutineStepType.DEVICE_COMMAND
            var commandText = ""
            var delayAfterMs = 0L

            skipWs()
            while (pos < src.length && peek() != '}') {
                val key = parseString()
                skipWs()
                if (peek() == ':') pos++
                skipWs()
                when (key) {
                    "id" -> id = parseString()
                    "type" -> {
                        val rawType = parseString()
                        type = runCatching { RoutineStepType.valueOf(rawType) }
                            .getOrDefault(RoutineStepType.DEVICE_COMMAND)
                    }
                    "commandText" -> commandText = parseString()
                    "delayAfterMs" -> delayAfterMs = parseLong().coerceIn(0L, 10_000L)
                    else -> skipValue()
                }
                skipWs()
                if (peek() == ',') {
                    pos++
                    skipWs()
                } else if (peek() != '}') {
                    break
                }
            }
            if (peek() == '}') pos++
            return RoutineStep(
                id = id.ifBlank { UUID.randomUUID().toString() },
                type = type,
                commandText = commandText,
                delayAfterMs = delayAfterMs,
            )
        }

        private fun parseString(): String {
            skipWs()
            if (peek() != '"') return ""
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) break
                        val esc = src[pos++]
                        when (esc) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= src.length) {
                                    val hex = src.substring(pos, pos + 4)
                                    val code = hex.toIntOrNull(16)
                                    if (code != null) {
                                        sb.append(code.toChar())
                                    }
                                    pos += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseLong(): Long {
            skipWs()
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && src[pos].isDigit()) {
                pos++
            }
            return src.substring(start, pos).toLongOrNull() ?: 0L
        }

        private fun skipValue() {
            skipWs()
            when (peek()) {
                '"' -> parseString()
                '{' -> {
                    pos++
                    var depth = 1
                    while (pos < src.length && depth > 0) {
                        val c = src[pos++]
                        if (c == '"') {
                            pos--
                            parseString()
                        } else if (c == '{') depth++
                        else if (c == '}') depth--
                    }
                }
                '[' -> {
                    pos++
                    var depth = 1
                    while (pos < src.length && depth > 0) {
                        val c = src[pos++]
                        if (c == '"') {
                            pos--
                            parseString()
                        } else if (c == '[') depth++
                        else if (c == ']') depth--
                    }
                }
                else -> {
                    while (pos < src.length && src[pos] !in charArrayOf(',', '}', ']')) {
                        pos++
                    }
                }
            }
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'
    }
}
