package com.example.data

import com.example.data.syllabus.CourseOutlineParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseOutlineParserTest {

    @Test
    fun parsesOfficialCourseOutlineWithoutInventingMissingFields() {
        val raw = """
            PWANI UNIVERSITY
            Unit Code: GEOG 211
            Course Title: Geomorphology and Landscape Evolution
            Lecturer: Dr. A. Mwangi
            Credit Hours: 3.0

            Learning Outcomes:
            - Explain endogenic and exogenic geomorphic processes
            - Interpret coastal landforms along East Africa

            Course Outline:
            1. Introduction to Geomorphology
            1.1 Scope and historical development
            1.2 Systems approach in landforms
            2. Weathering and Mass Wasting
            - Physical and chemical weathering
            - Slope stability factors
        """.trimIndent()

        val parsed = CourseOutlineParser.parse(raw)
        assertEquals("GEOG 211", parsed.unitCode)
        assertEquals("Geomorphology and Landscape Evolution", parsed.officialTitle)
        assertEquals("Dr. A. Mwangi", parsed.lecturerName)
        assertEquals(3.0, parsed.creditHours ?: 0.0, 0.01)
        assertTrue(parsed.learningOutcomes.contains("coastal landforms"))
        assertEquals(2, parsed.topics.size)
        assertEquals("Introduction to Geomorphology", parsed.topics[0].title)
        assertEquals(2, parsed.topics[0].subtopics.size)
        assertEquals("Weathering and Mass Wasting", parsed.topics[1].title)
    }

    @Test
    fun emptyOutlineProducesBlankFieldsAndNoTopics() {
        val parsed = CourseOutlineParser.parse("")
        assertEquals("", parsed.unitCode)
        assertEquals("", parsed.officialTitle)
        assertNull(parsed.creditHours)
        assertTrue(parsed.topics.isEmpty())
    }
}
