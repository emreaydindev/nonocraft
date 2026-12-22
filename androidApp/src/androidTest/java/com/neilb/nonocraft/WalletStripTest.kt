package com.neilb.nonocraft

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.neilb.nonocraft.presentation.screens.dashboard.playground.WalletStrip
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The refill timer once broke into one character per line on narrow phones and stretched the card. */
class WalletStripTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun theStripStaysLowAtEveryWidthAndFontScale() {
        val cases = listOf(284, 324, 375).flatMap { w -> listOf(1f, 1.3f, 2f).map { w to it } }
        rule.setContent {
            Column {
                cases.forEachIndexed { i, (width, scale) ->
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                        Column(Modifier.requiredWidth(width.dp).testTag("case$i")) {
                            WalletStrip(stars = 1243, hasWallet = true, crystals = 3, crystalCap = 5, unlimitedCrystals = false, hints = 14, refillSecondsLeft = 1719, onOpenLeaderboard = {})
                        }
                    }
                }
            }
        }
        cases.forEachIndexed { i, case ->
            val height = rule.onNodeWithTag("case$i").getUnclippedBoundsInRoot().height
            assertTrue("$case is $height high", height <= 130.dp)
        }
    }
}
