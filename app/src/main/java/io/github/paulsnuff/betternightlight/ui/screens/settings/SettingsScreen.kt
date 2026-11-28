package io.github.paulsnuff.betternightlight.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.paulsnuff.betternightlight.R
import io.github.paulsnuff.betternightlight.data.AppLanguage
import io.github.paulsnuff.betternightlight.data.AppThemeMode
import io.github.paulsnuff.betternightlight.data.TemperatureMethod
import io.github.paulsnuff.betternightlight.data.TimeFormat
import io.github.paulsnuff.betternightlight.ui.components.AppSwitch
import io.github.paulsnuff.betternightlight.ui.components.IconBubble
import io.github.paulsnuff.betternightlight.ui.components.SingleChoiceDialog
import io.github.paulsnuff.betternightlight.ui.theme.BetterNightLightTheme

private val AppThemeMode.titleRes: Int
    get() =
        when (this) {
            AppThemeMode.SYSTEM -> R.string.settings_theme_system
            AppThemeMode.LIGHT -> R.string.settings_theme_light
            AppThemeMode.DARK -> R.string.settings_theme_dark
        }

private val AppLanguage.titleRes: Int
    get() =
        when (this) {
            AppLanguage.AUTO -> R.string.settings_language_auto
            AppLanguage.ENGLISH -> R.string.settings_language_en
            AppLanguage.POLISH -> R.string.settings_language_pl
        }

private const val BACKUP_MIME_TYPE = "application/json"
private const val BACKUP_FILE_NAME = "betternightlight-settings.json"

// Some file providers (e.g. Drive) report .json files as text or binary.
private val BACKUP_OPEN_MIME_TYPES = arrayOf("application/json", "text/*", "application/octet-stream")

private val TimeFormat.titleRes: Int
    get() =
        when (this) {
            TimeFormat.TWENTY_FOUR_HOUR -> R.string.settings_time_format_24
            TimeFormat.TWELVE_HOUR -> R.string.settings_time_format_12
        }

private val TemperatureMethod.titleRes: Int
    get() =
        when (this) {
            TemperatureMethod.STANDARD -> R.string.settings_temperature_method_standard
            TemperatureMethod.DEEP -> R.string.settings_temperature_method_deep
        }

@Composable
fun SettingsRoute(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
    contentBottomPadding: Dp = 0.dp,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.backupResults.collect { result ->
            val message =
                when (result) {
                    BackupResult.ExportSucceeded -> context.getString(R.string.settings_backup_export_done)
                    BackupResult.ImportSucceeded -> context.getString(R.string.settings_backup_import_done)
                    is BackupResult.Failed ->
                        context.getString(R.string.settings_backup_failed, result.reason.orEmpty())
                }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    SettingsScreen(
        uiState = uiState,
        onThemeModeChange = viewModel::updateThemeMode,
        onDynamicColorChange = viewModel::updateDynamicColor,
        onLanguageChange = viewModel::updateLanguage,
        onTemperatureMethodChange = viewModel::updateTemperatureMethod,
        onTimeFormatChange = viewModel::updateTimeFormat,
        onExportSettings = viewModel::exportSettings,
        onImportSettings = viewModel::importSettings,
        modifier = modifier,
        contentBottomPadding = contentBottomPadding,
    )
}

@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onTemperatureMethodChange: (TemperatureMethod) -> Unit,
    onTimeFormatChange: (TimeFormat) -> Unit,
    onExportSettings: (Uri) -> Unit,
    onImportSettings: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    contentBottomPadding: Dp = 0.dp,
) {
    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
        ) { uri -> uri?.let(onExportSettings) }

    val importLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri -> uri?.let(onImportSettings) }

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showTemperatureMethodDialog by remember { mutableStateOf(false) }
    var showTimeFormatDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun openBatteryOptimizationSettings() {
        val requestPopup =
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = "package:${context.packageName}".toUri()
            }
        runCatching { context.startActivity(requestPopup) }
    }

    fun openLocationPermissionSettings() {
        val appDetails =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
        runCatching { context.startActivity(appDetails) }
    }

    fun isGranted(permission: String): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val backgroundLocationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (!granted) openLocationPermissionSettings()
        }

    val foregroundLocationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            } else {
                openLocationPermissionSettings()
            }
        }

    fun requestBackgroundLocation() {
        when {
            isGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION) -> {
                Unit
            }

            isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                isGranted(Manifest.permission.ACCESS_COARSE_LOCATION) -> {
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }

            else -> {
                foregroundLocationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .padding(bottom = contentBottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // Subsection: Customize
        Text(
            text = stringResource(R.string.settings_section_customize),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )

        // 1. Language setting tile
        SettingsTile(
            icon = Icons.Rounded.Language,
            title = stringResource(R.string.settings_language_title),
            subtitle = stringResource(uiState.language.titleRes),
            onClick = { showLanguageDialog = true },
        )

        // 2. Theme setting tile
        SettingsTile(
            icon = Icons.Rounded.Palette,
            title = stringResource(R.string.settings_theme_title),
            subtitle = stringResource(uiState.themeMode.titleRes),
            onClick = { showThemeDialog = true },
        )

        // Time format tile (24-hour default, 12-hour AM/PM)
        SettingsTile(
            icon = Icons.Rounded.AccessTime,
            title = stringResource(R.string.settings_time_format_title),
            subtitle = stringResource(uiState.timeFormat.titleRes),
            onClick = { showTimeFormatDialog = true },
        )

        // Temperature method tile (Standard settings write vs Deep Shizuku call)
        SettingsTile(
            icon = Icons.Rounded.Thermostat,
            title = stringResource(R.string.settings_temperature_method_title),
            subtitle =
                if (uiState.deepUnavailable) {
                    stringResource(R.string.settings_temperature_method_deep_unavailable)
                } else {
                    stringResource(uiState.temperatureMethod.titleRes)
                },
            onClick = { showTemperatureMethodDialog = true },
        )

        // 3. Material You toggle card tile (only on Android 12+, where dynamic color is supported)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onDynamicColorChange(!uiState.dynamicColor) },
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                border =
                    BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    ),
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBubble(
                        icon = Icons.Rounded.AutoAwesome,
                        size = 44.dp,
                        iconSize = 24.dp,
                    )
                    Text(
                        text = stringResource(R.string.settings_material_you_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    AppSwitch(
                        checked = uiState.dynamicColor,
                        onCheckedChange = onDynamicColorChange,
                    )
                }
            }
        }

        // 4. Battery optimization info tile
        SettingsTile(
            icon = Icons.Rounded.BatterySaver,
            title = stringResource(R.string.settings_battery_optimization_title),
            subtitle = stringResource(R.string.settings_battery_optimization_subtitle),
            onClick = ::openBatteryOptimizationSettings,
        )

        // 5. Background location permission tile
        SettingsTile(
            icon = Icons.Rounded.LocationOn,
            title = stringResource(R.string.settings_background_location_title),
            subtitle = stringResource(R.string.settings_background_location_subtitle),
            onClick = ::requestBackgroundLocation,
        )

        // Subsection: Backup (export / import all settings as a JSON file)
        Text(
            text = stringResource(R.string.settings_section_backup),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )

        SettingsTile(
            icon = Icons.Rounded.FileUpload,
            title = stringResource(R.string.settings_backup_export_title),
            subtitle = stringResource(R.string.settings_backup_export_subtitle),
            onClick = { exportLauncher.launch(BACKUP_FILE_NAME) },
        )

        SettingsTile(
            icon = Icons.Rounded.FileDownload,
            title = stringResource(R.string.settings_backup_import_title),
            subtitle = stringResource(R.string.settings_backup_import_subtitle),
            onClick = { importLauncher.launch(BACKUP_OPEN_MIME_TYPES) },
        )
    }

    // Language Selection Dialog Popup
    if (showLanguageDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_language_title),
            icon = Icons.Rounded.Language,
            options = AppLanguage.entries,
            selected = uiState.language,
            optionLabel = { stringResource(it.titleRes) },
            onSelect = {
                onLanguageChange(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    // Theme Selection Dialog Popup
    if (showThemeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_theme_title),
            icon = Icons.Rounded.Palette,
            options = AppThemeMode.entries,
            selected = uiState.themeMode,
            optionLabel = { stringResource(it.titleRes) },
            onSelect = {
                onThemeModeChange(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    // Time Format Selection Dialog Popup
    if (showTimeFormatDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_time_format_title),
            icon = Icons.Rounded.AccessTime,
            options = TimeFormat.entries,
            selected = uiState.timeFormat,
            optionLabel = { stringResource(it.titleRes) },
            onSelect = {
                onTimeFormatChange(it)
                showTimeFormatDialog = false
            },
            onDismiss = { showTimeFormatDialog = false },
        )
    }

    // Temperature Method Selection Dialog Popup
    if (showTemperatureMethodDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_temperature_method_title),
            icon = Icons.Rounded.Thermostat,
            options = TemperatureMethod.entries,
            selected = uiState.temperatureMethod,
            optionLabel = { stringResource(it.titleRes) },
            onSelect = {
                onTemperatureMethodChange(it)
                showTemperatureMethodDialog = false
            },
            onDismiss = { showTemperatureMethodDialog = false },
        )
    }
}

@Composable
private fun SettingsTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        border =
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconBubble(
                icon = icon,
                size = 44.dp,
                iconSize = 24.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    BetterNightLightTheme {
        SettingsScreen(
            uiState =
                AppUiState(
                    themeMode = AppThemeMode.SYSTEM,
                    dynamicColor = true,
                    language = AppLanguage.AUTO,
                ),
            onThemeModeChange = {},
            onDynamicColorChange = {},
            onLanguageChange = {},
            onTemperatureMethodChange = {},
            onTimeFormatChange = {},
            onExportSettings = {},
            onImportSettings = {},
        )
    }
}
