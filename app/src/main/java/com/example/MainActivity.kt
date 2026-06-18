package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.database.AppDatabase
import com.example.data.repository.QuestionSolverRepository
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.SolvedQuestionViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 1. Initialize DB and Repository layers
        val database = AppDatabase.getDatabase(applicationContext)
        val dao = database.solvedQuestionDao()
        val repository = QuestionSolverRepository(applicationContext, dao)

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // 2. Build the SolvedQuestionViewModel with custom factory
                    val solverViewModel: SolvedQuestionViewModel = viewModel(
                        factory = SolvedQuestionViewModel.Factory(repository)
                    )

                    // 3. Render modern HomeScreen
                    HomeScreen(viewModel = solverViewModel)
                }
            }
        }
    }
}
