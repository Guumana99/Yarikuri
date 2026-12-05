package com.studioguu.nenkanyarikuri.data

import androidx.room.withTransaction
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.EntryEntity
import com.studioguu.nenkanyarikuri.data.local.EntryKind
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.SaveError
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The planned and actual amounts. */
@Singleton
class AmountRepository @Inject constructor(private val db: AppDatabase) {
    private val entryDao = db.entryDao()
    private val skippedDao = db.skippedCopyYearDao()

    val entries: Flow<List<EntryEntity>> = entryDao.observeAll()
    val skippedYears: Flow<Set<Int>> = skippedDao.observeAll().map { it.toSet() }

    /** Writes [amount] into the months [scope] reaches from [month]; null takes their plan away. */
    suspend fun setPlan(itemId: Long, month: BudgetMonth, scope: PlanScope, amount: Long?): SaveError? =
        save(itemId, amount) {
            for (target in scope.months(month)) {
                if (amount == null) entryDao.remove(itemId, target.key, EntryKind.PLAN)
                else entryDao.put(itemId, target.key, EntryKind.PLAN, amount)
            }
        }

    /** An actual amount, zero included, confirms the item for the month. */
    suspend fun confirm(itemId: Long, month: BudgetMonth, amount: Long): SaveError? =
        save(itemId, amount) { entryDao.put(itemId, month.key, EntryKind.ACTUAL, amount) }

    /**
     * Confirms each item of [planned] at the amount given, leaving alone what has been confirmed
     * meanwhile. Returns how many were confirmed.
     */
    suspend fun confirmAll(month: BudgetMonth, planned: Map<Long, Long>): Int = db.withTransaction {
        var count = 0
        for ((itemId, amount) in planned) {
            if (entryDao.countOf(itemId, month.key, EntryKind.ACTUAL) > 0) continue
            if (confirm(itemId, month, amount) == null) count++
        }
        count
    }

    suspend fun unconfirm(itemId: Long, month: BudgetMonth) =
        entryDao.remove(itemId, month.key, EntryKind.ACTUAL)

    /**
     * Copies the plan of the year before into [year], month for month, for the items in use. Does
     * nothing if [year] has any plan by now.
     */
    suspend fun copyPlanInto(year: Int) = db.withTransaction {
        if (entryDao.plansBetween(key(year, 1), key(year, 12)).isNotEmpty()) return@withTransaction
        val inUse = db.itemDao().all().filter { it.isActive }.map { it.id }.toSet()
        entryDao.plansBetween(key(year - 1, 1), key(year - 1, 12))
            .filter { it.itemId in inUse }
            .forEach { entryDao.put(it.itemId, it.yearMonth + 100, EntryKind.PLAN, it.amount) }
    }

    suspend fun skipCopyInto(year: Int) = skippedDao.add(year)

    private suspend fun save(itemId: Long, amount: Long?, write: suspend () -> Unit): SaveError? =
        db.withTransaction {
            if (amount != null && amount !in 0..Rules.MAX_AMOUNT) {
                return@withTransaction SaveError.AMOUNT_OUT_OF_RANGE
            }
            if (db.itemDao().all().none { it.id == itemId }) return@withTransaction SaveError.NOT_FOUND
            write()
            null
        }

    private fun key(year: Int, month: Int) = BudgetMonth(year, month).key
}
