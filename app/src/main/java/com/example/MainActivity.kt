package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.DukaanAppShell
import com.example.ui.theme.Dukaan360Theme
import com.example.util.ProvideAppLanguage
import com.example.viewmodel.DukaanViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: DukaanViewModel = viewModel(
                factory = DukaanViewModel.factory(applicationContext)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            ProvideAppLanguage(language = uiState.businessProfile.language) {
                Dukaan360Theme(darkTheme = uiState.isDarkMode) {
                    DukaanAppShell(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
