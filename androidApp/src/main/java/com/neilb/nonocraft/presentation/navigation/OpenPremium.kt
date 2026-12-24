package com.neilb.nonocraft.presentation.navigation

import androidx.compose.runtime.staticCompositionLocalOf

/** Opens the paywall from anywhere below the navigation host (a download without Pro). */
val LocalOpenPremium = staticCompositionLocalOf<() -> Unit> { {} }
