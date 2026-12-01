package com.example.data.revision

import com.example.data.academic.AssessmentQuestionEntity
import com.example.data.academic.RevisionCardEntity
import com.example.data.config.AiConfig
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure Kotlin SM-2 Spaced Repetition engine for flashcards, active recall, and mistake notes.
 */
object Sm2SpacedRepetition {

    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * Applies SM-2 scheduling with rating quality 0..5:
     * - 1 = Again (forgot)
     * - 3 = Hard
     * - 4 = Good
     * - 5 = Easy
     */
    fun review(
        card: RevisionCardEntity,
        quality: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): RevisionCardEntity {
        val q = quality.coerceIn(0, 5)
        var repetitions = card.repetitions
        var intervalDays = card.intervalDays
        var mistakeCount = card.mistakeCount

        if (q < 3) {
            repetitions = 0
            intervalDays = 1
            mistakeCount += 1
        } else {
            intervalDays = when (repetitions) {
                0 -> 1
                1 -> 6
                else -> (intervalDays * card.easeFactor).roundToInt().coerceAtLeast(1)
            }
            repetitions += 1
        }

        val delta = 0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f)
        val newEase = max(1.3f, card.easeFactor + delta)

        return card.copy(
            easeFactor = newEase,
            intervalDays = intervalDays,
            repetitions = repetitions,
            mistakeCount = mistakeCount,
            lastReviewedAt = nowEpochMs,
            nextReviewAt = nowEpochMs + intervalDays * ONE_DAY_MS
        )
    }

    fun createMistakeCardFromQuestion(
        unitId: Long,
        topicId: Long?,
        question: AssessmentQuestionEntity,
        nowEpochMs: Long = System.currentTimeMillis()
    ): RevisionCardEntity {
        return RevisionCardEntity(
            unitId = unitId,
            topicId = topicId,
            frontPrompt = question.promptText,
            backAnswer = question.markingSchemeOrAnswer,
            cardType = "MISTAKE_NOTE",
            sourceDocumentId = question.sourceDocumentId,
            sourcePageNumber = question.sourcePageNumber,
            sourceAuthority = AiConfig.SourceAuthority.LECTURER_OFFICIAL,
            mistakeCount = 1,
            nextReviewAt = nowEpochMs,
            createdAt = nowEpochMs
        )
    }
}
