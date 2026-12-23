package com.kosic.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kosic.app.backend.data.LocaleManagerHelper
import com.kosic.app.backend.state.MainViewModel
import com.kosic.app.frontend.KosicRoot
import com.kosic.app.frontend.theme.KosicTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManagerHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.ui.collectAsState()
            KosicTheme(
                themeMode = uiState.settings.themeMode,
                dynamicColor = uiState.settings.dynamicColor,
                palette = uiState.settings.palette,
            ) {
                KosicRoot(viewModel = viewModel)
            }
        }
    }
}
