package com.frange.kmpacestream.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler

@Composable
actual fun rememberUpdateAction(): (UpdateInfo) -> Unit {
    val uriHandler = LocalUriHandler.current
    return remember(uriHandler) { { info -> uriHandler.openUri(info.downloadUrl ?: info.pageUrl) } }
}
