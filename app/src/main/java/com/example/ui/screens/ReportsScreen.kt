package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.domain.CurrencyFormatter
import com.example.domain.DateFilter
import com.example.domain.DateFilterKind
import com.example.domain.DateHelper
import com.example.domain.DayFilterMode
import com.example.localization.AppStrings
import com.example.localization.LocalAppStrings
import com.example.ui.components.DatePickerModal
import com.example.ui.components.ExpenseItemCard
import com.example.ui.components.categoryIconForKey
import com.example.ui.viewmodel.ExpenseAppUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    state: ExpenseAppUiState,
    onDateFilterChange: (DateFilter) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onExportPdf: (filterLabel: String) -> Unit,
    onExportCsv: (filterLabel: String) -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val lang = state.settings.language
    val currency = state.settings.currencyCode
    val today = remember { DateHelper.todayEpochDay() }
    val todayYmd = remember(today) { DateHelper.toYmd(today) }
    val currentDateFilter = state.reportFilter.dateFilter
    val categoriesByKey = state.categories.associateBy { it.key }

    var pickingSingleDate by remember { mutableStateOf(false) }
    var pickingFromDate by remember { mutableStateOf(false) }
    var pickingToDate by remember { mutableStateOf(false) }

    val filterSummaryText = remember(currentDateFilter, state.reportFilter.selectedCategoryKey, lang, state.reportFilterCategories) {
        describeFilter(
            filter = currentDateFilter,
            selectedCatKey = state.reportFilter.selectedCategoryKey,
            categoryOptions = state.reportFilterCategories,
            strings = strings,
            language = lang
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("reports_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.navReports,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onAddExpense,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addExpense)
                    }
                }
            }

            // Date & Category Filter Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Date Filter Mode Selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val kinds = listOf(
                                DateFilterKind.DAY to strings.filterDay,
                                DateFilterKind.DATE to strings.filterDate,
                                DateFilterKind.MONTH to strings.filterMonth,
                                DateFilterKind.QUARTER to strings.filterQuarter,
                                DateFilterKind.YEAR to strings.filterYear,
                                DateFilterKind.CUSTOM to strings.filterCustom,
                                DateFilterKind.ALL to strings.filterAll
                            )
                            kinds.forEach { (kind, label) ->
                                FilterChip(
                                    selected = currentDateFilter.kind() == kind,
                                    onClick = {
                                        val next = when (kind) {
                                            DateFilterKind.ALL -> DateFilter.All
                                            DateFilterKind.DAY -> DateFilter.ByDay(DayFilterMode.TODAY)
                                            DateFilterKind.DATE -> DateFilter.ByDate(today)
                                            DateFilterKind.MONTH -> DateFilter.ByMonth(todayYmd.year, todayYmd.month)
                                            DateFilterKind.QUARTER -> DateFilter.ByQuarter(
                                                todayYmd.year,
                                                DateHelper.quarterOfMonth(todayYmd.month)
                                            )
                                            DateFilterKind.YEAR -> DateFilter.ByYear(todayYmd.year)
                                            DateFilterKind.CUSTOM -> DateFilter.CustomRange(
                                                DateHelper.startOfMonth(todayYmd.year, todayYmd.month),
                                                today
                                            )
                                        }
                                        onDateFilterChange(next)
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("filter_mode_${kind.name.lowercase()}")
                                )
                            }
                        }

                        // Sub-controls for selected DateFilter
                        when (currentDateFilter) {
                            is DateFilter.All -> Unit
                            is DateFilter.ByDay -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = currentDateFilter.mode == DayFilterMode.TODAY,
                                            onClick = { onDateFilterChange(DateFilter.ByDay(DayFilterMode.TODAY)) },
                                            label = { Text(strings.today) },
                                            modifier = Modifier.testTag("filter_day_today")
                                        )
                                        FilterChip(
                                            selected = currentDateFilter.mode == DayFilterMode.YESTERDAY,
                                            onClick = { onDateFilterChange(DateFilter.ByDay(DayFilterMode.YESTERDAY)) },
                                            label = { Text(strings.yesterday) },
                                            modifier = Modifier.testTag("filter_day_yesterday")
                                        )
                                        FilterChip(
                                            selected = currentDateFilter.mode == DayFilterMode.DAY_OF_WEEK,
                                            onClick = {
                                                onDateFilterChange(
                                                    DateFilter.ByDay(
                                                        DayFilterMode.DAY_OF_WEEK,
                                                        currentDateFilter.dayOfWeek
                                                    )
                                                )
                                            },
                                            label = { Text(strings.selectDayOfWeek) },
                                            modifier = Modifier.testTag("filter_day_weekday")
                                        )
                                    }
                                    if (currentDateFilter.mode == DayFilterMode.DAY_OF_WEEK) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            (1..7).forEach { dow ->
                                                FilterChip(
                                                    selected = currentDateFilter.dayOfWeek == dow,
                                                    onClick = {
                                                        onDateFilterChange(
                                                            DateFilter.ByDay(DayFilterMode.DAY_OF_WEEK, dow)
                                                        )
                                                    },
                                                    label = { Text(DateHelper.dayName(dow, lang)) },
                                                    modifier = Modifier.testTag("filter_dow_$dow")
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            is DateFilter.ByDate -> {
                                OutlinedButton(
                                    onClick = { pickingSingleDate = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("filter_pick_date_btn")
                                ) {
                                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(DateHelper.formatDateWithDay(currentDateFilter.epochDay, lang))
                                }
                            }

                            is DateFilter.ByMonth -> {
                                StepperRow(
                                    label = "${DateHelper.monthName(currentDateFilter.month, lang)} ${currentDateFilter.year}",
                                    onPrev = {
                                        val (y, m) = DateHelper.shiftMonth(currentDateFilter.year, currentDateFilter.month, -1)
                                        onDateFilterChange(DateFilter.ByMonth(y, m))
                                    },
                                    onNext = {
                                        val (y, m) = DateHelper.shiftMonth(currentDateFilter.year, currentDateFilter.month, 1)
                                        onDateFilterChange(DateFilter.ByMonth(y, m))
                                    }
                                )
                            }

                            is DateFilter.ByQuarter -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StepperRow(
                                        label = currentDateFilter.year.toString(),
                                        onPrev = {
                                            onDateFilterChange(currentDateFilter.copy(year = currentDateFilter.year - 1))
                                        },
                                        onNext = {
                                            onDateFilterChange(currentDateFilter.copy(year = currentDateFilter.year + 1))
                                        }
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        (1..4).forEach { q ->
                                            FilterChip(
                                                selected = currentDateFilter.quarter == q,
                                                onClick = {
                                                    onDateFilterChange(currentDateFilter.copy(quarter = q))
                                                },
                                                label = { Text(DateHelper.quarterLabel(q, lang)) },
                                                modifier = Modifier.testTag("filter_quarter_$q")
                                            )
                                        }
                                    }
                                }
                            }

                            is DateFilter.ByYear -> {
                                StepperRow(
                                    label = currentDateFilter.year.toString(),
                                    onPrev = { onDateFilterChange(DateFilter.ByYear(currentDateFilter.year - 1)) },
                                    onNext = { onDateFilterChange(DateFilter.ByYear(currentDateFilter.year + 1)) }
                                )
                            }

                            is DateFilter.CustomRange -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { pickingFromDate = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("filter_from_date_btn")
                                    ) {
                                        Text(
                                            text = "${strings.fromDate}: ${DateHelper.formatShortDate(currentDateFilter.fromEpochDay, lang)}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { pickingToDate = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("filter_to_date_btn")
                                    ) {
                                        Text(
                                            text = "${strings.toDate}: ${DateHelper.formatShortDate(currentDateFilter.toEpochDay, lang)}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Category Filter (works with EVERY date filter!)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.categoryLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.reportFilter.selectedCategoryKey == null,
                                    onClick = { onCategoryFilterChange(null) },
                                    label = { Text(strings.allCategories) },
                                    modifier = Modifier.testTag("report_cat_all")
                                )
                                state.reportFilterCategories.forEach { (key, label) ->
                                    FilterChip(
                                        selected = state.reportFilter.selectedCategoryKey == key,
                                        onClick = { onCategoryFilterChange(key) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("report_cat_$key")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Grand Total Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.grandTotal,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = CurrencyFormatter.format(state.reportSummary.grandTotal, currency),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("reports_grand_total")
                            )
                            Text(
                                text = filterSummaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = strings.entriesCount(state.reportSummary.entries.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("reports_entry_count")
                            )
                        }
                    }
                }
            }

            // Export Actions (PDF & Excel/CSV)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onExportPdf(filterSummaryText) },
                        enabled = state.reportSummary.entries.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_pdf_btn")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { onExportCsv(filterSummaryText) },
                        enabled = state.reportSummary.entries.isNotEmpty(),
                        colors = ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_csv_btn")
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportCsv, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Category-wise Totals
            if (state.reportSummary.categoryTotals.isNotEmpty()) {
                item {
                    Text(
                        text = strings.categoryWiseTotals,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            state.reportSummary.categoryTotals.forEach { catTotal ->
                                val accent = Color(catTotal.colorHex)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = categoryIconForKey(catTotal.iconKey),
                                            contentDescription = catTotal.displayName,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = catTotal.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.entriesCount(catTotal.entryCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = CurrencyFormatter.format(catTotal.totalAmount, currency),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${"%.1f".format(catTotal.percentage)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Detailed List or Friendly Empty State
            if (state.reportSummary.entries.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_wallet),
                                contentDescription = strings.noFilteredExpensesTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Text(
                                text = strings.noFilteredExpensesTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = strings.noFilteredExpensesBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = strings.detailedList,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(state.reportSummary.entries, key = { "rep_${it.id}" }) { entry ->
                    ExpenseItemCard(
                        expense = entry,
                        categoriesByKey = categoriesByKey,
                        currencyCode = currency,
                        language = lang,
                        onEdit = { onEditExpense(entry) },
                        onDelete = { onDeleteExpense(entry) }
                    )
                }
                item {
                    Spacer(
                        modifier = Modifier
                            .height(72.dp)
                            .testTag("reports_bottom_spacer")
                    )
                }
            }
        }
    }

    if (pickingSingleDate && currentDateFilter is DateFilter.ByDate) {
        DatePickerModal(
            initialEpochDay = currentDateFilter.epochDay,
            onDateSelected = {
                onDateFilterChange(DateFilter.ByDate(it))
                pickingSingleDate = false
            },
            onDismiss = { pickingSingleDate = false }
        )
    }
    if (pickingFromDate && currentDateFilter is DateFilter.CustomRange) {
        DatePickerModal(
            initialEpochDay = currentDateFilter.fromEpochDay,
            onDateSelected = { newFrom ->
                val to = maxOf(newFrom, currentDateFilter.toEpochDay)
                onDateFilterChange(DateFilter.CustomRange(newFrom, to))
                pickingFromDate = false
            },
            onDismiss = { pickingFromDate = false }
        )
    }
    if (pickingToDate && currentDateFilter is DateFilter.CustomRange) {
        DatePickerModal(
            initialEpochDay = currentDateFilter.toEpochDay,
            onDateSelected = { newTo ->
                val from = minOf(currentDateFilter.fromEpochDay, newTo)
                onDateFilterChange(DateFilter.CustomRange(from, newTo))
                pickingToDate = false
            },
            onDismiss = { pickingToDate = false }
        )
    }
}

@Composable
private fun StepperRow(
    label: String,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = onNext,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
            }
        }
    }
}

private fun describeFilter(
    filter: DateFilter,
    selectedCatKey: String?,
    categoryOptions: List<Pair<String, String>>,
    strings: AppStrings,
    language: AppLanguage
): String {
    val datePart = when (filter) {
        is DateFilter.All -> strings.filterAll
        is DateFilter.ByDay -> when (filter.mode) {
            DayFilterMode.TODAY -> strings.today
            DayFilterMode.YESTERDAY -> strings.yesterday
            DayFilterMode.DAY_OF_WEEK -> DateHelper.dayName(filter.dayOfWeek, language)
        }
        is DateFilter.ByDate -> DateHelper.formatDateWithDay(filter.epochDay, language)
        is DateFilter.ByMonth -> "${DateHelper.monthName(filter.month, language)} ${filter.year}"
        is DateFilter.ByQuarter -> "${DateHelper.quarterLabel(filter.quarter, language)} • ${filter.year}"
        is DateFilter.ByYear -> "${strings.filterYear} ${filter.year}"
        is DateFilter.CustomRange ->
            "${DateHelper.formatShortDate(filter.fromEpochDay, language)} – ${DateHelper.formatShortDate(filter.toEpochDay, language)}"
    }
    val catPart = if (selectedCatKey == null) {
        strings.allCategories
    } else {
        categoryOptions.firstOrNull { it.first == selectedCatKey }?.second ?: selectedCatKey
    }
    return "$datePart • $catPart"
}
