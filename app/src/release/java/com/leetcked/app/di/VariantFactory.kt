package com.leetcked.app.di

import com.leetcked.app.data.LeetCodeGraphQl
import com.leetcked.app.data.RoomLocalState
import java.time.Clock
import kotlinx.coroutines.sync.Mutex

@Suppress("UNUSED_PARAMETER")
internal fun createBuildVariant(
    local: RoomLocalState,
    stateMutation: Mutex,
    refresh: () -> Unit,
): BuildVariant {
    val clock = Clock.systemUTC()
    return BuildVariant(clock, LeetCodeGraphQl(clock), null)
}
