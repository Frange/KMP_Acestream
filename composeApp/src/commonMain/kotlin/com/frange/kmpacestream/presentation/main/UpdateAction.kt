package com.frange.kmpacestream.presentation.main

import androidx.compose.runtime.Composable

/**
 * What "Descargar" does for an available update. Desktop opens the download in the browser;
 * Android downloads the APK and hands it to the system installer.
 */
@Composable
expect fun rememberUpdateAction(): (UpdateInfo) -> Unit
