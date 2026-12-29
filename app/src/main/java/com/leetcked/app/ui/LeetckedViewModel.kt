package com.leetcked.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leetcked.app.LeetckedApplication
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.ProfileResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class UsernameValidation(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val result: ProfileResult? = null,
)

internal class LeetckedViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as LeetckedApplication).container

    val restriction = container.restrictions.state
    val verification = container.verification.state
    val installedApps = container.apps.apps
    val clock = container.clock
    val debug = container.debug

    private val mutableUsername = MutableStateFlow(UsernameValidation())
    val username = mutableUsername.asStateFlow()
    private val mutableFinishing = MutableStateFlow(false)
    val finishing = mutableFinishing.asStateFlow()
    private val mutableMessages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages = mutableMessages.asSharedFlow()
    private var validationJob: Job? = null

    fun refresh() = container.refresh()

    fun editUsername() {
        if (mutableUsername.value.saving) return
        validationJob?.cancel()
        mutableUsername.value = UsernameValidation()
    }

    fun validateUsername(input: String) {
        if (mutableUsername.value.saving) return
        validationJob?.cancel()
        mutableUsername.value = UsernameValidation(loading = true)
        validationJob = viewModelScope.launch {
            val result = try {
                container.validateUsername(input)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                ProfileResult.Failure(LeetCodeError(LeetCodeErrorKind.UNEXPECTED))
            }
            mutableUsername.value = UsernameValidation(result = result)
        }
    }

    fun connectUsername(username: String) {
        if (mutableUsername.value.saving) return
        mutableUsername.value = mutableUsername.value.copy(saving = true)
        viewModelScope.launch {
            try {
                container.connectUsername(username)
                mutableUsername.value = UsernameValidation(saved = true)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                mutableUsername.value = mutableUsername.value.copy(saving = false)
                mutableMessages.emit("Could not save the username. Try again.")
            }
        }
    }

    fun finishSetup(enable: Boolean) {
        if (mutableFinishing.value) return
        mutableFinishing.value = true
        perform("Could not finish setup. Try again.") {
            try {
                if (enable) container.setEnabled(true)
                container.finishOnboarding()
            } finally {
                mutableFinishing.value = false
            }
        }
    }

    fun verify() {
        container.verify()
    }

    fun setSelected(packageName: String, selected: Boolean) =
        perform("Could not save the app selection.") { container.setSelected(packageName, selected) }

    fun selectAll() = perform("Could not select all apps.") { container.selectAll() }
    fun clearSelection() = perform("Could not clear the app selection.") { container.clearSelection() }
    fun setAllowance(minutes: Int) =
        perform("Could not save the time limit.") { container.setAllowance(minutes) }

    fun setEnabled(enabled: Boolean) =
        perform("Could not change restriction settings.") { container.setEnabled(enabled) }

    fun clearData() = perform("Could not clear local data.") { container.clearData() }

    fun startBypass() = perform("Could not start emergency access. Try again.") {
        if (!container.startBypass()) {
            mutableMessages.emit("Emergency access is no longer available today.")
        }
    }

    private fun perform(errorMessage: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                mutableMessages.emit(errorMessage)
            }
        }
    }
}
