package com.leetcked.app.platform

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import java.text.Collator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledApp(val packageName: String, val label: String, val icon: Drawable)

class InstalledApps(
    private val context: Context,
    scope: CoroutineScope,
    private val onChanged: () -> Unit,
) {
    private val manager = context.packageManager
    private val mutableApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps = mutableApps.asStateFlow()

    private val refreshes = MutableStateFlow(0L)
    private val essential = MutableStateFlow(builtInExclusions + context.packageName)

    init {
        scope.launch {
            refreshes.collectLatest {
                val (exclusions, candidates) = withContext(Dispatchers.IO) { discover() }
                essential.value = exclusions
                mutableApps.value = candidates
                onChanged()
            }
        }
    }

    fun refresh() {
        refreshes.update { it + 1 }
    }

    fun essentialPackages(): Set<String> = essential.value

    /** Look up a label and icon from the already resolved launcher list. */
    fun app(packageName: String): InstalledApp? = apps.value.firstOrNull { it.packageName == packageName }

    private fun discover(): Pair<Set<String>, List<InstalledApp>> {
        val exclusions = try {
            resolveExclusions()
        } catch (_: RuntimeException) {
            return essential.value to emptyList()
        }
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val collator = Collator.getInstance()
        val candidates = try {
            query(launcher)
                .distinctBy { it.activityInfo.packageName }
                .filterNot { it.activityInfo.packageName in exclusions }
                .mapNotNull { resolved ->
                    try {
                        val info = resolved.activityInfo.applicationInfo
                        InstalledApp(info.packageName, info.loadLabel(manager).toString(), info.loadIcon(manager))
                    } catch (_: RuntimeException) {
                        // A package may disappear while the launcher list is being resolved.
                        null
                    }
                }
                .sortedWith { first, second ->
                    val byLabel = collator.compare(first.label, second.label)
                    if (byLabel == 0) first.packageName.compareTo(second.packageName) else byLabel
                }
        } catch (_: RuntimeException) {
            emptyList()
        }
        return exclusions to candidates
    }

    private fun resolveExclusions(): Set<String> = buildSet {
        addAll(builtInExclusions)
        add(context.packageName)
        // All installed home candidates are excluded so a launcher switch is safe immediately.
        addAll(packagesFor(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)))
        addAll(packagesFor(Intent(Settings.ACTION_SETTINGS)))
        addAll(packagesFor(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
        addAll(packagesFor(Intent("android.intent.action.CALL_EMERGENCY")))
        addAll(packagesFor(Intent("android.intent.action.EMERGENCY_DIAL")))
        addAll(packagesFor(Intent("android.intent.action.MANAGE_PERMISSIONS")))
        addAll(packagesFor(Intent("android.intent.action.MANAGE_APP_PERMISSIONS")))
        addAll(packagesFor(Intent(Intent.ACTION_VIEW).setType("application/vnd.android.package-archive")))
        val telecom = context.getSystemService(TelecomManager::class.java)
        runCatching { telecom?.defaultDialerPackage }.getOrNull()?.let(::add)
        val inputMethods = context.getSystemService(InputMethodManager::class.java)
        addAll(runCatching { inputMethods?.enabledInputMethodList.orEmpty().map { it.packageName } }.getOrDefault(emptyList()))
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let(::add)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { telecom?.systemDialerPackage }.getOrNull()?.let(::add)
            val roles = context.getSystemService(RoleManager::class.java)
            // The default dialer is obtained from TelecomManager because role-holder listing is privileged.
            if (roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true) {
                val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                runCatching { resolveDefault(home)?.activityInfo?.packageName }.getOrNull()?.let(::add)
            }
        }
    }

    private fun packagesFor(intent: Intent): Set<String> = runCatching {
        query(intent).map { it.activityInfo.packageName }.toSet()
    }.getOrDefault(emptySet())

    private fun query(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            manager.queryIntentActivities(intent, 0)
        }

    private fun resolveDefault(intent: Intent): ResolveInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            manager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }

    private companion object {
        val builtInExclusions = setOf(
            "android",
            "com.android.settings",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.providers.settings",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.android.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
        )
    }
}
