package com.leetcked.app.di

import com.leetcked.app.domain.DebugControls
import com.leetcked.app.domain.LeetCodeSource
import java.time.Clock

internal data class BuildVariant(
    val clock: Clock,
    val source: LeetCodeSource,
    val debug: DebugControls?,
)
