package com.example.data.ai

import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AssessmentQuestionEntity
import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.UnitTopicEntity
import com.example.data.config.AiConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

sealed class AiOperationResult<out T> {
    data class Success<T>(val value: T) : AiOperationResult<T>()
    data object MissingApiKey : AiOperationResult<Nothing>()
    data class Error(val message: String) : AiOperationResult<Nothing>()
}

@JsonClass(generateAdapter = true)
data class GeneratedExamItemDto(
    val questionType: String = "MCQ",
    val promptText: String,
    val options: List<String> = emptyList(),
    val markingSchemeOrAnswer: String,
    val maxMarks: Int = 2,
    val difficulty: String = "Medium",
    val sourceQuote: String = ""
)

@JsonClass(generateAdapter = true)
data class ProvisionalGradeDto(
    val awardedMarks: Float,
    val feedback: String,
    val missingPoints: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GeneratedFlashcardDto(
    val frontPrompt: String,
    val backAnswer: String,
    val sourceCitation: String = ""
)

@JsonClass(generateAdapter = true)
data class DocumentCategorySuggestionDto(
    val suggestedDocumentType: String = "LECTURE_NOTES",
    val suggestedAuthority: String = AiConfig.SourceAuthority.LECTURER_OFFICIAL,
    val topicHint: String = ""
)

data class RetrievedChunk(
    val sourceLabel: String,
    val authority: String,
    val text: String,
    val score: Double
)

/**
 * Lecturer-first academic AI tutor, RAG retriever, flashcard/CAT generator, and grader.
 * Prioritizes verified lecturer documents over university outlines, personal notes, and AI commentary,
 * with explicit source/page citations and strict separation of lecturer vs AI content.
 */
object AcademicAiService {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "what", "when", "where",
        "how", "why", "which", "are", "was", "were", "have", "has", "about", "into",
        "explain", "notes", "please", "unit", "topic", "help", "can", "you"
    )

    internal fun authorityWeight(authority: String): Double = when (authority.uppercase()) {
        AiConfig.SourceAuthority.LECTURER_OFFICIAL -> 4.0
        AiConfig.SourceAuthority.UNIVERSITY_OFFICIAL -> 3.0
        AiConfig.SourceAuthority.STUDENT_PERSONAL -> 1.5
        else -> 0.5
    }

    internal fun tokenizeQuery(query: String): Set<String> {
        return query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
    }

    /**
     * Retrieves and ranks relevant chunks across unit topics, page-level OCR/notes, and documents.
     */
    fun retrieveRelevantChunks(
        query: String,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        pagesByDocId: Map<Long, List<DocumentPageEntity>> = emptyMap(),
        focusedTopicId: Long? = null,
        maxTotalChars: Int = 5200
    ): List<RetrievedChunk> {
        val terms = tokenizeQuery(query)
        val candidates = mutableListOf<RetrievedChunk>()

        fun computeOverlapScore(text: String): Double {
            if (terms.isEmpty()) return 1.0
            val lower = text.lowercase()
            var hits = 0
            for (t in terms) {
                if (lower.contains(t)) hits++
            }
            return if (hits == 0) 0.25 else (hits.toDouble() / terms.size.toDouble()) * 6.0
        }

        topics.forEach { topic ->
            val combined = "${topic.title}\n${topic.officialOutlineNotes}".trim()
            if (combined.isNotBlank()) {
                val topicBoost = if (focusedTopicId != null && topic.id == focusedTopicId) 3.5 else 0.0
                val weakBoost = if (topic.masteryStatus == "NEEDS_HELP") 1.0 else 0.0
                val score = authorityWeight(topic.sourceAuthority) + computeOverlapScore(combined) + topicBoost + weakBoost
                candidates.add(
                    RetrievedChunk(
                        sourceLabel = "Syllabus Topic: ${topic.title}",
                        authority = topic.sourceAuthority,
                        text = combined.take(500),
                        score = score
                    )
                )
            }
        }

        documents.forEach { doc ->
            val pages = pagesByDocId[doc.id].orEmpty()
            val docTopicBoost = if (focusedTopicId != null && doc.topicId == focusedTopicId) 2.5 else 0.0
            val authWeight = authorityWeight(doc.sourceAuthority)

            if (pages.isNotEmpty()) {
                pages.forEach { page ->
                    val pageText = buildString {
                        page.extractedText?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
                        page.personalNotes?.takeIf { it.isNotBlank() }?.let { appendLine("Personal note: $it") }
                    }.trim()
                    if (pageText.isNotBlank()) {
                        val score = authWeight + computeOverlapScore("${doc.title} $pageText") + docTopicBoost
                        candidates.add(
                            RetrievedChunk(
                                sourceLabel = "${doc.title}, p.${page.pageNumber}",
                                authority = doc.sourceAuthority,
                                text = pageText.take(900),
                                score = score
                            )
                        )
                    }
                }
            } else if (!doc.extractedFullText.isNullOrBlank()) {
                val chunks = doc.extractedFullText.chunked(900).take(6)
                chunks.forEachIndexed { idx, chunk ->
                    val score = authWeight + computeOverlapScore("${doc.title} $chunk") + docTopicBoost
                    candidates.add(
                        RetrievedChunk(
                            sourceLabel = if (chunks.size > 1) "${doc.title} (Part ${idx + 1})" else doc.title,
                            authority = doc.sourceAuthority,
                            text = chunk,
                            score = score
                        )
                    )
                }
            }
        }

        val sorted = candidates.sortedByDescending { it.score }
        val selected = mutableListOf<RetrievedChunk>()
        var runningChars = 0
        for (chunk in sorted) {
            if (runningChars + chunk.text.length > maxTotalChars && selected.isNotEmpty()) break
            selected.add(chunk)
            runningChars += chunk.text.length
            if (selected.size >= 10) break
        }
        return selected
    }

    fun buildUnitGroundingContext(
        unit: AcademicUnitEntity?,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        focusedDocumentText: String? = null,
        query: String = "",
        pagesByDocId: Map<Long, List<DocumentPageEntity>> = emptyMap(),
        focusedTopicId: Long? = null
    ): String = buildString {
        if (unit != null) {
            appendLine("=== REGISTERED UNIVERSITY UNIT ===")
            appendLine("Unit Code: ${unit.unitCode}")
            appendLine("Official Title: ${unit.officialTitle}")
            if (unit.lecturerName.isNotBlank()) appendLine("Lecturer: ${unit.lecturerName}")
            if (unit.learningOutcomes.isNotBlank()) {
                appendLine("Official Learning Outcomes:")
                appendLine(unit.learningOutcomes.take(1000))
            }
            if (unit.courseOutlineText.isNotBlank()) {
                appendLine("Official Course Outline:")
                appendLine(unit.courseOutlineText.take(2000))
            }
        }

        if (!focusedDocumentText.isNullOrBlank()) {
            appendLine("=== FOCUSED DOCUMENT EXCERPT ===")
            appendLine(focusedDocumentText.take(4000))
        }

        val chunks = retrieveRelevantChunks(
            query = query,
            topics = topics,
            documents = documents,
            pagesByDocId = pagesByDocId,
            focusedTopicId = focusedTopicId
        )
        if (chunks.isNotEmpty()) {
            appendLine("=== RANKED SYLLABUS & LECTURER EXCERPTS (CITE SOURCES BELOW) ===")
            chunks.forEach { chunk ->
                appendLine("[${chunk.authority} | ${chunk.sourceLabel}]:")
                appendLine(chunk.text)
                appendLine()
            }
        }
    }

    private fun taskTypeForTutorMode(mode: String): AiConfig.TaskType = when (mode.uppercase()) {
        "SUMMARIZE", "REVISION_NOTES" -> AiConfig.TaskType.SUMMARY
        "GENERATE_CAT", "GENERATE_EXAM", "GENERATE_MCQS", "GENERATE_FLASHCARDS" ->
            AiConfig.TaskType.QUIZ_GENERATION
        "REVISION_TIMETABLE", "WEAK_TOPICS", "TEST_UNDERSTANDING", "EXPLAIN_MISTAKES", "EXAM_TIPS" ->
            AiConfig.TaskType.COMPLEX_REASONING
        else -> AiConfig.TaskType.EXPLANATION
    }

    private fun modeInstruction(mode: String): String = when (mode.uppercase()) {
        "STEP_BY_STEP" -> "Break the concept down into numbered, easy-to-follow steps with definitions and formulas."
        "SUMMARIZE" -> "Produce a high-yield concise summary highlighting core terms, equations, and examinable facts."
        "REVISION_NOTES" -> "Format as clean exam revision notes with headings, bullet definitions, and memory triggers."
        "GENERATE_CAT" -> "Create 3 Pwani University CAT-style questions (mix of short answer and structured) plus brief marking points grounded in the excerpts."
        "GENERATE_EXAM" -> "Create 2 Section-B style university essay/structured exam questions with clear mark allocations and marking scheme points."
        "GENERATE_MCQS" -> "Create 4 multiple-choice questions (A-D) with the correct letter and 1-sentence justification referencing the notes."
        "TEST_UNDERSTANDING" -> "Ask 3 probing diagnostic questions to test the student's grasp, followed by a collapsible-style answer key at the bottom."
        "EXPLAIN_MISTAKES" -> "Diagnose common student misconceptions and exam pitfalls on this topic and explain how to fix each mistake."
        "REVISION_TIMETABLE" -> "Build a realistic 7-day focused revision timetable prioritizing any weak/NEEDS_HELP topics and upcoming assessments."
        "WEAK_TOPICS" -> "Identify weak or incomplete syllabus topics from the context and propose a targeted 3-step remediation plan."
        "EXAM_TIPS" -> "Highlight exactly how lecturers examine this topic, marking scheme keywords, and Kenyan/East African geography examples."
        else -> "Explain clearly in accessible university-level language with Kenyan/East African geography examples where helpful."
    }

    suspend fun askGroundedTutor(
        studentPrompt: String,
        unit: AcademicUnitEntity?,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        focusedDocumentText: String? = null,
        mode: String = "EXPLAIN",
        pagesByDocId: Map<Long, List<DocumentPageEntity>> = emptyMap(),
        focusedTopicId: Long? = null,
        responseMode: AiConfig.ResponseMode = AiRouter.activeResponseMode
    ): AiOperationResult<String> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val contextBlock = buildUnitGroundingContext(
            unit = unit,
            topics = topics,
            documents = documents,
            focusedDocumentText = focusedDocumentText,
            query = studentPrompt,
            pagesByDocId = pagesByDocId,
            focusedTopicId = focusedTopicId
        )
        val systemPrompt = """
            You are an academic study tutor for a university student at Pwani University, Kenya.
            PRIORITY RULE (LECTURER-FIRST & CITATIONS):
            1. Prioritize uploaded lecturer notes (LECTURER_OFFICIAL), then university outlines (UNIVERSITY_OFFICIAL), then personal notes (STUDENT_PERSONAL).
            2. Clearly separate your response into two labeled sections:
               ### From Your Lecturer Material
               (Cite exact document/page labels like [DocTitle, p.3] when quoting or summarizing uploaded notes. If no uploaded material covers the prompt yet, explicitly state "No uploaded lecturer material covers this specific point yet.")
               ### Supplementary AI Explanation
               (${modeInstruction(mode)})
            3. Never invent fake document quotes or claim general knowledge came from a lecturer PDF.
        """.trimIndent()

        val fullPrompt = buildString {
            if (contextBlock.isNotBlank()) {
                appendLine(contextBlock)
                appendLine()
            } else {
                appendLine("NOTE: No unit materials have been imported for this question yet.")
                appendLine()
            }
            appendLine("ACTION MODE: $mode")
            appendLine("STUDENT REQUEST:")
            appendLine(studentPrompt.trim())
        }

        val result = AiRouter.generateRaw(
            prompt = fullPrompt,
            systemInstruction = systemPrompt,
            temperature = if (responseMode == AiConfig.ResponseMode.FAST) 0.3f else 0.45f,
            taskType = taskTypeForTutorMode(mode),
            responseMode = responseMode
        )
        return result.fold(
            onSuccess = { AiOperationResult.Success(it) },
            onFailure = { AiOperationResult.Error(it.localizedMessage ?: "AI tutor request failed.") }
        )
    }

    suspend fun generateFlashcards(
        unit: AcademicUnitEntity?,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        focusPrompt: String = "",
        count: Int = 6,
        pagesByDocId: Map<Long, List<DocumentPageEntity>> = emptyMap()
    ): AiOperationResult<List<GeneratedFlashcardDto>> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val contextBlock = buildUnitGroundingContext(
            unit = unit,
            topics = topics,
            documents = documents,
            query = focusPrompt,
            pagesByDocId = pagesByDocId
        )
        if (contextBlock.isBlank() && focusPrompt.isBlank()) {
            return AiOperationResult.Error("Import unit notes/topics or enter a topic prompt first.")
        }

        val prompt = """
            Create exactly $count concise, high-yield study flashcards based on the university context below.
            ${if (focusPrompt.isNotBlank()) "Focus request: $focusPrompt" else ""}
            Return ONLY a valid JSON array matching:
            [
              {
                "frontPrompt": "Clear recall question or term",
                "backAnswer": "Concise accurate definition/formula/explanation",
                "sourceCitation": "Document or topic name if present"
              }
            ]

            CONTEXT:
            $contextBlock
        """.trimIndent()

        val res = AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "Return ONLY a raw JSON array of flashcards.",
            temperature = 0.4f,
            responseMimeType = "application/json",
            taskType = AiConfig.TaskType.QUIZ_GENERATION,
            skipCache = true
        )
        return res.fold(
            onSuccess = { json ->
                try {
                    val clean = extractJsonArray(json)
                    val listType = Types.newParameterizedType(List::class.java, GeneratedFlashcardDto::class.java)
                    val items = moshi.adapter<List<GeneratedFlashcardDto>>(listType).fromJson(clean).orEmpty()
                    if (items.isEmpty()) {
                        AiOperationResult.Error("AI returned no flashcards.")
                    } else {
                        AiOperationResult.Success(items)
                    }
                } catch (e: Exception) {
                    AiOperationResult.Error("Could not parse flashcards: ${e.localizedMessage}")
                }
            },
            onFailure = { AiOperationResult.Error(it.localizedMessage ?: "Flashcard generation failed.") }
        )
    }

    suspend fun suggestDocumentCategory(
        fileName: String,
        sampleText: String
    ): AiOperationResult<DocumentCategorySuggestionDto> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val prompt = """
            Classify this university study file based on its filename and excerpt.
            Filename: $fileName
            Excerpt: ${sampleText.take(1200)}
            Allowed documentType: COURSE_OUTLINE, LECTURE_NOTES, LECTURE_SLIDES, PAST_PAPER, PRACTICAL_GUIDE, PERSONAL_NOTE.
            Allowed sourceAuthority: LECTURER_OFFICIAL, UNIVERSITY_OFFICIAL, STUDENT_PERSONAL.
            Return ONLY valid JSON:
            {"suggestedDocumentType":"LECTURE_NOTES","suggestedAuthority":"LECTURER_OFFICIAL","topicHint":"short topic label"}
        """.trimIndent()

        val res = AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "Return only compact JSON classification.",
            temperature = 0.1f,
            responseMimeType = "application/json",
            taskType = AiConfig.TaskType.SUMMARY,
            responseMode = AiConfig.ResponseMode.FAST
        )
        return res.fold(
            onSuccess = { raw ->
                try {
                    val parsed = moshi.adapter(DocumentCategorySuggestionDto::class.java)
                        .fromJson(extractJsonObject(raw))
                    if (parsed != null) AiOperationResult.Success(parsed)
                    else AiOperationResult.Error("Empty classification")
                } catch (e: Exception) {
                    AiOperationResult.Error(e.localizedMessage ?: "Classification parse failed")
                }
            },
            onFailure = { AiOperationResult.Error(it.localizedMessage ?: "Classification failed") }
        )
    }

    suspend fun generateAssessmentQuestions(
        unit: AcademicUnitEntity,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        assessmentKind: String,
        questionCount: Int = 5,
        difficulty: String = "Medium",
        pagesByDocId: Map<Long, List<DocumentPageEntity>> = emptyMap()
    ): AiOperationResult<List<AssessmentQuestionEntity>> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val contextBlock = buildUnitGroundingContext(
            unit = unit,
            topics = topics,
            documents = documents,
            query = "$assessmentKind ${unit.unitCode} ${unit.officialTitle}",
            pagesByDocId = pagesByDocId
        )
        if (contextBlock.isBlank()) {
            return AiOperationResult.Error("Import a course outline or lecturer notes before generating questions.")
        }

        val prompt = """
            Generate exactly $questionCount university assessment questions for ${unit.unitCode} (${unit.officialTitle}).
            Assessment type: $assessmentKind. Difficulty: $difficulty.
            Strictly base questions on the provided lecturer materials and syllabus topics below.
            Include a mix of MCQ and SHORT_ANSWER (or STRUCTURED for CAT/MOCK_EXAM).
            Return ONLY a valid JSON array matching this schema:
            [
              {
                "questionType": "MCQ" | "SHORT_ANSWER" | "STRUCTURED",
                "promptText": "...",
                "options": ["Option A", "Option B", "Option C", "Option D"],
                "markingSchemeOrAnswer": "For MCQ put exact winning option text or explanation; for SHORT_ANSWER/STRUCTURED provide bulleted marking points",
                "maxMarks": 1,
                "difficulty": "$difficulty",
                "sourceQuote": "Short phrase from lecturer material/topic"
              }
            ]

            STUDY CONTEXT:
            $contextBlock
        """.trimIndent()

        val result = AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "You are a university examiner creating fair, syllabus-grounded CAT and exam practice questions.",
            temperature = 0.5f,
            responseMimeType = "application/json",
            taskType = AiConfig.TaskType.QUIZ_GENERATION,
            skipCache = true
        )

        return result.fold(
            onSuccess = { json ->
                try {
                    val cleanJson = extractJsonArray(json)
                    val listType = Types.newParameterizedType(List::class.java, GeneratedExamItemDto::class.java)
                    val adapter = moshi.adapter<List<GeneratedExamItemDto>>(listType)
                    val parsed = adapter.fromJson(cleanJson).orEmpty()
                    if (parsed.isEmpty()) {
                        AiOperationResult.Error("AI returned no valid assessment questions.")
                    } else {
                        val entities = parsed.mapIndexed { idx, dto ->
                            val optionsJson = if (dto.options.isNotEmpty()) {
                                val strListType = Types.newParameterizedType(List::class.java, String::class.java)
                                moshi.adapter<List<String>>(strListType).toJson(dto.options)
                            } else null
                            AssessmentQuestionEntity(
                                assessmentId = 0L,
                                sequenceOrder = idx + 1,
                                questionType = dto.questionType.uppercase(),
                                promptText = dto.promptText,
                                optionsJson = optionsJson,
                                markingSchemeOrAnswer = dto.markingSchemeOrAnswer,
                                maxMarks = dto.maxMarks.coerceAtLeast(1),
                                difficulty = dto.difficulty,
                                sourceQuote = dto.sourceQuote.takeIf { it.isNotBlank() }
                            )
                        }
                        AiOperationResult.Success(entities)
                    }
                } catch (e: Exception) {
                    AiOperationResult.Error("Could not parse generated questions: ${e.localizedMessage}")
                }
            },
            onFailure = { AiOperationResult.Error(it.localizedMessage ?: "Question generation failed.") }
        )
    }

    suspend fun gradeOpenEndedAnswer(
        question: AssessmentQuestionEntity,
        studentAnswer: String
    ): AiOperationResult<ProvisionalGradeDto> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val prompt = """
            Grade the student's answer provisionally against the marking scheme.
            Question (${question.maxMarks} marks): ${question.promptText}
            Official Marking Scheme: ${question.markingSchemeOrAnswer}
            Student Answer: $studentAnswer

            Return ONLY valid JSON:
            {
              "awardedMarks": 0.0,
              "feedback": "Constructive explanation referencing marking points",
              "missingPoints": ["Point missed"]
            }
        """.trimIndent()

        val result = AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "You are a fair academic marker. Never exceed maxMarks (${question.maxMarks}).",
            temperature = 0.2f,
            responseMimeType = "application/json",
            taskType = AiConfig.TaskType.COMPLEX_REASONING
        )
        return result.fold(
            onSuccess = { json ->
                try {
                    val cleanJson = extractJsonObject(json)
                    val parsed = moshi.adapter(ProvisionalGradeDto::class.java).fromJson(cleanJson)
                    if (parsed != null) {
                        AiOperationResult.Success(
                            parsed.copy(awardedMarks = parsed.awardedMarks.coerceIn(0f, question.maxMarks.toFloat()))
                        )
                    } else {
                        AiOperationResult.Error("Invalid grading payload.")
                    }
                } catch (e: Exception) {
                    AiOperationResult.Error("Failed to parse provisional grade: ${e.localizedMessage}")
                }
            },
            onFailure = { AiOperationResult.Error(it.localizedMessage ?: "Provisional grading failed.") }
        )
    }

    private fun extractJsonArray(raw: String): String {
        val stripped = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = stripped.indexOf('[')
        val end = stripped.lastIndexOf(']')
        return if (start >= 0 && end > start) stripped.substring(start, end + 1) else stripped
    }

    private fun extractJsonObject(raw: String): String {
        val stripped = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = stripped.indexOf('{')
        val end = stripped.lastIndexOf('}')
        return if (start >= 0 && end > start) stripped.substring(start, end + 1) else stripped
    }
}
