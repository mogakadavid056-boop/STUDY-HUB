package com.example.ui.navigation

sealed class StudyDestination(val route: String) {
    // 5 Primary Bottom Navigation Destinations
    data object Home : StudyDestination("home")
    data object MyUnits : StudyDestination("my_units")
    data object AiTutor : StudyDestination("ai_tutor")
    data object Practice : StudyDestination("practice")
    data object Profile : StudyDestination("profile")

    // Secondary Academic Workspaces
    data class UnitWorkspace(val unitId: Long) : StudyDestination("unit_workspace/$unitId")
    data class DocumentReader(val documentId: Long) : StudyDestination("document_reader/$documentId")
    data object RevisionHub : StudyDestination("revision_hub")
    data object AcademicLibrary : StudyDestination("academic_library")
    data object TimetablePlanner : StudyDestination("timetable_planner")
    data object ProgressAnalytics : StudyDestination("progress_analytics")
    data object LegacyHub : StudyDestination("legacy_hub")
}
