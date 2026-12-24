package com.studioguu.nenkanyarikuri.data

import androidx.room.withTransaction
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.SettingsEntity
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.StoreReviewRule
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class SettingsRepository @Inject constructor(private val db: AppDatabase) {
    private val dao = db.settingsDao()

    val settings: Flow<SettingsEntity> = dao.observe().map { it ?: SettingsEntity() }

    /** Opens (and if needed creates or migrates) the database, and counts today as a day of use. */
    suspend fun prepare(today: LocalDate = LocalDate.now()) = update {
        if (it.lastUseDay == today.toEpochDay()) it
        else it.copy(useDays = it.useDays + 1, lastUseDay = today.toEpochDay())
    }

    suspend fun setMonthRule(startDay: Int, shift: HolidayShift, naming: MonthNaming) {
        MonthRule(startDay, shift, naming) // rejects a start day outside the choices
        update { it.copy(monthStartDay = startDay, holidayShift = shift, monthNaming = naming) }
    }

    suspend fun setCardEnabled(enabled: Boolean) = update { it.copy(cardEnabled = enabled) }

    suspend fun setPaydayNoticeEnabled(enabled: Boolean) = update { it.copy(paydayNoticeEnabled = enabled) }

    /** Ignores a value outside 1..100. */
    suspend fun setCompareThreshold(percent: Int) {
        if (percent !in Rules.MIN_THRESHOLD..Rules.MAX_THRESHOLD) return
        update { it.copy(compareThreshold = percent) }
    }

    suspend fun setOnboardingDone() = update { it.copy(onboardingDone = true) }

    /**
     * Whether to ask for a review now, after a happy moment. A yes is noted at once, so that the
     * next moment does not ask again.
     */
    suspend fun claimReviewRequest(now: Long = System.currentTimeMillis()): Boolean = db.withTransaction {
        val current = dao.get() ?: return@withTransaction false
        val due = StoreReviewRule.canAsk(current.onboardingDone, current.useDays, current.reviewAskedAt, now)
        if (due) dao.upsert(current.copy(reviewAskedAt = now))
        due
    }

    private suspend fun update(change: (SettingsEntity) -> SettingsEntity) {
        db.withTransaction {
            val current = dao.get() ?: SettingsEntity()
            dao.upsert(change(current))
        }
    }
}
