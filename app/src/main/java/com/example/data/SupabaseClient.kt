package com.example.data

import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.StudyGoalEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface SupabaseApiService {
    @POST("rest/v1/books")
    suspend fun upsertBooks(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") resolution: String = "resolution=merge-duplicates",
        @Body books: List<Book>
    )

    @POST("rest/v1/media_resources")
    suspend fun upsertMediaResources(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") resolution: String = "resolution=merge-duplicates",
        @Body resources: List<MediaResource>
    )

    @POST("rest/v1/academic_units")
    suspend fun upsertAcademicUnits(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") resolution: String = "resolution=merge-duplicates",
        @Body units: List<AcademicUnitEntity>
    )

    @POST("rest/v1/study_documents")
    suspend fun upsertStudyDocuments(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") resolution: String = "resolution=merge-duplicates",
        @Body documents: List<StudyDocumentEntity>
    )

    @POST("rest/v1/study_goals")
    suspend fun upsertStudyGoals(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") resolution: String = "resolution=merge-duplicates",
        @Body goals: List<StudyGoalEntity>
    )
}

object SupabaseClient {
    var projectUrl: String? = null
    var anonKey: String? = null

    fun isConfigured(): Boolean {
        return !projectUrl.isNullOrBlank() && !anonKey.isNullOrBlank()
    }

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun getService(): SupabaseApiService? {
        val url = projectUrl ?: return null
        val formattedUrl = if (url.endsWith("/")) url else "$url/"
        return try {
            Retrofit.Builder()
                .baseUrl(formattedUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(SupabaseApiService::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
