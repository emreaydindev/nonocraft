package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.presentation.navigation.SharedPuzzleState
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * App-wide holder for a shared puzzle link that came in (D§13). One per process, because a link can
 * arrive before the dashboard exists (splash, onboarding, sign-in) and every `AppViewModel` must see it.
 */
class SharedLinkStore {
    val state = MutableStateFlow(SharedPuzzleState())
}
