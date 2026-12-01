package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemeMode
import com.example.domain.CurrencyFormatter
import com.example.localization.LocalAppStrings
import com.example.ui.viewmodel.ExpenseAppUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: ExpenseAppUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onBackupClick: () -> Unit,
    onRestoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showCustomCurrencyDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Language (English / Urdu RTL)
            item {
                SettingsSectionCard(
                    icon = Icons.Filled.Language,
                    title = strings.languageSection
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.settings.language == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("lang_en_btn")
                        ) {
                            Text(strings.englishOption)
                        }
                        SegmentedButton(
                            selected = state.settings.language == AppLanguage.UR,
                            onClick = { onLanguageChange(AppLanguage.UR) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("lang_ur_btn")
                        ) {
                            Text(strings.urduOption)
                        }
                    }
                }
            }

            // Theme Mode (System / Light / Dark)
            item {
                SettingsSectionCard(
                    icon = Icons.Filled.DarkMode,
                    title = strings.themeSection
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.settings.themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeChange(ThemeMode.SYSTEM) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                            modifier = Modifier.testTag("theme_system_btn")
                        ) {
                            Text(strings.themeSystem, maxLines = 1)
                        }
                        SegmentedButton(
                            selected = state.settings.themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                            modifier = Modifier.testTag("theme_light_btn")
                        ) {
                            Text(strings.themeLight, maxLines = 1)
                        }
                        SegmentedButton(
                            selected = state.settings.themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                            modifier = Modifier.testTag("theme_dark_btn")
                        ) {
                            Text(strings.themeDark, maxLines = 1)
                        }
                    }
                }
            }

            // Currency Selector (PKR default + presets + custom)
            item {
                SettingsSectionCard(
                    icon = Icons.Filled.Payments,
                    title = strings.currencySection
                ) {
                    val isCustom = state.settings.currencyCode !in CurrencyFormatter.PRESET_CURRENCIES
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyFormatter.PRESET_CURRENCIES.forEach { code ->
                            FilterChip(
                                selected = state.settings.currencyCode == code,
                                onClick = { onCurrencyChange(code) },
                                label = { Text(code) },
                                modifier = Modifier.testTag("currency_chip_$code")
                            )
                        }
                        FilterChip(
                            selected = isCustom,
                            onClick = { showCustomCurrencyDialog = true },
                            label = {
                                Text(
                                    if (isCustom) "${strings.customCurrency}: ${state.settings.currencyCode}"
                                    else strings.customCurrency
                                )
                            },
                            modifier = Modifier.testTag("currency_chip_custom")
                        )
                    }
                }
            }

            // Offline Backup & Restore
            item {
                SettingsSectionCard(
                    icon = Icons.Filled.CloudUpload,
                    title = strings.backupRestoreSection
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onBackupClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("backup_file_btn")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.backupToFile)
                        }
                        OutlinedButton(
                            onClick = onRestoreClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("restore_file_btn")
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.restoreFromFile)
                        }
                    }
                }
            }
        }
    }

    if (showCustomCurrencyDialog) {
        var customCode by remember { mutableStateOf(state.settings.currencyCode) }
        AlertDialog(
            onDismissRequest = { showCustomCurrencyDialog = false },
            title = { Text(strings.customCurrency) },
            text = {
                OutlinedTextField(
                    value = customCode,
                    onValueChange = { if (it.length <= 8) customCode = it.uppercase() },
                    label = { Text(strings.currencySection) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customCode.isNotBlank()) {
                            onCurrencyChange(customCode.trim())
                        }
                        showCustomCurrencyDialog = false
                    }
                ) {
                    Text(strings.apply)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomCurrencyDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}
