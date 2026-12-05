package com.studioguu.nenkanyarikuri.ui

import android.os.Process
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.domain.splashRemaining
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {
    /** Null until the settings have been read from the database. */
    val onboardingDone: StateFlow<Boolean?> = settings.settings
        .map<_, Boolean?> { it.onboardingDone }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var splashDone = false

    /** The splash screen stays until this turns true. */
    val isReady: Boolean get() = splashDone && onboardingDone.value != null

    init {
        // Both at once: the splash lasts the longer of the two, its two seconds counted from the
        // start of the launch. Kept in the view model, so that turning the device does not start
        // the wait over.
        val launchStartedAt = LaunchClock.take()
        viewModelScope.launch {
            coroutineScope {
                launch { settings.prepare() }
                launch { delay(splashRemaining(launchStartedAt, SystemClock.elapsedRealtime())) }
            }
            splashDone = true
        }
    }

    fun finishOnboarding() {
        viewModelScope.launch { settings.setOnboardingDone() }
    }
}

/** When the launch under way began. */
private object LaunchClock {
    private var processStartTaken = false

    /** The start of the process for the first launch in it; now for a later one (reopened, still running). */
    fun take(): Long {
        if (processStartTaken) return SystemClock.elapsedRealtime()
        processStartTaken = true
        return Process.getStartElapsedRealtime()
    }
}
