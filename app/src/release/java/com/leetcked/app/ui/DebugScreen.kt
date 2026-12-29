package com.leetcked.app.ui

import androidx.compose.runtime.Composable
import com.leetcked.app.domain.DebugControls
import com.leetcked.app.domain.RestrictionState
import com.leetcked.app.domain.VerificationUiState
import java.time.Instant

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun DebugScreen(
    controls: DebugControls,
    state: RestrictionState,
    verification: VerificationUiState,
    now: Instant,
    onVerify: () -> Unit,
) = Unit
