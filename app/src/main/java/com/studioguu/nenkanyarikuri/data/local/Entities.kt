package com.studioguu.nenkanyarikuri.data.local

import com.studioguu.nenkanyarikuri.domain.CategoryType
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.Rules

/** A single row (id = [SINGLE_ID]), created together with the database. */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = SINGLE_ID,
    val monthStartDay: Int = 1,
    val monthNaming: MonthNaming = MonthNaming.START_MONTH,
    val cardEnabled: Boolean = false,
    val onboardingDone: Boolean = false,
    // Version 2.
    @ColumnInfo(defaultValue = "NONE") val holidayShift: HolidayShift = HolidayShift.NONE,
    /** Percent. */
    @ColumnInfo(defaultValue = "10") val compareThreshold: Int = Rules.DEFAULT_THRESHOLD,
    /** On how many different days the app has been opened; for the review request. */
    @ColumnInfo(defaultValue = "0") val useDays: Int = 0,
    /** The last such day, as an epoch day. */
    @ColumnInfo(defaultValue = "0") val lastUseDay: Long = 0,
    /** When the app last asked for a review on its own, epoch millis; 0 = never. */
    @ColumnInfo(defaultValue = "0") val reviewAskedAt: Long = 0,
    // Version 5.
    /** The notice on the morning a budget month starts; off until the user turns it on. Not in CSV. */
    @ColumnInfo(defaultValue = "0") val paydayNoticeEnabled: Boolean = false,
) {
    /** [monthStartDay] is 1..30, or 31 for "month end" (MonthRule.MONTH_END). */
    val monthRule: MonthRule get() = MonthRule(monthStartDay, holidayShift, monthNaming)

    companion object {
        const val SINGLE_ID = 1
    }
}

@Entity(tableName = "account", indices = [Index(value = ["name"], unique = true)])
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int,
)

@Entity(tableName = "category", indices = [Index(value = ["name"], unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** The column keeps the name it had when it only told income from outflow. */
    @ColumnInfo(name = "direction") val type: CategoryType,
    val sortOrder: Int,
)

@Entity(
    tableName = "item",
    foreignKeys = [
        // A category that still has items cannot be deleted.
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        // Deleting an account only unlinks its items.
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["categoryId", "name"], unique = true), Index("accountId")],
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    /** For a card, the account it is paid from. */
    val accountId: Long? = null,
    val isCard: Boolean = false,
    val sortOrder: Int,
    val isActive: Boolean = true,
)

enum class EntryKind { PLAN, ACTUAL }

@Entity(
    tableName = "entry",
    foreignKeys = [
        // An item with amounts cannot be deleted; it is switched off with isActive instead.
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["itemId", "yearMonth", "kind"], unique = true), Index("yearMonth")],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    /** The budget month as yyyyMM (BudgetMonth.key); never a date. */
    val yearMonth: Int,
    val kind: EntryKind,
    /** Yen. */
    val amount: Long,
)

/** A year the user declined to copy last year's plan into; it is not offered again. */
@Entity(tableName = "skipped_copy_year")
data class SkippedCopyYearEntity(
    @PrimaryKey(autoGenerate = false) val year: Int,
)
