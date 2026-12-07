package com.frange.zigurat

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.frange.zigurat.presentation.main.MainScreen
import org.koin.compose.KoinContext

@Composable
fun App(isFullscreen: Boolean = false, onToggleFullscreen: () -> Unit = {}) {
    KoinContext {
        MaterialTheme {
            MainScreen(isFullscreen = isFullscreen, onToggleFullscreen = onToggleFullscreen)
        }
    }
}
