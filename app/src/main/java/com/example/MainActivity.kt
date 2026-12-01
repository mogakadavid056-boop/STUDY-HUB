package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.StudyDatabase
import com.example.data.StudyRepository
import com.example.ui.StudyHubApp
import com.example.ui.StudyViewModel
import com.example.ui.StudyViewModelFactory
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize local Room databases
        val database = StudyDatabase.getDatabase(applicationContext)
        val mediaDatabase = com.example.data.MediaDatabase.getDatabase(applicationContext)
        val repository = StudyRepository(database.studyDao(), mediaDatabase.mediaDao())
        
        // Create the ViewModel using our Factory
        val viewModelFactory = StudyViewModelFactory(repository)
        val viewModel = ViewModelProvider(this, viewModelFactory)[StudyViewModel::class.java]
        
        // Load custom Gemini API key fallback if stored
        viewModel.loadCustomApiKey(applicationContext)
        viewModel.loadSupabaseConfig(applicationContext)

        enableEdgeToEdge()
        
        setContent {
            MyApplicationTheme {
                StudyHubApp(viewModel = viewModel)
            }
        }
    }
}
