package com.frange.zigurat.shared.domain.repository

interface PreferenceSyncListener {
    fun onPreferencesChanged(
        selectedParkId: Int?,
        favoriteParkIds: Set<Int>,
        favoriteRideIds: Set<Int>
    )
}