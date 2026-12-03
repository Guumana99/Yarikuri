package com.studioguu.nenkanyarikuri.data

import com.studioguu.nenkanyarikuri.data.local.SettingsDao
import com.studioguu.nenkanyarikuri.data.local.SettingsEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class SettingsRepository @Inject constructor(private val dao: SettingsDao) {
    val settings: Flow<SettingsEntity> = dao.observe().map { it ?: SettingsEntity() }

    suspend fun setOnboardingDone() = dao.setOnboardingDone()
}
