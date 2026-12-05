package com.studioguu.nenkanyarikuri.data.transfer

import androidx.room.withTransaction
import com.studioguu.nenkanyarikuri.data.backup.ImportBackupStore
import com.studioguu.nenkanyarikuri.data.isIncome
import com.studioguu.nenkanyarikuri.data.local.AccountEntity
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.CategoryDirection
import com.studioguu.nenkanyarikuri.data.local.CategoryEntity
import com.studioguu.nenkanyarikuri.data.local.EntryKind
import com.studioguu.nenkanyarikuri.data.local.ItemEntity
import com.studioguu.nenkanyarikuri.data.local.SettingsEntity
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.csv.AllData
import com.studioguu.nenkanyarikuri.domain.csv.CsvError
import com.studioguu.nenkanyarikuri.domain.csv.CsvRead
import com.studioguu.nenkanyarikuri.domain.csv.CsvReader
import com.studioguu.nenkanyarikuri.domain.csv.CsvWriter
import com.studioguu.nenkanyarikuri.domain.csv.DataAccount
import com.studioguu.nenkanyarikuri.domain.csv.DataAmount
import com.studioguu.nenkanyarikuri.domain.csv.DataCategory
import com.studioguu.nenkanyarikuri.domain.csv.DataItem
import com.studioguu.nenkanyarikuri.domain.csv.DataSettings
import com.studioguu.nenkanyarikuri.domain.csv.FileInfo
import com.studioguu.nenkanyarikuri.domain.csv.TableFile
import com.studioguu.nenkanyarikuri.domain.csv.planTable
import javax.inject.Inject
import javax.inject.Singleton

/** The file read could not be taken in. */
class ImportRefused(val errors: List<CsvError>) : Exception("the file has errors: $errors")

/**
 * Moves the whole of the data to and from the CSV forms. Every import takes a copy of the data
 * first and is done in one transaction: it happens whole or not at all.
 */
@Singleton
class DataTransferRepository @Inject constructor(
    private val db: AppDatabase,
    private val backups: ImportBackupStore,
) {
    suspend fun snapshot(): AllData = db.withTransaction { read() }

    /** Puts [data], which has been checked, in the place of everything. */
    suspend fun replaceAll(data: AllData, info: FileInfo) = withCopy(info) { write(data) }

    /**
     * Adds the table [file] to the amounts of [year]. [incomeCategories] are the names, among the
     * categories the file makes, that are for income; the others are for money going out.
     */
    suspend fun addTable(file: TableFile, year: Int, incomeCategories: Set<String>, info: FileInfo) =
        withCopy(info) {
            // Planned again here, against the data as it is now.
            val current = read()
            val plan = planTable(file, current, year)
            if (plan.errors.isNotEmpty()) throw ImportRefused(plan.errors)

            val accountIds = db.accountDao().all().associate { it.name to it.id }.toMutableMap()
            var accountOrder = nextOrder(current.accounts.map { it.order })
            for (name in plan.newAccounts) {
                accountIds[name] = db.accountDao().insert(AccountEntity(name = name, sortOrder = accountOrder++))
            }
            val categoryIds = db.categoryDao().all().associate { it.name to it.id }.toMutableMap()
            var categoryOrder = nextOrder(current.categories.map { it.order })
            for (name in plan.newCategories) {
                val direction =
                    if (name in incomeCategories) CategoryDirection.INCOME else CategoryDirection.OUTFLOW
                categoryIds[name] = db.categoryDao()
                    .insert(CategoryEntity(name = name, direction = direction, sortOrder = categoryOrder++))
            }
            val itemIds = itemIds()
            val orders = db.itemDao().all().groupBy({ it.categoryId }, { it.sortOrder })
                .mapValues { nextOrder(it.value) }.toMutableMap()
            for (item in plan.newItems) {
                val categoryId = categoryIds.getValue(item.category)
                val order = orders[categoryId] ?: 0
                orders[categoryId] = order + 1
                itemIds[item.category to item.name] = db.itemDao().insert(
                    ItemEntity(
                        name = item.name,
                        categoryId = categoryId,
                        accountId = item.account?.let(accountIds::getValue),
                        sortOrder = order,
                    ),
                )
            }
            writeAmounts(plan.writes, itemIds)
        }

    /**
     * Goes back to the copy taken before the last import, reading it as any file with everything is
     * read, and then drops it. Throws, changing nothing, if it cannot.
     */
    suspend fun restore() {
        val bytes = backups.read() ?: throw ImportRefused(emptyList())
        val file = CsvReader.read(bytes)
        if (file !is CsvRead.Everything || file.errors.isNotEmpty()) throw ImportRefused(file.errors)
        db.withTransaction { write(file.data) }
        backups.clear()
    }

    private suspend fun withCopy(info: FileInfo, change: suspend () -> Unit) {
        var copy: ImportBackupStore.Replacement? = null
        try {
            db.withTransaction {
                copy = backups.replace(CsvWriter.all(read(), info))
                change()
            }
        } catch (e: Throwable) {
            // The data is as it was, so the copy from before stays the one to go back to.
            copy?.takeBack()
            throw e
        }
        copy?.keep()
    }

    private suspend fun read(): AllData {
        val settings = db.settingsDao().get() ?: SettingsEntity()
        val accounts = db.accountDao().all()
        val categories = db.categoryDao().all()
        // Category by category, as the screens list them, so that the file reads that way too.
        val categoryPosition = categories.withIndex().associate { it.value.id to it.index }
        val items = db.itemDao().all().sortedBy { categoryPosition[it.categoryId] }
        val accountNames = accounts.associate { it.id to it.name }
        val categoryNames = categories.associate { it.id to it.name }
        val position = items.withIndex().associate { it.value.id to it.index }
        val entries = db.entryDao().all()
            .sortedWith(compareBy({ position[it.itemId] }, { it.yearMonth }, { it.kind }))
        val byId = items.associateBy { it.id }
        return AllData(
            settings = DataSettings(
                settings.monthStartDay,
                settings.holidayShift,
                settings.monthNaming,
                settings.cardEnabled,
                settings.compareThreshold,
            ),
            accounts = accounts.map { DataAccount(it.name, it.sortOrder) },
            categories = categories.map { DataCategory(it.name, it.isIncome, it.sortOrder) },
            items = items.map {
                DataItem(
                    it.name,
                    categoryNames.getValue(it.categoryId),
                    it.accountId?.let(accountNames::get),
                    it.isCard,
                    it.isActive,
                    it.sortOrder,
                )
            },
            amounts = entries.map {
                val item = byId.getValue(it.itemId)
                DataAmount(
                    categoryNames.getValue(item.categoryId),
                    item.name,
                    BudgetMonth.fromKey(it.yearMonth),
                    it.kind == EntryKind.ACTUAL,
                    it.amount,
                )
            },
            skippedYears = db.skippedCopyYearDao().all(),
        )
    }

    /** Must run in a transaction. What the app keeps about its own use stays. */
    private suspend fun write(data: AllData) {
        db.entryDao().deleteAll()
        db.itemDao().deleteAll()
        db.categoryDao().deleteAll()
        db.accountDao().deleteAll()
        db.skippedCopyYearDao().deleteAll()

        val accountIds = data.accounts.associate {
            it.name to db.accountDao().insert(AccountEntity(name = it.name, sortOrder = it.order))
        }
        val categoryIds = data.categories.associate {
            val direction = if (it.isIncome) CategoryDirection.INCOME else CategoryDirection.OUTFLOW
            it.name to db.categoryDao()
                .insert(CategoryEntity(name = it.name, direction = direction, sortOrder = it.order))
        }
        for (item in data.items) {
            db.itemDao().insert(
                ItemEntity(
                    name = item.name,
                    categoryId = categoryIds.getValue(item.category),
                    accountId = item.account?.let(accountIds::getValue),
                    isCard = item.isCard,
                    sortOrder = item.order,
                    isActive = item.isActive,
                ),
            )
        }
        writeAmounts(data.amounts, itemIds())
        data.skippedYears.forEach { db.skippedCopyYearDao().add(it) }

        val settings = db.settingsDao().get() ?: SettingsEntity()
        db.settingsDao().upsert(
            settings.copy(
                monthStartDay = data.settings.startDay,
                holidayShift = data.settings.holidayShift,
                monthNaming = data.settings.naming,
                cardEnabled = data.settings.cardEnabled,
                compareThreshold = data.settings.threshold,
            ),
        )
    }

    private suspend fun itemIds(): MutableMap<Pair<String, String>, Long> {
        val categoryNames = db.categoryDao().all().associate { it.id to it.name }
        return db.itemDao().all()
            .associate { (categoryNames.getValue(it.categoryId) to it.name) to it.id }
            .toMutableMap()
    }

    private suspend fun writeAmounts(amounts: List<DataAmount>, itemIds: Map<Pair<String, String>, Long>) {
        for (amount in amounts) {
            db.entryDao().put(
                itemIds.getValue(amount.category to amount.item),
                amount.month.key,
                if (amount.isActual) EntryKind.ACTUAL else EntryKind.PLAN,
                amount.amount,
            )
        }
    }

    private fun nextOrder(orders: List<Int>) = (orders.maxOrNull() ?: -1) + 1
}
