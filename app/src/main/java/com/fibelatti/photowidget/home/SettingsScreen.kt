package com.fibelatti.photowidget.home

import android.app.AlarmManager
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.app.AlarmManagerCompat
import androidx.core.content.getSystemService
import com.fibelatti.photowidget.BuildConfig
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.configure.BackgroundRestrictionBottomSheet
import com.fibelatti.photowidget.configure.ExactAlarmsDialog
import com.fibelatti.photowidget.platform.requestScheduleExactAlarmIntent
import com.fibelatti.photowidget.widget.PhotoWidgetRescheduleReceiver
import com.fibelatti.ui.component.AutoSizeText
import com.fibelatti.ui.component.ListItem
import com.fibelatti.ui.component.SegmentedColumn
import com.fibelatti.ui.component.rememberAppSheetState
import com.fibelatti.ui.foundation.Shapes
import com.fibelatti.ui.icons.Alarm
import com.fibelatti.ui.icons.Album
import com.fibelatti.ui.icons.AppIcons
import com.fibelatti.ui.icons.Appearance
import com.fibelatti.ui.icons.Backup
import com.fibelatti.ui.icons.Battery
import com.fibelatti.ui.icons.Default
import com.fibelatti.ui.icons.DynamicColor
import com.fibelatti.ui.icons.HardDrive
import com.fibelatti.ui.icons.KeepAlive
import com.fibelatti.ui.icons.PrivacyPolicy
import com.fibelatti.ui.icons.Question
import com.fibelatti.ui.icons.Rate
import com.fibelatti.ui.icons.Send
import com.fibelatti.ui.icons.Settings
import com.fibelatti.ui.icons.Translation
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme
import com.google.android.material.color.DynamicColors

@Composable
fun SettingsScreen(
    onDefaultsClick: () -> Unit,
    onWidgetSettingsClick: () -> Unit,
    onScreenSaverClick: () -> Unit,
    onDataSaverClick: () -> Unit,
    onKeepAliveClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onColorsClick: () -> Unit,
    onAppLanguageClick: () -> Unit,
    onBackupClick: () -> Unit,
    onSendFeedbackClick: () -> Unit,
    onRateClick: () -> Unit,
    onShareClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onViewLicensesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val localContext = LocalContext.current
    val alarmManager: AlarmManager = remember { requireNotNull(localContext.getSystemService()) }
    val powerManager: PowerManager? = remember { localContext.getSystemService<PowerManager>() }

    var isBatteryUsageRestricted by remember {
        mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(localContext.packageName) != true)
    }
    var canScheduleExactAlarms by remember {
        mutableStateOf(AlarmManagerCompat.canScheduleExactAlarms(alarmManager))
    }

    var showExactAlarmsDialog by rememberSaveable {
        mutableStateOf(false)
    }
    val checkExactAlarmBehaviorChange = {
        canScheduleExactAlarms = AlarmManagerCompat.canScheduleExactAlarms(alarmManager)
        if (canScheduleExactAlarms) {
            localContext.sendBroadcast(PhotoWidgetRescheduleReceiver.intent(localContext))
        }
    }
    val exactAlarmsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        checkExactAlarmBehaviorChange()
    }

    val batteryOptimizationSheetState = rememberAppSheetState()

    SettingsScreen(
        onDefaultsClick = onDefaultsClick,
        onWidgetSettingsClick = onWidgetSettingsClick,
        onScreenSaverClick = onScreenSaverClick,
        onDataSaverClick = onDataSaverClick,
        canScheduleExactAlarms = canScheduleExactAlarms,
        onScheduleExactAlarmsClick = { showExactAlarmsDialog = true },
        isBatteryUsageRestricted = isBatteryUsageRestricted,
        onBatteryOptimizationClick = { batteryOptimizationSheetState.showBottomSheet() },
        onKeepAliveClick = onKeepAliveClick,
        onAppearanceClick = onAppearanceClick,
        onColorsClick = onColorsClick,
        onAppLanguageClick = onAppLanguageClick,
        onBackupClick = onBackupClick,
        onSendFeedbackClick = onSendFeedbackClick,
        onRateClick = onRateClick,
        onShareClick = onShareClick,
        onPrivacyPolicyClick = onPrivacyPolicyClick,
        onViewLicensesClick = onViewLicensesClick,
        modifier = modifier,
    )

    if (showExactAlarmsDialog) {
        ExactAlarmsDialog(
            onDismiss = {
                showExactAlarmsDialog = false
            },
            onConfirm = {
                exactAlarmsPermissionLauncher.launch(requestScheduleExactAlarmIntent(localContext))
                showExactAlarmsDialog = false
            },
        )
    }

    BackgroundRestrictionBottomSheet(
        sheetState = batteryOptimizationSheetState,
        onDismissRequest = {
            isBatteryUsageRestricted = powerManager?.isIgnoringBatteryOptimizations(localContext.packageName) != true
            checkExactAlarmBehaviorChange()
        },
    )
}

@Composable
private fun SettingsScreen(
    onDefaultsClick: () -> Unit,
    onWidgetSettingsClick: () -> Unit,
    onScreenSaverClick: () -> Unit,
    onDataSaverClick: () -> Unit,
    canScheduleExactAlarms: Boolean,
    onScheduleExactAlarmsClick: () -> Unit,
    isBatteryUsageRestricted: Boolean,
    onBatteryOptimizationClick: () -> Unit,
    onKeepAliveClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onColorsClick: () -> Unit,
    onAppLanguageClick: () -> Unit,
    onBackupClick: () -> Unit,
    onSendFeedbackClick: () -> Unit,
    onRateClick: () -> Unit,
    onShareClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onViewLicensesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showDynamicColors: Boolean = DynamicColors.isDynamicColorAvailable() || LocalInspectionMode.current
    val localContext = LocalContext.current
    // Devices without screen saver support usually have no screen saver settings either
    val showScreenSaver: Boolean = remember(localContext) {
        Intent(Settings.ACTION_DREAM_SETTINGS).resolveActivity(localContext.packageManager) != null
    } || LocalInspectionMode.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(all = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsSectionHeader(
            text = R.string.photo_widget_home_section_widgets,
        )

        SegmentedColumn {
            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Default),
                    label = R.string.widget_defaults_title,
                    onClick = onDefaultsClick,
                    description = R.string.widget_defaults_description,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Settings),
                    label = R.string.widget_settings_title,
                    onClick = onWidgetSettingsClick,
                    description = R.string.widget_settings_description,
                    shape = shape,
                )
            }

            if (showScreenSaver) {
                item { shape: Shape ->
                    SettingsListItem(
                        icon = rememberVectorPainter(AppIcons.Album),
                        label = R.string.screen_saver_settings_link,
                        onClick = onScreenSaverClick,
                        description = R.string.screen_saver_settings_link_description,
                        shape = shape,
                    )
                }
            }
        }

        SettingsSectionHeader(
            text = R.string.photo_widget_home_section_background_activity,
        )

        SegmentedColumn {
            item(visible = !canScheduleExactAlarms) { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Alarm),
                    label = R.string.photo_widget_configure_interval_grant_permission,
                    onClick = onScheduleExactAlarmsClick,
                    description = R.string.photo_widget_configure_interval_grant_permission_description,
                    shape = shape,
                )
            }

            item(visible = isBatteryUsageRestricted) { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Battery),
                    label = R.string.photo_widget_configure_battery_optimization,
                    onClick = onBatteryOptimizationClick,
                    description = R.string.photo_widget_configure_battery_optimization_description,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.KeepAlive),
                    label = R.string.photo_widget_keep_alive_service_dialog_title,
                    onClick = onKeepAliveClick,
                    description = R.string.photo_widget_home_background_service_description,
                    shape = shape,
                )
            }
        }

        SettingsSectionHeader(
            text = R.string.photo_widget_home_section_data,
        )

        SegmentedColumn {
            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.HardDrive),
                    label = R.string.photo_widget_home_data_saver,
                    onClick = onDataSaverClick,
                    description = R.string.photo_widget_home_data_saver_description,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Backup),
                    label = R.string.photo_widget_home_backup,
                    onClick = onBackupClick,
                    description = R.string.photo_widget_home_backup_description,
                    shape = shape,
                )
            }
        }

        SettingsSectionHeader(
            text = R.string.photo_widget_home_section_appearance,
        )

        SegmentedColumn {
            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Appearance),
                    label = R.string.photo_widget_home_appearance,
                    onClick = onAppearanceClick,
                    shape = shape,
                )
            }

            if (showDynamicColors) {
                item { shape: Shape ->
                    SettingsListItem(
                        icon = rememberVectorPainter(AppIcons.DynamicColor),
                        label = R.string.photo_widget_home_dynamic_colors,
                        onClick = onColorsClick,
                        shape = shape,
                    )
                }
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Translation),
                    label = R.string.photo_widget_home_translations,
                    onClick = onAppLanguageClick,
                    shape = shape,
                )
            }
        }

        SettingsSectionHeader(
            text = R.string.photo_widget_home_section_about,
        )

        SegmentedColumn {
            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Question),
                    label = R.string.photo_widget_home_help_settings,
                    onClick = onSendFeedbackClick,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Rate),
                    label = R.string.photo_widget_home_rate,
                    onClick = onRateClick,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.Send),
                    label = R.string.photo_widget_home_share,
                    onClick = onShareClick,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                SettingsListItem(
                    icon = rememberVectorPainter(AppIcons.PrivacyPolicy),
                    label = R.string.photo_widget_home_privacy_policy,
                    onClick = onPrivacyPolicyClick,
                    shape = shape,
                )
            }
        }

        SettingsFooter(
            onViewLicensesClick = onViewLicensesClick,
            modifier = Modifier.padding(top = 48.dp, bottom = 32.dp),
        )
    }
}

@Composable
private fun SettingsFooter(
    onViewLicensesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val localResources = LocalResources.current
    val localUriHandler = LocalUriHandler.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AutoSizeText(
            text = stringResource(id = R.string.photo_widget_home_developer),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge,
        )

        AutoSizeText(
            text = remember(localResources) {
                buildString {
                    append(localResources.getString(R.string.photo_widget_home_version, BuildConfig.VERSION_NAME))
                    append(" ")
                    append("(${localResources.getString(R.string.photo_widget_home_changelog)})")
                }
            },
            modifier = Modifier
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    onClick = {
                        localUriHandler.openUri("https://www.fibelatti.com/changelog/material-photo-widget")
                    },
                    role = Role.Button,
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            style = MaterialTheme.typography.labelMedium,
        )

        AutoSizeText(
            text = stringResource(id = R.string.photo_widget_home_view_licenses),
            modifier = Modifier
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onViewLicensesClick, role = Role.Button)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    @StringRes text: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(id = text),
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(top = 24.dp, bottom = 4.dp),
        color = MaterialTheme.colorScheme.secondary,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun SettingsListItem(
    icon: Painter,
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = Shapes.StandaloneShape,
    @StringRes description: Int? = null,
) {
    ListItem(
        headlineText = stringResource(id = label),
        onClick = onClick,
        modifier = modifier,
        supportingText = description?.let { stringResource(id = description) },
        leadingContent = {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        },
        shape = shape,
    )
}

// region Previews
@Composable
@PreviewAll
private fun SettingsScreenPreview() {
    ExtendedTheme {
        SettingsScreen(
            onDefaultsClick = {},
            onWidgetSettingsClick = {},
            onScreenSaverClick = {},
            onDataSaverClick = {},
            canScheduleExactAlarms = false,
            onScheduleExactAlarmsClick = {},
            isBatteryUsageRestricted = true,
            onBatteryOptimizationClick = {},
            onKeepAliveClick = {},
            onAppearanceClick = {},
            onColorsClick = {},
            onAppLanguageClick = {},
            onBackupClick = {},
            onSendFeedbackClick = {},
            onRateClick = {},
            onShareClick = {},
            onPrivacyPolicyClick = {},
            onViewLicensesClick = {},
        )
    }
}
// endregion Previews
