package com.frange.kmpacestream.presentation.main

/** Lets platform code (for example Android's Picture-in-Picture) know whether a stream is on screen. */
object PlaybackFlags {
    @Volatile
    var playing: Boolean = false
}
