package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.GendevAudioBibleApp
import com.example.ui.theme.GendevAudioBibleTheme
import com.example.viewmodel.GendevBibleViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before UI/ViewModels.
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge full-bleed layout.
        enableEdgeToEdge()

        setContent {
            val viewModel: GendevBibleViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            LaunchedEffect(viewModel) {
                viewModel.sleepTimerExitEvent.collect {
                    finishAndRemoveTask()
                }
            }

            GendevAudioBibleTheme(themeMode = settings.themeMode) {
                GendevAudioBibleApp(viewModel = viewModel)
            }
        }
    }
}
