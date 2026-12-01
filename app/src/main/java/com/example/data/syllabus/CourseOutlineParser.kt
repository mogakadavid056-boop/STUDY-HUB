package com.example.data.syllabus

import com.example.data.academic.UnitTopicEntity
import com.example.data.config.AiConfig

data class ParsedTopicDraft(
    val title: String,
    val sequenceOrder: Int,
    val outlineNotes: String = "",
    val subtopics: List<String> = emptyList()
)

data class ParsedCourseOutline(
    val unitCode: String = "",
    val officialTitle: String = "",
    val lecturerName: String = "",
    val lecturerContact: String = "",
    val creditHours: Double? = null,
    val description: String = "",
    val learningOutcomes: String = "",
    val topics: List<ParsedTopicDraft> = emptyList()
)

/**
 * Deterministic parser for official university course outlines and syllabi.
 * Extracts only fields explicitly present in the provided document text; never invents
 * unit codes, lecturer names, or syllabus topics.
 */
object CourseOutlineParser {

    private val unitCodeRegex = Regex("""\b([A-Z]{2,5}[\s\-]?\d{3,4}[A-Z]?)\b""")
    private val creditRegex = Regex("""(?i)(?:credit\s*(?:hours?|units?|factors?)|CFs?)\s*[:\-]?\s*(\d+(?:\.\d+)?)""")
    private val subtopicRegex = Regex("""^(?:\d+\.\d+(?:\.\d+)*|[a-z]\)|[•\-–*])\s+(.+)$""")
    private val mainTopicRegex = Regex("""^(?:(?:week|topic|unit|module|lecture)\s*\d+\s*[:.\-–]?\s*|\d+[.)]\s+)(.+)$""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String): ParsedCourseOutline {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return ParsedCourseOutline()

        var unitCode = ""
        var officialTitle = ""
        var lecturerName = ""
        var lecturerContact = ""
        var creditHours: Double? = null
        val outcomes = mutableListOf<String>()
        val descriptionLines = mutableListOf<String>()
        val topics = mutableListOf<ParsedTopicDraft>()

        var section = "HEADER"
        var currentTopicTitle: String? = null
        val currentTopicNotes = mutableListOf<String>()
        val currentSubtopics = mutableListOf<String>()

        fun flushCurrentTopic() {
            val title = currentTopicTitle?.trim().orEmpty()
            if (title.isNotEmpty()) {
                topics.add(
                    ParsedTopicDraft(
                        title = title,
                        sequenceOrder = topics.size + 1,
                        outlineNotes = currentTopicNotes.joinToString("\n").trim(),
                        subtopics = currentSubtopics.toList()
                    )
                )
            }
            currentTopicTitle = null
            currentTopicNotes.clear()
            currentSubtopics.clear()
        }

        for (line in lines) {
            val lower = line.lowercase()

            // Header metadata detection
            if (unitCode.isEmpty()) {
                val codeMatch = unitCodeRegex.find(line)
                if (codeMatch != null && (lower.contains("code") || lower.contains("unit") || lower.contains("course") || line.length <= 90)) {
                    unitCode = codeMatch.groupValues[1].replace(Regex("\\s+"), " ").trim()
                    if (officialTitle.isEmpty()) {
                        val remainder = line.substringAfter(codeMatch.value).trim(' ', ':', '-', '–', '|')
                        if (remainder.length >= 4 && !remainder.lowercase().startsWith("credit")) {
                            officialTitle = remainder
                        }
                    }
                }
            }

            if (creditHours == null) {
                creditRegex.find(line)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                    creditHours = it
                }
            }

            if (lecturerName.isEmpty() && (lower.startsWith("lecturer") || lower.startsWith("instructor") || lower.startsWith("facilitator"))) {
                lecturerName = line.substringAfter(":", line.substringAfter("-", "")).trim()
                continue
            }

            if (lecturerContact.isEmpty() && (lower.contains("@") || lower.startsWith("email") || lower.startsWith("contact") || lower.startsWith("office"))) {
                lecturerContact = line.substringAfter(":", line).trim()
                continue
            }

            if (lower.startsWith("course title") || lower.startsWith("unit title") || lower.startsWith("unit name")) {
                val parsed = line.substringAfter(":", "").trim()
                if (parsed.isNotEmpty()) officialTitle = parsed
                continue
            }

            // Section transitions
            when {
                lower.contains("learning outcome") || lower.contains("course objective") || lower.contains("expected outcomes") -> {
                    flushCurrentTopic()
                    section = "OUTCOMES"
                    continue
                }
                lower.contains("course description") || lower.contains("course purpose") || lower.contains("unit description") -> {
                    flushCurrentTopic()
                    section = "DESCRIPTION"
                    continue
                }
                lower.contains("course content") || lower.contains("course outline") || lower.contains("weekly schedule") || lower.contains("topics") -> {
                    flushCurrentTopic()
                    section = "TOPICS"
                    continue
                }
                lower.contains("assessment") || lower.contains("evaluation") || lower.contains("reference") || lower.contains("reading list") -> {
                    flushCurrentTopic()
                    section = "OTHER"
                    continue
                }
            }

            when (section) {
                "OUTCOMES" -> outcomes.add(line.trimStart('-', '*', '•', ' '))
                "DESCRIPTION" -> descriptionLines.add(line)
                "TOPICS" -> {
                    val mainMatch = mainTopicRegex.find(line)
                    val subMatch = subtopicRegex.find(line)
                    when {
                        subMatch != null && currentTopicTitle != null -> {
                            currentSubtopics.add(subMatch.groupValues[1].trim())
                        }
                        mainMatch != null -> {
                            flushCurrentTopic()
                            currentTopicTitle = mainMatch.groupValues[1].trim()
                        }
                        currentTopicTitle != null && line.length > 10 -> {
                            currentTopicNotes.add(line)
                        }
                        line.length in 4..100 -> {
                            flushCurrentTopic()
                            currentTopicTitle = line.trimStart('-', '*', '•', ' ')
                        }
                    }
                }
                else -> {
                    // Fallback: catch numbered/weekly topics even when no "Topics" header was included
                    val mainMatch = mainTopicRegex.find(line)
                    val subMatch = subtopicRegex.find(line)
                    if (mainMatch != null && !lower.contains("mark") && !lower.contains("cat")) {
                        flushCurrentTopic()
                        section = "TOPICS"
                        currentTopicTitle = mainMatch.groupValues[1].trim()
                    } else if (subMatch != null && currentTopicTitle != null) {
                        currentSubtopics.add(subMatch.groupValues[1].trim())
                    }
                }
            }
        }
        flushCurrentTopic()

        return ParsedCourseOutline(
            unitCode = unitCode,
            officialTitle = officialTitle,
            lecturerName = lecturerName,
            lecturerContact = lecturerContact,
            creditHours = creditHours,
            description = descriptionLines.joinToString(" ").trim(),
            learningOutcomes = outcomes.joinToString("\n") { "• $it" },
            topics = topics
        )
    }

    fun toTopicEntities(unitId: Long, parsed: ParsedCourseOutline): List<UnitTopicEntity> {
        val now = System.currentTimeMillis()
        return parsed.topics.map { draft ->
            UnitTopicEntity(
                unitId = unitId,
                parentTopicId = null,
                sequenceOrder = draft.sequenceOrder,
                title = draft.title,
                officialOutlineNotes = buildString {
                    if (draft.outlineNotes.isNotBlank()) append(draft.outlineNotes)
                    if (draft.subtopics.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append(draft.subtopics.joinToString("\n") { "• $it" })
                    }
                },
                sourceAuthority = AiConfig.SourceAuthority.LECTURER_OFFICIAL,
                createdAt = now,
                updatedAt = now
            )
        }
    }
}
