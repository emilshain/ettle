package io.github.emilshain.ettle.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun flexibleTopBarScrollBehavior(): TopAppBarScrollBehavior =
    if (LocalReduceMotion.current) {
        // The scroll gesture itself changes the bar height, even with a snap motion scheme.
        TopAppBarDefaults.pinnedScrollBehavior()
    } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    }
