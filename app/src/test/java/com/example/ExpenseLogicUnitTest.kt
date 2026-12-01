package com.example

import com.example.data.local.AppDatabase
import com.example.data.local.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.domain.DateFilter
import com.example.domain.DateHelper
import com.example.domain.DayFilterMode
import com.example.domain.ExpenseFilterEngine
import com.example.domain.ReportFilterState
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseLogicUnitTest {

    private val categories = AppDatabase.DEFAULT_CATEGORIES

    private val sampleExpenses = listOf(
        ExpenseEntity(
            id = 1,
            amount = 400.0,
            categoryKey = "grocery",
            categoryNameSnapshot = "Grocery",
            dateEpochDay = DateHelper.fromYmd(2026, 12, 1), // Tuesday
            note = "Today grocery"
        ),
        ExpenseEntity(
            id = 2,
            amount = 200.0,
            categoryKey = "milk",
            categoryNameSnapshot = "Milk",
            dateEpochDay = DateHelper.fromYmd(2026, 11, 30), // Monday
            note = "Yesterday milk"
        ),
        ExpenseEntity(
            id = 3,
            amount = 1500.0,
            categoryKey = "petrol_diesel",
            categoryNameSnapshot = "Petrol/Diesel",
            dateEpochDay = DateHelper.fromYmd(2026, 8, 14), // Q3 Aug
            note = "Fuel"
        ),
        ExpenseEntity(
            id = 4,
            amount = 3000.0,
            categoryKey = "electricity_bill",
            categoryNameSnapshot = "Electricity Bill",
            dateEpochDay = DateHelper.fromYmd(2026, 2, 10), // Q1 Feb
            note = "Bill"
        ),
        ExpenseEntity(
            id = 5,
            amount = 800.0,
            categoryKey = "grocery",
            categoryNameSnapshot = "Grocery",
            dateEpochDay = DateHelper.fromYmd(2025, 12, 1), // Previous year
            note = "Last year"
        )
    )

    @Test
    fun `date helper resolves day of week and leap year accurately`() {
        val dec1_2026 = DateHelper.fromYmd(2026, 12, 1)
        assertEquals(2, DateHelper.dayOfWeek(dec1_2026)) // Tuesday
        assertEquals("Tuesday", DateHelper.dayName(2, AppLanguage.EN))
        assertEquals("منگل", DateHelper.dayName(2, AppLanguage.UR))
        assertEquals(29, DateHelper.daysInMonth(2024, 2))
        assertEquals(28, DateHelper.daysInMonth(2026, 2))
    }

    @Test
    fun `filtering by day date month quarter year custom range and category produces exact totals`() {
        val today = DateHelper.fromYmd(2026, 12, 1)

        // ByDay: Today
        val todayReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByDay(DayFilterMode.TODAY), null),
            AppLanguage.EN, today
        )
        assertEquals(1, todayReport.entries.size)
        assertEquals(400.0, todayReport.grandTotal, 0.001)

        // ByDay: Yesterday
        val yesterdayReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByDay(DayFilterMode.YESTERDAY), null),
            AppLanguage.EN, today
        )
        assertEquals(1, yesterdayReport.entries.size)
        assertEquals(200.0, yesterdayReport.grandTotal, 0.001)

        // ByDay: Day of week (Tuesday = 2) -> both 2026-12-01 (400) and 2026-02-10 (3000) are Tuesdays
        val tuesdayReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByDay(DayFilterMode.DAY_OF_WEEK, 2), null),
            AppLanguage.EN, today
        )
        assertEquals(2, tuesdayReport.entries.size)
        assertEquals(3400.0, tuesdayReport.grandTotal, 0.001)

        // ByDay: Day of week (Friday = 5) -> 2026-08-14 (1500)
        val fridayReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByDay(DayFilterMode.DAY_OF_WEEK, 5), null),
            AppLanguage.EN, today
        )
        assertEquals(1, fridayReport.entries.size)
        assertEquals(1500.0, fridayReport.grandTotal, 0.001)

        // ByDate: Exact date 2026-08-14
        val dateReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByDate(DateHelper.fromYmd(2026, 8, 14)), null),
            AppLanguage.EN, today
        )
        assertEquals(1, dateReport.entries.size)
        assertEquals(1500.0, dateReport.grandTotal, 0.001)

        // ByMonth: Nov 2026
        val novReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByMonth(2026, 11), null),
            AppLanguage.EN, today
        )
        assertEquals(1, novReport.entries.size)
        assertEquals(200.0, novReport.grandTotal, 0.001)

        // ByQuarter: Q1 (Jan-Mar) 2026
        val q1Report = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByQuarter(2026, 1), null),
            AppLanguage.EN, today
        )
        assertEquals(1, q1Report.entries.size)
        assertEquals(3000.0, q1Report.grandTotal, 0.001)

        // ByYear: 2026 (all 4 entries in 2026 = 400 + 200 + 1500 + 3000 = 5100)
        val y2026Report = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(DateFilter.ByYear(2026), null),
            AppLanguage.EN, today
        )
        assertEquals(4, y2026Report.entries.size)
        assertEquals(5100.0, y2026Report.grandTotal, 0.001)
        assertEquals(5100.0, y2026Report.categoryTotals.sumOf { it.totalAmount }, 0.001)

        // Custom From-To combined with Category ("grocery")
        val customGroceryReport = ExpenseFilterEngine.computeReport(
            sampleExpenses, categories,
            ReportFilterState(
                DateFilter.CustomRange(
                    DateHelper.fromYmd(2025, 1, 1),
                    DateHelper.fromYmd(2026, 12, 31)
                ),
                selectedCategoryKey = "grocery"
            ),
            AppLanguage.EN, today
        )
        assertEquals(2, customGroceryReport.entries.size)
        assertEquals(1200.0, customGroceryReport.grandTotal, 0.001)
        assertEquals(1200.0, customGroceryReport.categoryTotals.sumOf { it.totalAmount }, 0.001)
    }
}
