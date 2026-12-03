package com.studioguu.nenkanyarikuri.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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

    fun finishOnboarding() {
        viewModelScope.launch { settings.setOnboardingDone() }
    }
}
