package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppSettings
import com.example.data.preferences.InMemorySettingsRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.RepoResult
import com.example.domain.DateFilter
import com.example.domain.DateHelper
import com.example.domain.ExpenseFilterEngine
import com.example.domain.ReportFilterState
import com.example.export.ReportExporter
import com.example.ui.DailyExpenseApp
import com.example.ui.viewmodel.ExpenseViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repository: ExpenseRepository
    private lateinit var settingsRepository: InMemorySettingsRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: ExpenseViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        repository = ExpenseRepository(db.categoryDao(), db.expenseDao())
        settingsRepository = InMemorySettingsRepository()
        runBlocking { repository.ensureDefaultCategories() }
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            ExpenseViewModel.Factory(repository, settingsRepository)
        )[ExpenseViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        db.close()
    }

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Daily Expense", appName)
    }

    @Test
    fun `add edit delete expense and verify dashboard and reports totals`() {
        composeRule.setContent {
            DailyExpenseApp(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        // 1. Add Expense via FAB
        composeRule.onNodeWithTag("fab_add_expense").performClick()
        composeRule.waitForIdle()

        // Day name automatically appears
        composeRule.onNodeWithTag("auto_day_name_text").performScrollTo().assertIsDisplayed()

        // Validate empty/invalid amount does not save
        composeRule.onNodeWithTag("save_expense_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expense_amount_input").performScrollTo()
        composeRule.onNodeWithText("Please enter an amount greater than 0.").assertIsDisplayed()

        // Enter valid amount 1500 & note
        composeRule.onNodeWithTag("expense_amount_input").performTextInput("1500")
        composeRule.onNodeWithTag("sheet_category_chip_grocery").performScrollTo().performClick()
        composeRule.onNodeWithTag("expense_note_input").performScrollTo().performTextInput("Weekly vegetables")
        composeRule.onNodeWithTag("save_expense_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Dashboard Today & Month totals both show PKR 1,500
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithText("PKR 1,500").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithText("PKR 1,500").fetchSemanticsNodes().size >= 2)

        // 2. Navigate to Reports and verify filtered total & list
        composeRule.onNodeWithTag("nav_reports").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reports_grand_total").assertIsDisplayed()

        val savedId = runBlocking { db.expenseDao().getAllExpensesOnce().first().id }

        // 3. Edit the expense to 2250
        composeRule.onNodeWithTag("reports_lazy_column")
            .performScrollToNode(hasTestTag("reports_bottom_spacer"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_expense_$savedId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expense_amount_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("expense_amount_input").performTextInput("2250")
        composeRule.onNodeWithTag("save_expense_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithText("PKR 2,250").fetchSemanticsNodes().isNotEmpty()
        }

        // 4. Delete with confirmation dialog
        composeRule.onNodeWithTag("reports_lazy_column")
            .performScrollToNode(hasTestTag("reports_bottom_spacer"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_expense_$savedId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithText("PKR 0").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `custom category deletion preserves expenses and language switch updates to Urdu`() {
        runBlocking {
            val added = repository.addCustomCategory("Education", 0xFF7C3AED, "school")
            assertTrue(added is RepoResult.Success)
            val cat = (added as RepoResult.Success).data
            repository.addExpense(3200.0, cat.key, cat.name, DateHelper.todayEpochDay(), "Books")
            repository.renameCategory(cat.key, "Tuition", null, null)
            repository.deleteCustomCategory(cat.key)
            val expenses = db.expenseDao().getAllExpensesOnce()
            assertEquals(1, expenses.size)
            assertEquals("Tuition", expenses.first().categoryNameSnapshot)
        }

        composeRule.setContent {
            DailyExpenseApp(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lang_ur_btn").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithText("ترتیبات").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `export csv and json backup restore round trip work cleanly`() {
        val json = runBlocking {
            repository.addCustomCategory("Health", 0xFFDB2777, "medical_services")
            repository.addExpense(500.0, "milk", "Milk", DateHelper.todayEpochDay(), "Morning milk")
            repository.addExpense(1200.0, "grocery", "Grocery", DateHelper.todayEpochDay(), "Fruits")
            repository.exportBackupJson(AppSettings(currencyCode = "USD"))
        }

        val categories = runBlocking { db.categoryDao().getAllCategoriesOnce() }
        val expenses = runBlocking { db.expenseDao().getAllExpensesOnce() }
        val summary = ExpenseFilterEngine.computeReport(
            expenses = expenses,
            categories = categories,
            filterState = ReportFilterState(DateFilter.All, null),
            language = AppLanguage.EN
        )
        assertEquals(1700.0, summary.grandTotal, 0.001)

        val csvOut = ByteArrayOutputStream()
        ReportExporter.writeCsvToStream(csvOut, summary, categories, "All", "PKR", AppLanguage.EN)
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.contains("Milk"))
        assertTrue(csvText.contains("PKR 1,700"))

        runBlocking {
            db.expenseDao().deleteAll()
            val restoreRes = repository.restoreBackupJson(json, replaceExisting = true)
            assertTrue(restoreRes is RepoResult.Success)
            val restored = (restoreRes as RepoResult.Success).data
            assertEquals(2, restored.first.restoredExpenses)
            assertEquals("USD", restored.second?.currencyCode)
            assertEquals(2, db.expenseDao().getAllExpensesOnce().size)
        }
    }
}
