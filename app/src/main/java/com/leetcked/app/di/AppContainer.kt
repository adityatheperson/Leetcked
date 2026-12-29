package com.leetcked.app.di

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.leetcked.app.data.LeetckedDatabase
import com.leetcked.app.data.RoomLocalState
import com.leetcked.app.data.validUsername
import com.leetcked.app.domain.AccessibilityStatus
import com.leetcked.app.domain.DailyVerificationEngine
import com.leetcked.app.domain.EmergencyBypass
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.ProfileResult
import com.leetcked.app.domain.RestrictionManager
import com.leetcked.app.domain.Settings
import com.leetcked.app.domain.VerificationController
import com.leetcked.app.domain.bypassUsedOn
import com.leetcked.app.domain.isBypassActive
import com.leetcked.app.domain.localDate
import com.leetcked.app.platform.InstalledApps
import com.leetcked.app.service.LeetckedAccessibilityService
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.preferences by preferencesDataStore(name = "leetcked_settings")

class AppContainer(private val context: Context) {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stateMutation = Mutex()
    private val database = Room.databaseBuilder(context, LeetckedDatabase::class.java, "leetcked.db").build()
    private val local = RoomLocalState(database, context.preferences)
    private val variant = createBuildVariant(local, stateMutation, ::onDebugChanged)
    val clock = variant.clock
    val debug = variant.debug
    private val accessibility = MutableStateFlow(AccessibilityStatus())
    private val accessibilityManager = context.getSystemService(AccessibilityManager::class.java)
    private val serviceComponent = ComponentName(context, LeetckedAccessibilityService::class.java)
    val apps = InstalledApps(context, scope, ::onAppsChanged)
    val restrictions = RestrictionManager(local, clock, ZoneId::systemDefault, apps::essentialPackages, accessibility, scope)
    val verification = VerificationController(local, variant.source, clock, ZoneId::systemDefault, stateMutation, scope)
    private val verificationEngine = DailyVerificationEngine(clock)

    init {
        watchPlatformChanges()
        refreshAccessibility()
    }

    fun refresh() {
        refreshAccessibility()
        apps.refresh()
        restrictions.refresh()
    }

    fun refreshAccessibility() {
        val enabled = runCatching {
            accessibilityManager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { info ->
                    val service = info.resolveInfo.serviceInfo
                    ComponentName(service.packageName, service.name) == serviceComponent
                } == true
        }.getOrDefault(false)
        accessibility.update { it.copy(enabled = enabled) }
    }

    internal fun setServiceConnected(connected: Boolean) {
        refreshAccessibility()
        accessibility.update { it.copy(connected = connected) }
        restrictions.refresh()
    }

    suspend fun validateUsername(input: String): ProfileResult {
        val username = input.trim()
        if (!validUsername(username)) return ProfileResult.Failure(LeetCodeError(LeetCodeErrorKind.INVALID_INPUT))
        return variant.source.lookupProfile(username)
    }

    suspend fun connectUsername(username: String) {
        val normalized = username.trim().lowercase(Locale.ROOT)
        require(validUsername(normalized))
        stateMutation.withLock {
            local.updateSettings {
                if (it.username == normalized) it else {
                    it.copy(username = normalized, lastSync = null, accountRevision = it.accountRevision + 1)
                }
            }
            verification.clearFeedback()
        }
    }

    suspend fun finishOnboarding() {
        stateMutation.withLock { local.updateSettings { it.copy(onboardingComplete = true) } }
    }

    suspend fun chargeUsage(pkg: String, day: java.time.LocalDate, elapsed: Long) {
        stateMutation.withLock {
            local.updateSettings {
                if (it.username == null || day != localDate(clock.instant(), ZoneId.systemDefault())) it
                else it.chargeFor(pkg, day, elapsed)
            }
        }
    }

    suspend fun setEnabled(enabled: Boolean) {
        stateMutation.withLock {
            local.updateSettings { it.copy(enabled = enabled && it.username != null) }
        }
    }

    suspend fun setSelected(packageName: String, selected: Boolean, minutes: Int = 0) {
        stateMutation.withLock {
            if (selected && (apps.app(packageName) == null || packageName in apps.essentialPackages())) return@withLock
            if (selected) {
                val existing = packageName in restrictions.state.value.selectedPackages
                local.updateSettings { it.withLimit(packageName, minutes, existing) }
                if (existing) return@withLock
            }
            local.setSelected(packageName, selected, clock.instant())
        }
    }

    suspend fun selectAll(minutes: Int) {
        stateMutation.withLock {
            val packages = apps.apps.value.map { it.packageName }.toSet() - apps.essentialPackages()
            val added = packages - restrictions.state.value.selectedPackages
            local.updateSettings { settings -> added.fold(settings) { s, pkg -> s.withLimit(pkg, minutes) } }
            local.selectAll(packages, clock.instant())
        }
    }

    suspend fun clearSelection() = stateMutation.withLock { local.clearSelection() }

    suspend fun clearData() {
        stateMutation.withLock {
            local.updateSettings { Settings(accountRevision = it.accountRevision + 1) }
            local.clearHistory()
            verification.clearFeedback(resetCooldown = true)
        }
    }

    fun verify() = verification.verify()

    suspend fun startBypass(): Boolean = stateMutation.withLock {
        val config = local.readSettings()
        val username = config.username ?: return@withLock false
        if (!config.enabled) return@withLock false
        val history = local.readHistory(username)
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val today = localDate(now, zone)
        if (history.completions.any { verificationEngine.isCurrent(it, username, zone, now) } ||
            history.bypasses.any { bypassUsedOn(it, today, zone) || isBypassActive(it, now) }
        ) {
            return@withLock false
        }
        local.addBypass(EmergencyBypass(now, now.plusSeconds(5 * 60), today))
        true
    }

    private fun onAppsChanged() {
        // The first catalog load can complete while this container is being initialized.
        scope.launch { restrictions.refresh() }
    }

    private fun onDebugChanged() {
        verification.clearFeedback(resetCooldown = true)
        restrictions.refresh()
    }

    private fun watchPlatformChanges() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_TIME_CHANGED, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> restrictions.refresh()
                    Intent.ACTION_PACKAGE_FULLY_REMOVED -> {
                        val packageName = intent.data?.schemeSpecificPart ?: return
                        scope.launch { setSelected(packageName, false) }
                        apps.refresh()
                    }
                    else -> apps.refresh()
                }
            }
        }
        val timeAndRoles = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_LOCALE_CHANGED)
            addAction(TelecomManager.ACTION_DEFAULT_DIALER_CHANGED)
            addAction("android.intent.action.PREFERRED_ACTIVITY_CHANGED")
        }
        val packages = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, timeAndRoles, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(context, receiver, packages, ContextCompat.RECEIVER_EXPORTED)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshAccessibility()
                apps.refresh()
            }
        }
        listOf(
            AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            AndroidSettings.Secure.ACCESSIBILITY_ENABLED,
            AndroidSettings.Secure.DEFAULT_INPUT_METHOD,
        ).forEach { name ->
            context.contentResolver.registerContentObserver(AndroidSettings.Secure.getUriFor(name), false, observer)
        }
    }
}
