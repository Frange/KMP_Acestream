package com.frange.kmpacestream.presentation.components

/**
 * What a player knows about its own buffering.
 * [aheadMs] is the playable data buffered beyond the current position, or -1 when the player cannot tell.
 * [stalls] counts playback interruptions since the player started; [stalledNow] is true while it is waiting for data.
 */
data class PlayerHealth(val aheadMs: Long = -1, val stalls: Int = 0, val stalledNow: Boolean = false)
