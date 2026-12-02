package com.example.data.revision

import com.example.data.MediaProgress
import com.example.data.MediaResource
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.RevisionCardEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.UnitTopicEntity

enum class RevisionTaskKind {
    DUE_CARDS,
    WEAK_TOPIC,
    UPCOMING_EXAM,
    CONTINUE_DOCUMENT,
    CONTINUE_MEDIA,
    UNSTUDIED_TOPIC
}

data class TodayRevisionTask(
    val id: String,
    val kind: RevisionTaskKind,
    val title: String,
    val subtitle: String,
    val estimatedMinutes: Int,
    val priorityScore: Int,
    val unitId: Long? = null,
    val documentId: Long? = null,
    val mediaResourceId: Int? = null
)

/**
 * Generates an automatic, genuine daily revision plan from actual weak topics,
 * SM-2 due flashcards, approaching CATs/exams, in-progress documents, and media lessons.
 * Never fabricates tasks when no study data exists.
 */
object RevisionPlanner {

    private const val TWO_WEEKS_MS = 14L * 24L * 60L * 60L * 1000L

    fun buildDailyPlan(
        units: List<AcademicUnitEntity>,
        topics: List<UnitTopicEntity>,
        dueCards: List<RevisionCardEntity>,
        documents: List<StudyDocumentEntity>,
        mediaResources: List<MediaResource> = emptyList(),
        mediaProgress: List<MediaProgress> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis(),
        maxItems: Int = 6
    ): List<TodayRevisionTask> {
        val unitMap = units.associateBy { it.id }
        val progressMap = mediaProgress.associateBy { it.resourceId }
        val tasks = mutableListOf<TodayRevisionTask>()

        // 1. Due SM-2 flashcards (highest spaced-repetition urgency)
        if (dueCards.isNotEmpty()) {
            val cardsByUnit = dueCards.groupBy { it.unitId }
            val topUnitEntry = cardsByUnit.maxByOrNull { it.value.size }
            val unitCode = topUnitEntry?.key?.let { unitMap[it]?.unitCode } ?: "All Units"
            val mistakeCount = dueCards.count { it.mistakeCount > 0 }
            val subtitle = if (mistakeCount > 0) {
                "${dueCards.size} due card(s) incl. $mistakeCount mistake note(s) · Focus: $unitCode"
            } else {
                "${dueCards.size} spaced-repetition card(s) ready · Focus: $unitCode"
            }
            tasks.add(
                TodayRevisionTask(
                    id = "due_cards",
                    kind = RevisionTaskKind.DUE_CARDS,
                    title = "Review Due Flashcards (${dueCards.size})",
                    subtitle = subtitle,
                    estimatedMinutes = (dueCards.size * 2).coerceIn(5, 25),
                    priorityScore = 100 + dueCards.size.coerceAtMost(20),
                    unitId = topUnitEntry?.key
                )
            )
        }

        // 2. Upcoming CATs or Exams within 14 days
        units.forEach { unit ->
            val nearest = listOfNotNull(
                unit.cat1DateEpochMs?.let { "CAT 1" to it },
                unit.cat2DateEpochMs?.let { "CAT 2" to it },
                unit.examDateEpochMs?.let { "Final Exam" to it }
            ).filter { (_, dt) -> dt in (nowEpochMs - 86_400_000L)..(nowEpochMs + TWO_WEEKS_MS) }
                .minByOrNull { it.second }

            if (nearest != null) {
                val daysLeft = ((nearest.second - nowEpochMs) / 86_400_000L).coerceAtLeast(0L)
                val dayLabel = if (daysLeft == 0L) "Today" else "In ${daysLeft}d"
                tasks.add(
                    TodayRevisionTask(
                        id = "exam_${unit.id}_${nearest.first}",
                        kind = RevisionTaskKind.UPCOMING_EXAM,
                        title = "${unit.unitCode}: Prep for ${nearest.first}",
                        subtitle = "$dayLabel · Drill weak areas & marking schemes",
                        estimatedMinutes = 30,
                        priorityScore = 95 - daysLeft.toInt().coerceAtMost(14),
                        unitId = unit.id
                    )
                )
            }
        }

        // 3. Topics flagged as NEEDS_HELP
        topics.filter { it.masteryStatus == "NEEDS_HELP" }.take(2).forEach { topic ->
            val unitCode = unitMap[topic.unitId]?.unitCode ?: "Unit"
            tasks.add(
                TodayRevisionTask(
                    id = "weak_topic_${topic.id}",
                    kind = RevisionTaskKind.WEAK_TOPIC,
                    title = "Revise Weak Topic: ${topic.title}",
                    subtitle = "$unitCode · Marked Needs Help",
                    estimatedMinutes = topic.estimatedStudyMinutes.takeIf { it > 0 } ?: 20,
                    priorityScore = 88,
                    unitId = topic.unitId
                )
            )
        }

        // 4. In-progress documents
        documents.filter { it.pageCount > 1 && it.lastOpenedPage < it.pageCount }
            .sortedByDescending { it.updatedAt }
            .take(2)
            .forEach { doc ->
                val unitCode = unitMap[doc.unitId]?.unitCode ?: "Notes"
                tasks.add(
                    TodayRevisionTask(
                        id = "continue_doc_${doc.id}",
                        kind = RevisionTaskKind.CONTINUE_DOCUMENT,
                        title = "Continue: ${doc.title}",
                        subtitle = "$unitCode · Page ${doc.lastOpenedPage} of ${doc.pageCount}",
                        estimatedMinutes = 15,
                        priorityScore = 72,
                        unitId = doc.unitId,
                        documentId = doc.id
                    )
                )
            }

        // 5. In-progress audio/video lessons (1%..89%)
        mediaResources.mapNotNull { res ->
            val prog = progressMap[res.id] ?: return@mapNotNull null
            if (prog.progressPercentage in 1..89) res to prog else null
        }.sortedByDescending { it.second.lastAccessedAt }
            .take(1)
            .forEach { (res, prog) ->
                tasks.add(
                    TodayRevisionTask(
                        id = "continue_media_${res.id}",
                        kind = RevisionTaskKind.CONTINUE_MEDIA,
                        title = "Resume ${res.type}: ${res.title}",
                        subtitle = "${prog.progressPercentage}% completed",
                        estimatedMinutes = 15,
                        priorityScore = 68,
                        unitId = res.unitId,
                        mediaResourceId = res.id
                    )
                )
            }

        // 6. Unstarted syllabus topics if queue still has room
        if (tasks.size < maxItems) {
            topics.filter { !it.isCompleted && it.masteryStatus == "NOT_STARTED" }
                .take(2)
                .forEach { topic ->
                    val unitCode = unitMap[topic.unitId]?.unitCode ?: "Unit"
                    tasks.add(
                        TodayRevisionTask(
                            id = "new_topic_${topic.id}",
                            kind = RevisionTaskKind.UNSTUDIED_TOPIC,
                            title = "Start Topic: ${topic.title}",
                            subtitle = "$unitCode · Not started yet",
                            estimatedMinutes = topic.estimatedStudyMinutes.takeIf { it > 0 } ?: 20,
                            priorityScore = 50,
                            unitId = topic.unitId
                        )
                    )
                }
        }

        return tasks.sortedByDescending { it.priorityScore }.take(maxItems)
    }
}
