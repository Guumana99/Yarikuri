package com.studioguu.nenkanyarikuri.data

import androidx.room.withTransaction
import com.studioguu.nenkanyarikuri.data.local.AccountEntity
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.CategoryDirection
import com.studioguu.nenkanyarikuri.data.local.CategoryEntity
import com.studioguu.nenkanyarikuri.data.local.EntryKind
import com.studioguu.nenkanyarikuri.data.local.ItemEntity
import com.studioguu.nenkanyarikuri.domain.PlanInput
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.SaveError
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What the user types for an item. */
data class ItemDraft(
    val name: String,
    val categoryId: Long,
    val accountId: Long? = null,
    val isCard: Boolean = false,
    val isActive: Boolean = true,
)

/**
 * The registered accounts, categories and items. The rules on names, limits and deletion are held
 * here as well as on screen: every function returns why it did nothing, or null when it saved.
 */
@Singleton
class RegistryRepository @Inject constructor(private val db: AppDatabase) {
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val itemDao = db.itemDao()
    private val entryDao = db.entryDao()

    val accounts: Flow<List<AccountEntity>> = accountDao.observeAll()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val items: Flow<List<ItemEntity>> = itemDao.observeAll()
    val itemsWithAmounts: Flow<Set<Long>> = entryDao.observeItemsWithAmounts().map { it.toSet() }

    // Accounts

    suspend fun addAccount(name: String): SaveError? = db.withTransaction {
        val all = accountDao.all()
        if (!Rules.canAddAccount(all.size)) return@withTransaction SaveError.ACCOUNT_LIMIT
        Rules.nameError(name, all.map { it.name })?.let { return@withTransaction it }
        accountDao.insert(
            AccountEntity(name = Rules.normalizeName(name), sortOrder = nextOrder(all.map { it.sortOrder })),
        )
        null
    }

    suspend fun renameAccount(id: Long, name: String): SaveError? = db.withTransaction {
        val all = accountDao.all()
        val account = all.find { it.id == id } ?: return@withTransaction SaveError.NOT_FOUND
        Rules.nameError(name, all.filter { it.id != id }.map { it.name })?.let { return@withTransaction it }
        accountDao.update(account.copy(name = Rules.normalizeName(name)))
        null
    }

    /** Refused while a card is paid from the account; other items stay, unlinked. */
    suspend fun deleteAccount(id: Long): SaveError? = db.withTransaction {
        val account = accountDao.all().find { it.id == id } ?: return@withTransaction SaveError.NOT_FOUND
        Rules.accountDeleteError(itemDao.all().count { it.accountId == id && it.isCard })
            ?.let { return@withTransaction it }
        accountDao.delete(account)
        null
    }

    suspend fun reorderAccounts(ids: List<Long>) = db.withTransaction {
        ids.forEachIndexed { index, id -> accountDao.setOrder(id, index) }
    }

    // Categories

    suspend fun addCategory(name: String, direction: CategoryDirection): SaveError? = db.withTransaction {
        val all = categoryDao.all()
        Rules.nameError(name, all.map { it.name })?.let { return@withTransaction it }
        categoryDao.insert(
            CategoryEntity(
                name = Rules.normalizeName(name),
                direction = direction,
                sortOrder = nextOrder(all.map { it.sortOrder }),
            ),
        )
        null
    }

    suspend fun updateCategory(id: Long, name: String, direction: CategoryDirection): SaveError? =
        db.withTransaction {
            val all = categoryDao.all()
            val category = all.find { it.id == id } ?: return@withTransaction SaveError.NOT_FOUND
            Rules.nameError(name, all.filter { it.id != id }.map { it.name })
                ?.let { return@withTransaction it }
            if (direction != category.direction) {
                Rules.directionChangeError(itemCount(id), category.isIncome, all.count { it.isIncome })
                    ?.let { return@withTransaction it }
            }
            categoryDao.update(category.copy(name = Rules.normalizeName(name), direction = direction))
            null
        }

    suspend fun deleteCategory(id: Long): SaveError? = db.withTransaction {
        val all = categoryDao.all()
        val category = all.find { it.id == id } ?: return@withTransaction SaveError.NOT_FOUND
        Rules.categoryDeleteError(itemCount(id), category.isIncome, all.count { it.isIncome })
            ?.let { return@withTransaction it }
        categoryDao.delete(category)
        null
    }

    suspend fun reorderCategories(ids: List<Long>) = db.withTransaction {
        ids.forEachIndexed { index, id -> categoryDao.setOrder(id, index) }
    }

    // Items

    /** Adds the item and, if amounts were typed in, its plan; both or neither. */
    suspend fun addItem(draft: ItemDraft, plan: PlanInput? = null): SaveError? = db.withTransaction {
        itemError(draft, id = null)?.let { return@withTransaction it }
        if (plan != null && plan.amount !in 0..Rules.MAX_AMOUNT) {
            return@withTransaction SaveError.AMOUNT_OUT_OF_RANGE
        }
        val id = itemDao.insert(
            ItemEntity(
                name = Rules.normalizeName(draft.name),
                categoryId = draft.categoryId,
                accountId = draft.accountId,
                isCard = draft.isCard,
                sortOrder = nextItemOrder(draft.categoryId),
                isActive = draft.isActive,
            ),
        )
        plan?.targetMonths()?.forEach { entryDao.put(id, it.key, EntryKind.PLAN, plan.amount) }
        null
    }

    suspend fun updateItem(id: Long, draft: ItemDraft): SaveError? = db.withTransaction {
        val item = itemDao.all().find { it.id == id } ?: return@withTransaction SaveError.NOT_FOUND
        itemError(draft, id)?.let { return@withTransaction it }
        itemDao.update(
            item.copy(
                name = Rules.normalizeName(draft.name),
                categoryId = draft.categoryId,
                accountId = draft.accountId,
                isCard = draft.isCard,
                isActive = draft.isActive,
                // Moved to another category, it goes to the end of that one.
                sortOrder = if (draft.categoryId == item.categoryId) item.sortOrder
                else nextItemOrder(draft.categoryId),
            ),
        )
        null
    }

    suspend fun deleteItem(id: Long): SaveError? = db.withTransaction {
        val item = itemDao.all().find { it.id == id } ?: return@withTransaction SaveError.NOT_FOUND
        Rules.itemDeleteError(entryDao.countOf(id) > 0)?.let { return@withTransaction it }
        itemDao.delete(item)
        null
    }

    /** [ids] are items of one category in their new order; items left out keep their places. */
    suspend fun reorderItems(ids: List<Long>) = db.withTransaction {
        val chosen = itemDao.all().filter { it.id in ids }
        val categoryId = chosen.firstOrNull()?.categoryId ?: return@withTransaction
        val whole = itemDao.all().filter { it.categoryId == categoryId }
        val queue = ArrayDeque(ids)
        whole.map { if (it.id in ids) queue.removeFirst() else it.id }
            .forEachIndexed { index, id -> itemDao.setOrder(id, index) }
    }

    private suspend fun itemError(draft: ItemDraft, id: Long?): SaveError? {
        val category = categoryDao.all().find { it.id == draft.categoryId } ?: return SaveError.NOT_FOUND
        val siblings = itemDao.all().filter { it.categoryId == draft.categoryId && it.id != id }
        if (draft.accountId != null && accountDao.all().none { it.id == draft.accountId }) {
            return SaveError.NOT_FOUND
        }
        return Rules.nameError(draft.name, siblings.map { it.name })
            ?: Rules.cardError(draft.isCard, draft.accountId, category.isIncome)
    }

    private suspend fun itemCount(categoryId: Long) = itemDao.all().count { it.categoryId == categoryId }

    private suspend fun nextItemOrder(categoryId: Long) =
        nextOrder(itemDao.all().filter { it.categoryId == categoryId }.map { it.sortOrder })

    private fun nextOrder(orders: List<Int>) = (orders.maxOrNull() ?: -1) + 1
}

val CategoryEntity.isIncome: Boolean get() = direction == CategoryDirection.INCOME
