package com.studioguu.nenkanyarikuri.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studioguu.nenkanyarikuri.data.SettingsRepository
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
        // Both at once: the splash lasts the longer of the two. Kept in the view model, so that
        // turning the device does not start the wait over.
        viewModelScope.launch {
            coroutineScope {
                launch { settings.prepare() }
                launch { delay(SPLASH_MILLIS) }
            }
            splashDone = true
        }
    }

    fun finishOnboarding() {
        viewModelScope.launch { settings.setOnboardingDone() }
    }

    private companion object {
        const val SPLASH_MILLIS = 2_000L
    }
}
