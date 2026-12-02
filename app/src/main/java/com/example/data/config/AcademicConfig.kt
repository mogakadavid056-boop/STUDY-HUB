package com.example.data.config

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.academicDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "theophilux_academic_config"
)

/**
 * Default institutional and degree programme metadata.
 * Units, lecturers, outlines, and assessment dates are never fabricated; they are
 * imported from official documents or entered manually by the student.
 */
object AcademicDefaults {
    const val INSTITUTION_NAME = "Pwani University, Kenya"
    const val PROGRAMME_CODE = "BSC_GEO"
    const val PROGRAMME_NAME = "Bachelor of Science in Geography"
    const val PROGRAMME_SHORT_NAME = "BSc Geography"
    const val DEFAULT_TOTAL_YEARS = 4
    const val DEFAULT_SEMESTERS_PER_YEAR = 2
    const val DEFAULT_DAILY_TARGET_MINUTES = 60
}

data class AcademicUserConfig(
    val institutionName: String = AcademicDefaults.INSTITUTION_NAME,
    val programmeCode: String = AcademicDefaults.PROGRAMME_CODE,
    val programmeName: String = AcademicDefaults.PROGRAMME_NAME,
    val programmeShortName: String = AcademicDefaults.PROGRAMME_SHORT_NAME,
    val studentDisplayName: String = "",
    val registrationNumber: String = "",
    val activeYearNumber: Int = 1,
    val activeSemesterNumber: Int = 1,
    val totalYears: Int = AcademicDefaults.DEFAULT_TOTAL_YEARS,
    val dailyStudyTargetMinutes: Int = AcademicDefaults.DEFAULT_DAILY_TARGET_MINUTES,
    val aiProvider: String = AiConfig.Provider.AUTO,
    val aiResponseMode: String = AiConfig.ResponseMode.BALANCED.name,
    val activeGeminiModel: String = AiConfig.DEFAULT_GEMINI_MODEL,
    val activeOpenRouterModel: String = AiConfig.DEFAULT_OPENROUTER_MODEL,
    val lecturerFirstModeEnabled: Boolean = true,
    val darkThemeEnabled: Boolean = true
)

class AcademicConfigStore(private val context: Context) {

    private object Keys {
        val INSTITUTION_NAME = stringPreferencesKey("institution_name")
        val PROGRAMME_CODE = stringPreferencesKey("programme_code")
        val PROGRAMME_NAME = stringPreferencesKey("programme_name")
        val PROGRAMME_SHORT_NAME = stringPreferencesKey("programme_short_name")
        val STUDENT_DISPLAY_NAME = stringPreferencesKey("student_display_name")
        val REGISTRATION_NUMBER = stringPreferencesKey("registration_number")
        val ACTIVE_YEAR_NUMBER = intPreferencesKey("active_year_number")
        val ACTIVE_SEMESTER_NUMBER = intPreferencesKey("active_semester_number")
        val TOTAL_YEARS = intPreferencesKey("total_years")
        val DAILY_TARGET_MINUTES = intPreferencesKey("daily_target_minutes")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_RESPONSE_MODE = stringPreferencesKey("ai_response_mode")
        val ACTIVE_GEMINI_MODEL = stringPreferencesKey("active_gemini_model")
        val ACTIVE_OPENROUTER_MODEL = stringPreferencesKey("active_openrouter_model")
        val LECTURER_FIRST_MODE = booleanPreferencesKey("lecturer_first_mode")
        val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
    }

    val configFlow: Flow<AcademicUserConfig> = context.academicDataStore.data.map { prefs ->
        AcademicUserConfig(
            institutionName = prefs[Keys.INSTITUTION_NAME] ?: AcademicDefaults.INSTITUTION_NAME,
            programmeCode = prefs[Keys.PROGRAMME_CODE] ?: AcademicDefaults.PROGRAMME_CODE,
            programmeName = prefs[Keys.PROGRAMME_NAME] ?: AcademicDefaults.PROGRAMME_NAME,
            programmeShortName = prefs[Keys.PROGRAMME_SHORT_NAME] ?: AcademicDefaults.PROGRAMME_SHORT_NAME,
            studentDisplayName = prefs[Keys.STUDENT_DISPLAY_NAME] ?: "",
            registrationNumber = prefs[Keys.REGISTRATION_NUMBER] ?: "",
            activeYearNumber = prefs[Keys.ACTIVE_YEAR_NUMBER] ?: 1,
            activeSemesterNumber = prefs[Keys.ACTIVE_SEMESTER_NUMBER] ?: 1,
            totalYears = prefs[Keys.TOTAL_YEARS] ?: AcademicDefaults.DEFAULT_TOTAL_YEARS,
            dailyStudyTargetMinutes = prefs[Keys.DAILY_TARGET_MINUTES]
                ?: AcademicDefaults.DEFAULT_DAILY_TARGET_MINUTES,
            aiProvider = prefs[Keys.AI_PROVIDER] ?: AiConfig.Provider.AUTO,
            aiResponseMode = prefs[Keys.AI_RESPONSE_MODE] ?: AiConfig.ResponseMode.BALANCED.name,
            activeGeminiModel = prefs[Keys.ACTIVE_GEMINI_MODEL] ?: AiConfig.DEFAULT_GEMINI_MODEL,
            activeOpenRouterModel = prefs[Keys.ACTIVE_OPENROUTER_MODEL] ?: AiConfig.DEFAULT_OPENROUTER_MODEL,
            lecturerFirstModeEnabled = prefs[Keys.LECTURER_FIRST_MODE] ?: true,
            darkThemeEnabled = prefs[Keys.DARK_THEME_ENABLED] ?: true
        )
    }

    suspend fun setActiveAcademicPeriod(yearNumber: Int, semesterNumber: Int) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_YEAR_NUMBER] = yearNumber.coerceAtLeast(1)
            prefs[Keys.ACTIVE_SEMESTER_NUMBER] = semesterNumber.coerceAtLeast(1)
        }
    }

    suspend fun updateStudentProfile(displayName: String, registrationNumber: String) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.STUDENT_DISPLAY_NAME] = displayName.trim()
            prefs[Keys.REGISTRATION_NUMBER] = registrationNumber.trim()
        }
    }

    suspend fun updateProgrammeIdentity(
        institutionName: String,
        programmeCode: String,
        programmeName: String,
        programmeShortName: String,
        totalYears: Int
    ) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.INSTITUTION_NAME] = institutionName.trim().ifBlank { AcademicDefaults.INSTITUTION_NAME }
            prefs[Keys.PROGRAMME_CODE] = programmeCode.trim().ifBlank { AcademicDefaults.PROGRAMME_CODE }
            prefs[Keys.PROGRAMME_NAME] = programmeName.trim().ifBlank { AcademicDefaults.PROGRAMME_NAME }
            prefs[Keys.PROGRAMME_SHORT_NAME] =
                programmeShortName.trim().ifBlank { AcademicDefaults.PROGRAMME_SHORT_NAME }
            prefs[Keys.TOTAL_YEARS] = totalYears.coerceIn(1, 6)
        }
    }

    suspend fun setDailyStudyTargetMinutes(minutes: Int) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.DAILY_TARGET_MINUTES] = minutes.coerceIn(10, 720)
        }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME_ENABLED] = enabled
        }
    }

    suspend fun setLecturerFirstMode(enabled: Boolean) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.LECTURER_FIRST_MODE] = enabled
        }
    }

    suspend fun setAiProvider(provider: String) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = provider.trim().ifBlank { AiConfig.Provider.AUTO }
        }
    }

    suspend fun setAiResponseMode(mode: AiConfig.ResponseMode) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.AI_RESPONSE_MODE] = mode.name
        }
    }

    suspend fun setActiveGeminiModel(modelId: String) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_GEMINI_MODEL] = modelId.trim().ifBlank { AiConfig.DEFAULT_GEMINI_MODEL }
        }
    }

    suspend fun setActiveOpenRouterModel(modelId: String) {
        context.academicDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_OPENROUTER_MODEL] = modelId.trim().ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL }
        }
    }
}
