package com.frange.zigurat.presentation.main

import androidx.compose.runtime.Composable

/** True on an Android tablet (shortest screen side of 600 dp or more); false on phones and on the desktop. */
@Composable
expect fun rememberIsTablet(): Boolean
