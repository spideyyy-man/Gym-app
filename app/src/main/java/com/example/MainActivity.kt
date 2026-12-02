package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.time.SystemClockProvider
import com.example.data.local.TrainingDatabase
import com.example.data.repository.TrainingRepository
import com.example.navigation.TrainingApp
import com.example.ui.theme.TrainingAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val database = TrainingDatabase.getInstance(applicationContext)
        val clock = SystemClockProvider()
        val repository = TrainingRepository(
            dao = database.trainingDao(),
            clock = clock,
        )

        setContent {
            TrainingAppTheme {
                TrainingApp(
                    repository = repository,
                    clock = clock,
                )
            }
        }
    }
}
