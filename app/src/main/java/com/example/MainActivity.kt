package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppDatabase
import com.example.data.preferences.DataStoreSettingsRepository
import com.example.data.repository.ExpenseRepository
import com.example.domain.DateHelper
import com.example.export.ReportExporter
import com.example.localization.stringsFor
import com.example.ui.DailyExpenseApp
import com.example.ui.viewmodel.ExpenseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val repository = ExpenseRepository(db.categoryDao(), db.expenseDao())
        val settingsRepository = DataStoreSettingsRepository(applicationContext)

        setContent {
            val viewModel: ExpenseViewModel = viewModel(
                factory = ExpenseViewModel.Factory(repository, settingsRepository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            var pendingFilterLabel by remember { mutableStateOf("") }
            var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

            val pdfExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/pdf")
            ) { uri ->
                if (uri != null) {
                    val snapshot = uiState
                    val strings = stringsFor(snapshot.settings.language)
                    val label = pendingFilterLabel
                    scope.launch {
                        val success = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openOutputStream(uri)?.use { stream ->
                                    ReportExporter.writePdfToStream(
                                        outputStream = stream,
                                        summary = snapshot.reportSummary,
                                        categories = snapshot.categories,
                                        filterLabel = label,
                                        currencyCode = snapshot.settings.currencyCode,
                                        language = snapshot.settings.language
                                    )
                                } ?: error("Cannot open output stream")
                            }.isSuccess
                        }
                        viewModel.emitMessage(if (success) strings.exportSuccess else strings.exportFailed)
                    }
                }
            }

            val csvExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("text/csv")
            ) { uri ->
                if (uri != null) {
                    val snapshot = uiState
                    val strings = stringsFor(snapshot.settings.language)
                    val label = pendingFilterLabel
                    scope.launch {
                        val success = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openOutputStream(uri)?.use { stream ->
                                    ReportExporter.writeCsvToStream(
                                        outputStream = stream,
                                        summary = snapshot.reportSummary,
                                        categories = snapshot.categories,
                                        filterLabel = label,
                                        currencyCode = snapshot.settings.currencyCode,
                                        language = snapshot.settings.language
                                    )
                                } ?: error("Cannot open output stream")
                            }.isSuccess
                        }
                        viewModel.emitMessage(if (success) strings.exportSuccess else strings.exportFailed)
                    }
                }
            }

            val backupCreateLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    val strings = stringsFor(uiState.settings.language)
                    scope.launch {
                        val json = viewModel.createBackupJson()
                        val success = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openOutputStream(uri)?.use { stream ->
                                    stream.write(json.toByteArray(Charsets.UTF_8))
                                    stream.flush()
                                } ?: error("Cannot open output stream")
                            }.isSuccess
                        }
                        viewModel.emitMessage(if (success) strings.backupSuccess else strings.exportFailed)
                    }
                }
            }

            val restoreOpenLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val strings = stringsFor(uiState.settings.language)
                    scope.launch {
                        val json = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                                    it.readText()
                                }
                            }.getOrNull()
                        }
                        if (json.isNullOrBlank()) {
                            viewModel.emitMessage(strings.restoreFailed)
                        } else {
                            pendingRestoreJson = json
                        }
                    }
                }
            }

            DailyExpenseApp(
                viewModel = viewModel,
                onRequestExportPdf = { filterLabel ->
                    pendingFilterLabel = filterLabel
                    val dateStamp = DateHelper.formatIsoDate(DateHelper.todayEpochDay())
                    pdfExportLauncher.launch("expense_report_$dateStamp.pdf")
                },
                onRequestExportCsv = { filterLabel ->
                    pendingFilterLabel = filterLabel
                    val dateStamp = DateHelper.formatIsoDate(DateHelper.todayEpochDay())
                    csvExportLauncher.launch("expense_report_$dateStamp.csv")
                },
                onRequestBackup = {
                    val dateStamp = DateHelper.formatIsoDate(DateHelper.todayEpochDay())
                    backupCreateLauncher.launch("daily_expense_backup_$dateStamp.json")
                },
                onRequestRestore = {
                    restoreOpenLauncher.launch(arrayOf("application/json", "*/*"))
                },
                pendingRestoreJson = pendingRestoreJson,
                onConsumeRestoreDialog = { pendingRestoreJson = null }
            )
        }
    }
}
