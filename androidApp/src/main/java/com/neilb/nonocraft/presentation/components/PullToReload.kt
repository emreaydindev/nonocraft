package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/** Pull to refresh around a scrolling page; the spinner stays until [onReload] returns. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToReload(onReload: suspend () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    var reloading by remember { mutableStateOf(false) }
    PullToRefreshBox(
        isRefreshing = reloading,
        onRefresh = {
            scope.launch {
                reloading = true
                try { onReload() } finally { reloading = false }
            }
        },
        modifier = modifier,
        content = content,
    )
}
