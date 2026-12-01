package com.example.data.ai

import com.example.data.GeminiClient
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AssessmentQuestionEntity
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

/**
 * Lecturer-first academic AI tutor and assessment engine.
 * Grounds prompts in the active unit's official outline, topics, and imported documents,
 * clearly distinguishing verified lecturer material from supplementary AI guidance.
 */
object AcademicAiService {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun buildUnitGroundingContext(
        unit: AcademicUnitEntity?,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        focusedDocumentText: String? = null
    ): String = buildString {
        if (unit != null) {
            appendLine("=== REGISTERED UNIVERSITY UNIT ===")
            appendLine("Unit Code: ${unit.unitCode}")
            appendLine("Official Title: ${unit.officialTitle}")
            if (unit.lecturerName.isNotBlank()) appendLine("Lecturer: ${unit.lecturerName}")
            if (unit.learningOutcomes.isNotBlank()) {
                appendLine("Official Learning Outcomes:")
                appendLine(unit.learningOutcomes.take(1200))
            }
            if (unit.courseOutlineText.isNotBlank()) {
                appendLine("Official Course Outline:")
                appendLine(unit.courseOutlineText.take(2500))
            }
        }
        if (topics.isNotEmpty()) {
            appendLine("=== SYLLABUS TOPICS ===")
            topics.take(25).forEach { topic ->
                appendLine("${topic.sequenceOrder}. ${topic.title} [${topic.sourceAuthority}]")
                if (topic.officialOutlineNotes.isNotBlank()) {
                    appendLine("   Notes: ${topic.officialOutlineNotes.take(300)}")
                }
            }
        }
        if (!focusedDocumentText.isNullOrBlank()) {
            appendLine("=== FOCUSED DOCUMENT EXCERPT ===")
            appendLine(focusedDocumentText.take(4000))
        } else {
            val lecturerDocs = documents.filter {
                !it.extractedFullText.isNullOrBlank()
            }.sortedByDescending {
                it.sourceAuthority == AiConfig.SourceAuthority.LECTURER_OFFICIAL
            }
            if (lecturerDocs.isNotEmpty()) {
                appendLine("=== IMPORTED STUDY DOCUMENTS ===")
                lecturerDocs.take(4).forEach { doc ->
                    appendLine("[${doc.sourceAuthority}] ${doc.title}:")
                    appendLine(doc.extractedFullText?.take(1500).orEmpty())
                }
            }
        }
    }

    suspend fun askGroundedTutor(
        studentPrompt: String,
        unit: AcademicUnitEntity?,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        focusedDocumentText: String? = null,
        mode: String = "EXPLAIN" // EXPLAIN, EXAM_TIPS, STEP_BY_STEP, SUMMARIZE
    ): AiOperationResult<String> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val contextBlock = buildUnitGroundingContext(unit, topics, documents, focusedDocumentText)
        val systemPrompt = """
            You are an academic study tutor for a Bachelor of Science in Geography student at Pwani University, Kenya.
            PRIORITY RULE (LECTURER-FIRST):
            1. Treat the student's uploaded lecturer notes, course outline, and university syllabus below as the PRIMARY authoritative source for what is examinable.
            2. Clearly separate your response into two labeled sections:
               ### From Your Lecturer Material
               (Cite exact concepts, definitions, or gaps from the provided unit materials. If the unit has no uploaded notes covering the question yet, explicitly say so instead of pretending it came from lecturer notes.)
               ### Supplementary AI Explanation
               (Provide clear, accurate academic explanation, Kenyan/East African geography examples where helpful, and exam-ready takeaways.)
            3. Mode requested: $mode. Keep formatting clean, concise, and mobile-readable.
        """.trimIndent()

        val fullPrompt = buildString {
            if (contextBlock.isNotBlank()) {
                appendLine(contextBlock)
                appendLine()
            } else {
                appendLine("NOTE: No unit materials have been imported for this question yet.")
                appendLine()
            }
            appendLine("STUDENT REQUEST:")
            appendLine(studentPrompt.trim())
        }

        val result = AiRouter.generateRaw(
            prompt = fullPrompt,
            systemInstruction = systemPrompt,
            temperature = 0.45f
        )
        return result.fold(
            onSuccess = { AiOperationResult.Success(it) },
            onFailure = { AiOperationResult.Error(it.localizedMessage ?: "AI tutor request failed.") }
        )
    }

    suspend fun generateAssessmentQuestions(
        unit: AcademicUnitEntity,
        topics: List<UnitTopicEntity>,
        documents: List<StudyDocumentEntity>,
        assessmentKind: String,
        questionCount: Int = 5,
        difficulty: String = "Medium"
    ): AiOperationResult<List<AssessmentQuestionEntity>> {
        if (!AiRouter.hasConfiguredProvider()) {
            return AiOperationResult.MissingApiKey
        }
        val contextBlock = buildUnitGroundingContext(unit, topics, documents)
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
            systemInstruction = "You are a university geography examiner creating fair, syllabus-grounded CAT and exam practice questions.",
            temperature = 0.5f,
            responseMimeType = "application/json"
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
            responseMimeType = "application/json"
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
