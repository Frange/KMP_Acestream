package com.frange.kmpacestream.presentation.main

/** Lets shared code ask the platform to restart the local engine (set by each platform at startup). */
object EngineControl {
    @Volatile
    var restart: () -> Unit = {}
}
