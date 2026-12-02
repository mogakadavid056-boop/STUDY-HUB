package com.example.data.revision

import com.example.data.MediaProgress
import com.example.data.MediaResource
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.RevisionCardEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.UnitTopicEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RevisionPlannerTest {

    @Test
    fun emptyDatabaseProducesZeroFabricatedRevisionTasks() {
        val plan = RevisionPlanner.buildDailyPlan(
            units = emptyList(),
            topics = emptyList(),
            dueCards = emptyList(),
            documents = emptyList()
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun prioritizesDueCardsUpcomingExamsWeakTopicsDocsAndMediaInOrder() {
        val now = 1_700_000_000_000L
        val unit = AcademicUnitEntity(
            id = 1L,
            semesterId = 1L,
            unitCode = "AGEG 304",
            officialTitle = "Quantitative Methods in Geography",
            cat1DateEpochMs = now + 2 * 86_400_000L
        )
        val weakTopic = UnitTopicEntity(
            id = 10L,
            unitId = 1L,
            title = "Chi-Square Spatial Analysis",
            masteryStatus = "NEEDS_HELP"
        )
        val dueCard = RevisionCardEntity(
            id = 5L,
            unitId = 1L,
            frontPrompt = "Formula for Nearest Neighbor Index?",
            backAnswer = "Rn = Do / De",
            mistakeCount = 1
        )
        val doc = StudyDocumentEntity(
            id = 8L,
            unitId = 1L,
            title = "Statistical Tables Handout",
            documentType = "LECTURE_NOTES",
            pageCount = 10,
            lastOpenedPage = 4
        )
        val activeAudio = MediaResource(
            id = 3,
            title = "Regression Walkthrough",
            description = "Part 1",
            bookId = 0,
            type = "Audio",
            unitId = 1L
        )
        val completedAudio = MediaResource(
            id = 4,
            title = "Completed Intro",
            description = "Done",
            bookId = 0,
            type = "Audio",
            unitId = 1L
        )
        val progressList = listOf(
            MediaProgress(resourceId = 3, progressPercentage = 45, lastPositionSeconds = 120, isCompleted = false),
            MediaProgress(resourceId = 4, progressPercentage = 95, lastPositionSeconds = 500, isCompleted = true)
        )

        val plan = RevisionPlanner.buildDailyPlan(
            units = listOf(unit),
            topics = listOf(weakTopic),
            dueCards = listOf(dueCard),
            documents = listOf(doc),
            mediaResources = listOf(activeAudio, completedAudio),
            mediaProgress = progressList,
            nowEpochMs = now
        )

        assertEquals(5, plan.size)
        assertEquals(RevisionTaskKind.DUE_CARDS, plan[0].kind)
        assertEquals(RevisionTaskKind.UPCOMING_EXAM, plan[1].kind)
        assertEquals(RevisionTaskKind.WEAK_TOPIC, plan[2].kind)
        assertEquals(RevisionTaskKind.CONTINUE_DOCUMENT, plan[3].kind)
        assertEquals(RevisionTaskKind.CONTINUE_MEDIA, plan[4].kind)
        assertEquals(3, plan[4].mediaResourceId)
    }
}
