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

    @Upsert
    suspend fun upsert(settings: SettingsEntity)

    @Query("UPDATE settings SET onboardingDone = 1 WHERE id = 1")
    suspend fun setOnboardingDone()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM account ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Insert
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM item ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<ItemEntity>>

    @Insert
    suspend fun insert(item: ItemEntity): Long

    @Update
    suspend fun update(item: ItemEntity)

    @Delete
    suspend fun delete(item: ItemEntity)
}

@Dao
interface EntryDao {
    /** Both ends included, as yyyyMM; a year is 202601..202612. */
    @Query("SELECT * FROM entry WHERE yearMonth BETWEEN :from AND :to ORDER BY yearMonth, itemId")
    fun observeBetween(from: Int, to: Int): Flow<List<EntryEntity>>

    /** Writes the amount of an item, month and kind, replacing the one already there. */
    @Query(
        "INSERT OR REPLACE INTO entry (itemId, yearMonth, kind, amount) " +
            "VALUES (:itemId, :yearMonth, :kind, :amount)",
    )
    suspend fun put(itemId: Long, yearMonth: Int, kind: EntryKind, amount: Long)

    @Delete
    suspend fun delete(entry: EntryEntity)
}
