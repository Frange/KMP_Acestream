package com.frange.kmpacestream.presentation.main

import kotlinx.coroutines.flow.MutableStateFlow

/** Links received from the OS (acestream:// handler / launch arguments) waiting to be played. */
object LaunchLinks {
    val pending = MutableStateFlow<String?>(null)
}
