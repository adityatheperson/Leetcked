package com.leetcked.app.domain

import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RestrictionManagerTest {
    @Test fun blocksRestrictedPackageWhileLocked() = runTest {
        val fixture = fixture()
        assertTrue(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun permitsUnrestrictedPackageWhileLocked() = runTest {
        val fixture = fixture()
        assertFalse(fixture.manager.shouldBlock("com.unrestricted"))
    }

    @Test fun permitsAllSelectedPackagesWhileUnlocked() = runTest {
        val fixture = fixture()
        fixture.local.selectAll(setOf(Restricted, "com.restricted.two"), fixture.clock.now)
        fixture.complete()
        runCurrent()
        assertFalse(fixture.manager.shouldBlock(Restricted))
        assertFalse(fixture.manager.shouldBlock("com.restricted.two"))
    }

    @Test fun disabledRestrictionsPermitSelectedPackage() = runTest {
        val fixture = fixture()
        fixture.local.updateSettings { it.copy(enabled = false) }
        runCurrent()
        assertFalse(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun changingEssentialRoleImmediatelyPermitsSelectedPackage() = runTest {
        val fixture = fixture()
        assertTrue(fixture.manager.shouldBlock(Restricted))
        fixture.essential.add(Restricted)
        assertFalse(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun disabledAccessibilityStatusPermitsSelectedPackage() = runTest {
        val fixture = fixture()
        fixture.accessibility.value = AccessibilityStatus(enabled = false)
        runCurrent()
        assertFalse(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun activeEmergencyBypassPermitsSelectedPackage() = runTest {
        val fixture = fixture()
        fixture.bypass()
        runCurrent()
        assertNotNull(fixture.manager.state.value.activeBypass)
        assertTrue(fixture.manager.state.value.bypassUsedToday)
        assertFalse(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun bypassExpiresAndBlocksWithoutAnotherForegroundEvent() = runTest {
        val fixture = fixture()
        fixture.bypass()
        runCurrent()
        fixture.clock.now = fixture.clock.now.plusSeconds(300)
        advanceTimeBy(300_000)
        runCurrent()
        assertNull(fixture.manager.state.value.activeBypass)
        assertTrue(fixture.manager.state.value.bypassUsedToday)
        assertTrue(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun restartedManagerLoadsValidOfflineUnlock() = runTest {
        val fixture = fixture()
        fixture.complete()
        val restarted = manager(fixture)
        runCurrent()
        assertNotNull(restarted.state.value.completion)
        assertFalse(restarted.shouldBlock(Restricted))
    }

    @Test fun restartedManagerIgnoresExpiredPersistedUnlock() = runTest {
        val fixture = fixture()
        fixture.complete()
        fixture.clock.now = fixture.clock.now.plusSeconds(86_400)
        val restarted = manager(fixture)
        runCurrent()
        assertNull(restarted.state.value.completion)
        assertTrue(restarted.shouldBlock(Restricted))
    }

    @Test fun midnightExpiresCurrentUnlockOnSchedule() = runTest {
        val fixture = fixture(Instant.parse("2026-12-28T23:59:59Z"))
        fixture.complete()
        runCurrent()
        assertFalse(fixture.manager.shouldBlock(Restricted))
        fixture.clock.now = fixture.clock.now.plusSeconds(1)
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(fixture.manager.state.value.locked)
        assertTrue(fixture.manager.shouldBlock(Restricted))
    }

    @Test fun verifiedCompletionReplacesEmergencyBypass() = runTest {
        val fixture = fixture()
        fixture.bypass()
        fixture.clock.now = fixture.clock.now.plusSeconds(1)
        fixture.complete()
        runCurrent()
        assertNotNull(fixture.manager.state.value.completion)
        assertNull(fixture.manager.state.value.activeBypass)
        assertTrue(fixture.manager.state.value.bypassUsedToday)
        assertFalse(fixture.manager.shouldBlock(Restricted))
        fixture.local.updateSettings { it.copy(username = "changed") }
        runCurrent()
        assertTrue(fixture.manager.shouldBlock(Restricted))
    }

    private suspend fun TestScope.fixture(time: Instant = Instant.parse("2026-12-28T12:00:00Z")): Fixture {
        val fixture = Fixture(
            TestLocalState(), MutableClock(time), MutableStateFlow(AccessibilityStatus(true, true)), mutableSetOf(),
        )
        fixture.local.setSelected(Restricted, true, time)
        fixture.manager = manager(fixture)
        runCurrent()
        return fixture
    }

    private fun TestScope.manager(fixture: Fixture) = RestrictionManager(
        fixture.local, fixture.clock, { fixture.clock.zone }, { fixture.essential }, fixture.accessibility, backgroundScope,
    )

    private class Fixture(
        val local: TestLocalState,
        val clock: MutableClock,
        val accessibility: MutableStateFlow<AccessibilityStatus>,
        val essential: MutableSet<String>,
    ) {
        lateinit var manager: RestrictionManager
        suspend fun complete() {
            val result = DailyVerificationEngine(clock).evaluate(
                "developer", ZoneId.of("UTC"), listOf(accepted(clock.now)), emptyList(),
            ) as VerificationResult.Verified
            local.storeVerification("developer", listOf(result.submission), result, clock.now)
        }

        suspend fun bypass() {
            local.addBypass(EmergencyBypass(clock.now, clock.now.plusSeconds(300), localDate(clock.now, clock.zone)))
        }
    }

    private companion object {
        const val Restricted = "com.test.restricted"
    }
}
