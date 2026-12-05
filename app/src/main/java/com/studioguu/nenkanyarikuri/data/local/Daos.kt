package com.studioguu.nenkanyarikuri.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observe(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM account ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account ORDER BY sortOrder, id")
    suspend fun all(): List<AccountEntity>

    @Insert
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("DELETE FROM account")
    suspend fun deleteAll()

    @Query("UPDATE account SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setOrder(id: Long, sortOrder: Int)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    suspend fun all(): List<CategoryEntity>

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM category")
    suspend fun deleteAll()

    @Query("UPDATE category SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setOrder(id: Long, sortOrder: Int)
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM item ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM item ORDER BY sortOrder, id")
    suspend fun all(): List<ItemEntity>

    @Insert
    suspend fun insert(item: ItemEntity): Long

    @Update
    suspend fun update(item: ItemEntity)

    @Delete
    suspend fun delete(item: ItemEntity)

    @Query("DELETE FROM item")
    suspend fun deleteAll()

    @Query("UPDATE item SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setOrder(id: Long, sortOrder: Int)
}

@Dao
interface EntryDao {
    /** Both ends included, as yyyyMM; a year is 202601..202612. */
    @Query("SELECT * FROM entry WHERE yearMonth BETWEEN :from AND :to ORDER BY yearMonth, itemId")
    fun observeBetween(from: Int, to: Int): Flow<List<EntryEntity>>

    /** The items that have any amount, planned or actual. */
    @Query("SELECT DISTINCT itemId FROM entry")
    fun observeItemsWithAmounts(): Flow<List<Long>>

    @Query("SELECT * FROM entry")
    fun observeAll(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entry")
    suspend fun all(): List<EntryEntity>

    @Query("DELETE FROM entry")
    suspend fun deleteAll()

    @Query("DELETE FROM entry WHERE itemId = :itemId AND yearMonth = :yearMonth AND kind = :kind")
    suspend fun remove(itemId: Long, yearMonth: Int, kind: EntryKind)

    /** Plans of the months [from]..[to] (yyyyMM). */
    @Query("SELECT * FROM entry WHERE kind = 'PLAN' AND yearMonth BETWEEN :from AND :to")
    suspend fun plansBetween(from: Int, to: Int): List<EntryEntity>

    @Query("SELECT COUNT(*) FROM entry WHERE itemId = :itemId AND yearMonth = :yearMonth AND kind = :kind")
    suspend fun countOf(itemId: Long, yearMonth: Int, kind: EntryKind): Int

    @Query("SELECT COUNT(*) FROM entry WHERE itemId = :itemId")
    suspend fun countOf(itemId: Long): Int

    /** Writes the amount of an item, month and kind, replacing the one already there. */
    @Query(
        "INSERT OR REPLACE INTO entry (itemId, yearMonth, kind, amount) " +
            "VALUES (:itemId, :yearMonth, :kind, :amount)",
    )
    suspend fun put(itemId: Long, yearMonth: Int, kind: EntryKind, amount: Long)

    @Delete
    suspend fun delete(entry: EntryEntity)
}

@Dao
interface SkippedCopyYearDao {
    @Query("SELECT year FROM skipped_copy_year")
    fun observeAll(): Flow<List<Int>>

    @Query("SELECT year FROM skipped_copy_year ORDER BY year")
    suspend fun all(): List<Int>

    @Query("DELETE FROM skipped_copy_year")
    suspend fun deleteAll()

    @Query("INSERT OR IGNORE INTO skipped_copy_year (year) VALUES (:year)")
    suspend fun add(year: Int)
}
