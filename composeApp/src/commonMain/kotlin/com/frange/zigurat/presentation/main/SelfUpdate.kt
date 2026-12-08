package com.frange.zigurat.presentation.main

/**
 * Updating the app in place: download the new version next to the running one, then swap the files and restart.
 * Provided by the desktop app (Windows / macOS); Android uses the system installer instead.
 */
interface SelfUpdateBackend {
    /** False when this copy cannot replace itself (run from an IDE, read-only folder, unknown layout). */
    fun supported(): Boolean

    /** Downloads, verifies and unpacks the new version. [onProgress] gets 0..100. */
    suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): kotlin.Result<Unit>

    /** Starts the helper that replaces the files once this process ends. The caller must exit right after. */
    fun applyAndRestart(): kotlin.Result<Unit>
}

object SelfUpdate {
    var backend: SelfUpdateBackend? = null
}
