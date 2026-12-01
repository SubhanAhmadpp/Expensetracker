package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseDao
import com.example.data.local.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ThemeMode
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed class RepoResult<out T> {
    data class Success<T>(val data: T) : RepoResult<T>()
    data class Error(val messageKey: String, val detail: String = "") : RepoResult<Nothing>()
}

data class BackupRestoreSummary(
    val restoredCategories: Int,
    val restoredExpenses: Int
)

class ExpenseRepository(
    private val categoryDao: CategoryDao,
    private val expenseDao: ExpenseDao
) {
    val categories: Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.getAllExpenses()

    suspend fun ensureDefaultCategories() {
        val existing = categoryDao.getAllCategoriesOnce()
        if (existing.isEmpty()) {
            categoryDao.insertAllIgnore(AppDatabase.DEFAULT_CATEGORIES)
        } else {
            // Ensure all built-in defaults exist without overwriting custom sortOrder/renames if any
            val existingKeys = existing.map { it.key }.toSet()
            val missing = AppDatabase.DEFAULT_CATEGORIES.filter { it.key !in existingKeys }
            if (missing.isNotEmpty()) {
                categoryDao.insertAllIgnore(missing)
            }
        }
    }

    suspend fun addExpense(
        amount: Double,
        categoryKey: String,
        categoryNameSnapshot: String,
        dateEpochDay: Long,
        note: String
    ): RepoResult<Long> {
        if (amount.isNaN() || amount.isInfinite() || amount <= 0.0) {
            return RepoResult.Error("invalid_amount")
        }
        val now = System.currentTimeMillis()
        val entity = ExpenseEntity(
            amount = amount,
            categoryKey = categoryKey,
            categoryNameSnapshot = categoryNameSnapshot.trim().ifEmpty { "Other" },
            dateEpochDay = dateEpochDay,
            note = note.trim(),
            createdAtMillis = now,
            updatedAtMillis = now
        )
        val id = expenseDao.insert(entity)
        return RepoResult.Success(id)
    }

    suspend fun updateExpense(
        expenseId: Long,
        amount: Double,
        categoryKey: String,
        categoryNameSnapshot: String,
        dateEpochDay: Long,
        note: String
    ): RepoResult<Unit> {
        if (amount.isNaN() || amount.isInfinite() || amount <= 0.0) {
            return RepoResult.Error("invalid_amount")
        }
        val existing = expenseDao.getById(expenseId) ?: return RepoResult.Error("expense_not_found")
        expenseDao.update(
            existing.copy(
                amount = amount,
                categoryKey = categoryKey,
                categoryNameSnapshot = categoryNameSnapshot.trim().ifEmpty { "Other" },
                dateEpochDay = dateEpochDay,
                note = note.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        return RepoResult.Success(Unit)
    }

    suspend fun deleteExpense(expenseId: Long) {
        expenseDao.deleteById(expenseId)
    }

    suspend fun addCustomCategory(
        name: String,
        colorHex: Long,
        iconKey: String
    ): RepoResult<CategoryEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return RepoResult.Error("empty_category_name")
        }
        val existing = categoryDao.getAllCategoriesOnce()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) }) {
            return RepoResult.Error("duplicate_category")
        }
        val nextSort = (existing.maxOfOrNull { it.sortOrder } ?: 6) + 1
        val key = "custom_${UUID.randomUUID().toString().take(8)}"
        val category = CategoryEntity(
            key = key,
            name = trimmed,
            colorHex = colorHex,
            iconKey = iconKey,
            isDefault = false,
            sortOrder = nextSort
        )
        val insertedId = categoryDao.insert(category)
        return RepoResult.Success(category.copy(id = insertedId))
    }

    suspend fun renameCategory(
        categoryKey: String,
        newName: String,
        colorHex: Long? = null,
        iconKey: String? = null
    ): RepoResult<Unit> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return RepoResult.Error("empty_category_name")
        }
        val existingList = categoryDao.getAllCategoriesOnce()
        val target = existingList.firstOrNull { it.key == categoryKey }
            ?: return RepoResult.Error("category_not_found")
        if (existingList.any { it.key != categoryKey && it.name.equals(trimmed, ignoreCase = true) }) {
            return RepoResult.Error("duplicate_category")
        }
        categoryDao.update(
            target.copy(
                name = trimmed,
                colorHex = colorHex ?: target.colorHex,
                iconKey = iconKey ?: target.iconKey
            )
        )
        // Keep historical snapshot aligned when category is renamed
        expenseDao.updateCategoryNameForKey(categoryKey, trimmed)
        return RepoResult.Success(Unit)
    }

    /**
     * Deletes a custom category WITHOUT deleting its expenses.
     * Existing expenses keep their categoryKey & categoryNameSnapshot intact.
     */
    suspend fun deleteCustomCategory(categoryKey: String): RepoResult<Unit> {
        val target = categoryDao.getByKey(categoryKey) ?: return RepoResult.Error("category_not_found")
        if (target.isDefault) {
            return RepoResult.Error("cannot_delete_default")
        }
        categoryDao.deleteCustomByKey(categoryKey)
        return RepoResult.Success(Unit)
    }

    suspend fun exportBackupJson(settings: AppSettings): String {
        val allCategories = categoryDao.getAllCategoriesOnce()
        val allExpenses = expenseDao.getAllExpensesOnce()

        val root = JSONObject().apply {
            put("app", "DailyExpenseTracker")
            put("backupVersion", 1)
            put("exportedAtMillis", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("currencyCode", settings.currencyCode)
                put("themeMode", settings.themeMode.key)
                put("language", settings.language.key)
            })
            put("categories", JSONArray().apply {
                allCategories.forEach { cat ->
                    put(JSONObject().apply {
                        put("key", cat.key)
                        put("name", cat.name)
                        put("colorHex", cat.colorHex)
                        put("iconKey", cat.iconKey)
                        put("isDefault", cat.isDefault)
                        put("sortOrder", cat.sortOrder)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                allExpenses.forEach { exp ->
                    put(JSONObject().apply {
                        put("amount", exp.amount)
                        put("categoryKey", exp.categoryKey)
                        put("categoryNameSnapshot", exp.categoryNameSnapshot)
                        put("dateEpochDay", exp.dateEpochDay)
                        put("note", exp.note)
                        put("createdAtMillis", exp.createdAtMillis)
                        put("updatedAtMillis", exp.updatedAtMillis)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun restoreBackupJson(
        jsonString: String,
        replaceExisting: Boolean
    ): RepoResult<Pair<BackupRestoreSummary, AppSettings?>> {
        return try {
            val root = JSONObject(jsonString)
            if (!root.has("expenses") || !root.has("categories")) {
                return RepoResult.Error("invalid_backup_file")
            }

            val catArray = root.getJSONArray("categories")
            val parsedCategories = mutableListOf<CategoryEntity>()
            for (i in 0 until catArray.length()) {
                val obj = catArray.getJSONObject(i)
                val key = obj.optString("key").trim()
                val name = obj.optString("name").trim()
                if (key.isEmpty() || name.isEmpty()) continue
                parsedCategories.add(
                    CategoryEntity(
                        key = key,
                        name = name,
                        colorHex = obj.optLong("colorHex", 0xFF0F766E),
                        iconKey = obj.optString("iconKey", "category"),
                        isDefault = obj.optBoolean("isDefault", false),
                        sortOrder = obj.optInt("sortOrder", i)
                    )
                )
            }

            val expArray = root.getJSONArray("expenses")
            val parsedExpenses = mutableListOf<ExpenseEntity>()
            for (i in 0 until expArray.length()) {
                val obj = expArray.getJSONObject(i)
                val amount = obj.optDouble("amount", -1.0)
                if (amount.isNaN() || amount <= 0.0) continue
                val categoryKey = obj.optString("categoryKey", "other").ifBlank { "other" }
                val categoryName = obj.optString("categoryNameSnapshot", "Other").ifBlank { "Other" }
                val epochDay = obj.optLong("dateEpochDay", 0L)
                val now = System.currentTimeMillis()
                parsedExpenses.add(
                    ExpenseEntity(
                        amount = amount,
                        categoryKey = categoryKey,
                        categoryNameSnapshot = categoryName,
                        dateEpochDay = epochDay,
                        note = obj.optString("note", ""),
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now)
                    )
                )
            }

            if (replaceExisting) {
                expenseDao.deleteAll()
                categoryDao.deleteAll()
                categoryDao.insertAllIgnore(AppDatabase.DEFAULT_CATEGORIES)
                categoryDao.insertAllIgnore(parsedCategories)
                expenseDao.insertAll(parsedExpenses)
            } else {
                ensureDefaultCategories()
                val existingKeys = categoryDao.getAllCategoriesOnce().map { it.key }.toSet()
                val newCategories = parsedCategories.filter { it.key !in existingKeys }
                if (newCategories.isNotEmpty()) {
                    categoryDao.insertAllIgnore(newCategories)
                }
                if (parsedExpenses.isNotEmpty()) {
                    expenseDao.insertAll(parsedExpenses)
                }
            }

            val restoredSettings = root.optJSONObject("settings")?.let { s ->
                AppSettings(
                    currencyCode = s.optString("currencyCode", "PKR").ifBlank { "PKR" },
                    themeMode = ThemeMode.fromKey(s.optString("themeMode", "system")),
                    language = AppLanguage.fromKey(s.optString("language", "en"))
                )
            }

            RepoResult.Success(
                BackupRestoreSummary(
                    restoredCategories = parsedCategories.size,
                    restoredExpenses = parsedExpenses.size
                ) to restoredSettings
            )
        } catch (e: Exception) {
            RepoResult.Error("invalid_backup_file", e.message.orEmpty())
        }
    }
}
