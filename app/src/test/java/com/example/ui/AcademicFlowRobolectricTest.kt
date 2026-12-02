package com.example.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.MediaDatabase
import com.example.data.StudyDatabase
import com.example.data.StudyRepository
import com.example.data.academic.AcademicRepository
import com.example.data.config.AcademicConfigStore
import com.example.data.diagnostics.CrashDiagnostics
import com.example.ui.viewmodel.AcademicViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcademicFlowRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var studyDb: StudyDatabase
    private lateinit var mediaDb: MediaDatabase
    private lateinit var academicViewModel: AcademicViewModel
    private lateinit var legacyViewModel: StudyViewModel

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        studyDb = Room.inMemoryDatabaseBuilder(context, StudyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mediaDb = Room.inMemoryDatabaseBuilder(context, MediaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val configStore = AcademicConfigStore(context)
        val academicRepo = AcademicRepository(
            hierarchyDao = studyDb.academicHierarchyDao(),
            learningDao = studyDb.academicLearningDao(),
            studyDao = studyDb.studyDao(),
            mediaDao = mediaDb.mediaDao(),
            configStore = configStore
        )
        runBlocking {
            academicRepo.ensureInitialAcademicStructure()
        }
        val legacyRepo = StudyRepository(studyDb.studyDao(), mediaDb.mediaDao())
        academicViewModel = AcademicViewModel(academicRepo, legacyRepo, configStore)
        legacyViewModel = StudyViewModel(legacyRepo)
    }

    @After
    fun teardown() {
        studyDb.close()
        mediaDb.close()
    }

    @Test
    fun primaryNavigationAndManualUnitCreationWorkOfflineWithoutCrash() {
        composeRule.setContent {
            TheophiluxStudyApp(
                academicViewModel = academicViewModel,
                legacyViewModel = legacyViewModel
            )
        }

        // 1. Verify Home screen & Upload quick chip are rendered
        composeRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_upload_materials").assertIsDisplayed()

        // 2. Navigate to My Units & create a manual Geography unit
        composeRule.onNodeWithTag("nav_my_units").performClick()
        composeRule.onNodeWithTag("my_units_list").assertIsDisplayed()
        composeRule.onNodeWithTag("add_manual_unit_button").performClick()

        composeRule.onNodeWithTag("manual_unit_code_input").performTextInput("AGEG 401")
        composeRule.onNodeWithTag("manual_unit_title_input").performTextInput("Geographic Information Systems")
        composeRule.onNodeWithTag("save_manual_unit_confirm").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("AGEG 401").fetchSemanticsNodes().isNotEmpty()
        }
        // Workspace opens directly after saving
        composeRule.onNodeWithText("AGEG 401").assertIsDisplayed()

        // Navigate back from UnitWorkspaceScreen to primary screen so bottom navigation is visible
        composeRule.onNodeWithContentDescription("Back to My Units").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_ai_tutor").fetchSemanticsNodes().isNotEmpty()
        }

        // 3. Navigate to AI Tutor & verify no crash when asking without an API key
        composeRule.onNodeWithTag("nav_ai_tutor").performClick()
        composeRule.onNodeWithTag("ai_response_mode_fast").performClick()
        composeRule.onNodeWithTag("ai_tutor_prompt_input").performTextInput("Explain raster vs vector GIS")
        composeRule.onNodeWithTag("ai_tutor_send_button").performClick()
        composeRule.waitForIdle()

        // 4. Navigate to Practice & Profile
        composeRule.onNodeWithTag("nav_practice").performClick()
        composeRule.onNodeWithTag("nav_profile").performClick()
        composeRule.onNodeWithTag("profile_settings_list").assertIsDisplayed()

        // 5. Verify CrashDiagnostics sanitizes secrets if recorded
        CrashDiagnostics.record("AI_ROUTER", "Auth fail Bearer sk-or-v1-secret1234567890", severity = "WARN")
        val log = CrashDiagnostics.formatSummaryReport()
        assertFalse(log.contains("secret1234567890"))
    }
}
