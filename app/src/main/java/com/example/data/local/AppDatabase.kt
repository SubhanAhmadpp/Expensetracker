package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CategoryEntity::class, ExpenseEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val DEFAULT_CATEGORIES: List<CategoryEntity> = listOf(
            CategoryEntity(
                key = "grocery",
                name = "Grocery",
                colorHex = 0xFF0F766E,
                iconKey = "shopping_cart",
                isDefault = true,
                sortOrder = 0
            ),
            CategoryEntity(
                key = "milk",
                name = "Milk",
                colorHex = 0xFF0284C7,
                iconKey = "local_drink",
                isDefault = true,
                sortOrder = 1
            ),
            CategoryEntity(
                key = "petrol_diesel",
                name = "Petrol/Diesel",
                colorHex = 0xFFD97706,
                iconKey = "local_gas_station",
                isDefault = true,
                sortOrder = 2
            ),
            CategoryEntity(
                key = "phone_bill",
                name = "Phone Bill",
                colorHex = 0xFF7C3AED,
                iconKey = "phone_android",
                isDefault = true,
                sortOrder = 3
            ),
            CategoryEntity(
                key = "electricity_bill",
                name = "Electricity Bill",
                colorHex = 0xFFEA580C,
                iconKey = "bolt",
                isDefault = true,
                sortOrder = 4
            ),
            CategoryEntity(
                key = "water_bill",
                name = "Water Bill",
                colorHex = 0xFF0891B2,
                iconKey = "water_drop",
                isDefault = true,
                sortOrder = 5
            ),
            CategoryEntity(
                key = "other",
                name = "Other",
                colorHex = 0xFF475569,
                iconKey = "category",
                isDefault = true,
                sortOrder = 6
            )
        )

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "daily_expense_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
