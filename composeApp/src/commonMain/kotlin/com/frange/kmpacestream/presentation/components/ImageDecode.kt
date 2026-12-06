package com.frange.kmpacestream.presentation.components

import androidx.compose.ui.graphics.ImageBitmap

/** Decodes PNG/JPEG/WebP bytes, downscaled so the longest side is at most about [maxSize] px. Null if unsupported. */
expect fun decodeImageBytes(bytes: ByteArray, maxSize: Int): ImageBitmap?
