package com.example.data

import com.example.data.academic.RevisionCardEntity
import com.example.data.academic.StudySessionEntity
import com.example.data.revision.Sm2SpacedRepetition
import com.example.ui.viewmodel.AcademicViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2AndAnalyticsTest {

    @Test
    fun sm2IncreasesIntervalOnGoodReviewsAndResetsOnAgain() {
        val now = 1_700_000_000_000L
        var card = RevisionCardEntity(
            unitId = 1L,
            frontPrompt = "Define isostasy",
            backAnswer = "Gravitational equilibrium between lithosphere and asthenosphere",
            nextReviewAt = now
        )

        card = Sm2SpacedRepetition.review(card, quality = 4, nowEpochMs = now)
        assertEquals(1, card.repetitions)
        assertEquals(1, card.intervalDays)

        card = Sm2SpacedRepetition.review(card, quality = 5, nowEpochMs = now)
        assertEquals(2, card.repetitions)
        assertEquals(6, card.intervalDays)

        card = Sm2SpacedRepetition.review(card, quality = 1, nowEpochMs = now)
        assertEquals(0, card.repetitions)
        assertEquals(1, card.intervalDays)
        assertEquals(1, card.mistakeCount)
    }

    @Test
    fun computeStreakSummaryCountsConsecutiveDaysAndMinutes() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 1_700_050_000_000L
        val sessions = listOf(
            StudySessionEntity(unitId = 1L, activityType = "READING", startedAt = now, durationSeconds = 1800),
            StudySessionEntity(unitId = 1L, activityType = "REVISION", startedAt = now - dayMs, durationSeconds = 1200)
        )

        val summary = AcademicViewModel.computeStreakSummary(sessions, now)
        assertEquals(2, summary.streakDays)
        assertEquals(30, summary.todayMinutes)
        assertEquals(50, summary.weeklyMinutes)
        assertTrue(AcademicViewModel.computeStreakSummary(emptyList(), now).streakDays == 0)
    }
}
