package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.data.GeminiClient
import com.example.data.MediaDatabase
import com.example.data.OpenRouterClient
import com.example.data.StudyDatabase
import com.example.data.StudyRepository
import com.example.data.academic.AcademicRepository
import com.example.data.ai.AiRouter
import com.example.data.config.AcademicConfigStore
import com.example.data.diagnostics.CrashDiagnostics
import com.example.ui.StudyViewModel
import com.example.ui.StudyViewModelFactory
import com.example.ui.TheophiluxStudyApp
import com.example.ui.viewmodel.AcademicViewModel
import com.example.ui.viewmodel.AcademicViewModelFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CrashDiagnostics.record("STARTUP", "Initializing Theophilux Study Hub")
        val database = try {
            StudyDatabase.getDatabase(applicationContext)
        } catch (t: Throwable) {
            CrashDiagnostics.record("DATABASE", "Database open error, creating safety backup", severity = "ERROR", throwable = t)
            CrashDiagnostics.backupDatabaseFile(applicationContext, "study_hub_database")
            throw t
        }
        val mediaDatabase = MediaDatabase.getDatabase(applicationContext)
        val legacyRepository = StudyRepository(database.studyDao(), mediaDatabase.mediaDao())
        val academicConfigStore = AcademicConfigStore(applicationContext)
        val academicRepository = AcademicRepository(
            hierarchyDao = database.academicHierarchyDao(),
            learningDao = database.academicLearningDao(),
            studyDao = database.studyDao(),
            mediaDao = mediaDatabase.mediaDao(),
            configStore = academicConfigStore
        )

        lifecycleScope.launch {
            academicRepository.ensureInitialAcademicStructure()
            val config = academicConfigStore.configFlow.first()
            AiRouter.preferredProvider = config.aiProvider
            GeminiClient.activeModelId = config.activeGeminiModel
            OpenRouterClient.activeModelId = config.activeOpenRouterModel
        }

        val legacyViewModel = ViewModelProvider(
            this,
            StudyViewModelFactory(legacyRepository)
        )[StudyViewModel::class.java]

        val academicViewModel = ViewModelProvider(
            this,
            AcademicViewModelFactory(academicRepository, legacyRepository, academicConfigStore)
        )[AcademicViewModel::class.java]

        legacyViewModel.loadCustomApiKey(applicationContext)
        legacyViewModel.loadCustomOpenRouterKey(applicationContext)
        legacyViewModel.loadSupabaseConfig(applicationContext)

        enableEdgeToEdge()

        setContent {
            TheophiluxStudyApp(
                academicViewModel = academicViewModel,
                legacyViewModel = legacyViewModel
            )
        }
    }
}
