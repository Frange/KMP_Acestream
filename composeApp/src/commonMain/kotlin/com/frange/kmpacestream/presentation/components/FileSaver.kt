package com.frange.kmpacestream.presentation.components

import androidx.compose.runtime.Composable

/** Returns a function that asks the user where to save a text file and writes it there. */
@Composable
expect fun rememberFileSaver(): (suggestedName: String, content: String) -> Unit
