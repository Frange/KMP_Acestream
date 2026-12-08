package com.frange.zigurat.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

@Composable
actual fun rememberIsTablet(): Boolean = LocalConfiguration.current.smallestScreenWidthDp >= 600
