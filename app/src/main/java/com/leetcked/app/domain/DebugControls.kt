package com.leetcked.app.domain

import kotlinx.coroutines.flow.StateFlow

interface DebugControls {
    val scenario: StateFlow<DebugScenario>
    fun setScenario(scenario: DebugScenario)
    suspend fun resetToday()
    fun simulateExpiration()
    suspend fun resetBypass()
}
