package io.github.paulsnuff.betternightlight.ui.screens.home.automation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.paulsnuff.betternightlight.R
import io.github.paulsnuff.betternightlight.domain.model.AutomationSchedule
import io.github.paulsnuff.betternightlight.domain.model.AutomationTrigger
import io.github.paulsnuff.betternightlight.domain.model.DayOverride
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import io.github.paulsnuff.betternightlight.ui.components.TimePickerRow
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** The seven weekdays, starting on the locale's first day of the week (Sunday in the US). */
internal fun localeWeek(locale: Locale): List<DayOfWeek> {
    val first = WeekFields.of(locale).firstDayOfWeek
    return (0L until 7L).map { first.plus(it) }
}

/** Fork: one chip per weekday; a filled chip has its own times. Tapping opens [DayOverrideDialog]. */
@Composable
internal fun DayOverridesSection(
    schedule: AutomationSchedule,
    onDayOverrideChange: (DayOfWeek, DayOverride?) -> Unit,
) {
    val locale = Locale.getDefault()
    val week = remember(locale) { localeWeek(locale) }
    var editingDay by remember { mutableStateOf<DayOfWeek?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.home_automation_days_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.home_automation_days_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            week.forEach { day ->
                DayChip(
                    day = day,
                    customized = schedule.dayOverrides[day]?.isEmpty == false,
                    locale = locale,
                    onClick = { editingDay = day },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    editingDay?.let { day ->
        DayOverrideDialog(
            day = day,
            schedule = schedule,
            onDismiss = { editingDay = null },
            onSave = { override ->
                onDayOverrideChange(day, override)
                editingDay = null
            },
        )
    }
}

@Composable
private fun DayChip(
    day: DayOfWeek,
    customized: Boolean,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fullName = day.getDisplayName(TextStyle.FULL, locale)
    val description =
        if (customized) stringResource(R.string.home_automation_day_customized, fullName) else fullName
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .background(if (customized) colors.primary else colors.surfaceContainerHigh, CircleShape)
                .border(1.dp, if (customized) colors.primary else colors.outlineVariant, CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.getDisplayName(TextStyle.SHORT, locale).take(2),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (customized) colors.onPrimary else colors.onSurfaceVariant,
        )
    }
}

private enum class OffChoice { DEFAULT, NEVER, CUSTOM }

private enum class DayTimeTarget { START, END, OFF }

/**
 * Edits one weekday. Changes apply on Save; "Use default" clears the day.
 * Custom on/off times only matter for the manual trigger, but are kept when the trigger changes.
 */
@Composable
private fun DayOverrideDialog(
    day: DayOfWeek,
    schedule: AutomationSchedule,
    onDismiss: () -> Unit,
    onSave: (DayOverride?) -> Unit,
) {
    val current = schedule.dayOverrides[day] ?: DayOverride()
    var customTimes by remember { mutableStateOf(current.hasCustomTimes) }
    var start by remember { mutableStateOf(current.manualStartTime ?: schedule.manualStartTime) }
    var end by remember { mutableStateOf(current.manualEndTime ?: schedule.manualEndTime) }
    var offChoice by remember {
        mutableStateOf(
            when (current.offEnabled) {
                null -> OffChoice.DEFAULT
                false -> OffChoice.NEVER
                true -> OffChoice.CUSTOM
            },
        )
    }
    var offTime by remember { mutableStateOf(current.offTime ?: schedule.offTime) }
    var timeTarget by remember { mutableStateOf<DayTimeTarget?>(null) }

    fun buildOverride(): DayOverride =
        DayOverride(
            manualStartTime = if (customTimes) start else null,
            manualEndTime = if (customTimes) end else null,
            offEnabled =
                when (offChoice) {
                    OffChoice.DEFAULT -> null
                    OffChoice.NEVER -> false
                    OffChoice.CUSTOM -> true
                },
            offTime = if (offChoice == OffChoice.CUSTOM) offTime else null,
        )

    val defaultOffLabel =
        if (schedule.offEnabled) {
            stringResource(
                R.string.home_automation_day_off_default_at,
                formatTime(schedule.offTime.hour, schedule.offTime.minute),
            )
        } else {
            stringResource(R.string.home_automation_day_off_default_none)
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(day.getDisplayName(TextStyle.FULL, Locale.getDefault())) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (schedule.trigger == AutomationTrigger.MANUAL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_automation_day_custom_times),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = customTimes, onCheckedChange = { customTimes = it })
                    }
                    if (customTimes) {
                        TimePickerRow(
                            label = stringResource(R.string.home_automation_manual_start),
                            time = formatTime(start.hour, start.minute),
                            onClick = { timeTarget = DayTimeTarget.START },
                        )
                        TimePickerRow(
                            label = stringResource(R.string.home_automation_manual_end),
                            time = formatTime(end.hour, end.minute),
                            onClick = { timeTarget = DayTimeTarget.END },
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.home_automation_day_times_location),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = stringResource(R.string.home_automation_phase_off_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OffChoiceRow(
                    label = stringResource(R.string.home_automation_day_off_default, defaultOffLabel),
                    selected = offChoice == OffChoice.DEFAULT,
                    onClick = { offChoice = OffChoice.DEFAULT },
                )
                OffChoiceRow(
                    label = stringResource(R.string.home_automation_day_off_never),
                    selected = offChoice == OffChoice.NEVER,
                    onClick = { offChoice = OffChoice.NEVER },
                )
                OffChoiceRow(
                    label = stringResource(R.string.home_automation_day_off_custom),
                    selected = offChoice == OffChoice.CUSTOM,
                    onClick = { offChoice = OffChoice.CUSTOM },
                )
                if (offChoice == OffChoice.CUSTOM) {
                    TimePickerRow(
                        label = stringResource(R.string.home_automation_phase_off_time),
                        time = formatTime(offTime.hour, offTime.minute),
                        onClick = { timeTarget = DayTimeTarget.OFF },
                    )
                }

                TextButton(onClick = { onSave(null) }) {
                    Text(stringResource(R.string.home_automation_day_reset))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(buildOverride()) }) {
                Text(stringResource(R.string.home_automation_day_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    )

    timeTarget?.let { target ->
        val initial =
            when (target) {
                DayTimeTarget.START -> start
                DayTimeTarget.END -> end
                DayTimeTarget.OFF -> offTime
            }
        TimePickerDialogHost(
            title =
                when (target) {
                    DayTimeTarget.START -> stringResource(R.string.home_automation_manual_start)
                    DayTimeTarget.END -> stringResource(R.string.home_automation_manual_end)
                    DayTimeTarget.OFF -> stringResource(R.string.home_automation_phase_off_time)
                },
            initialHour = initial.hour,
            initialMinute = initial.minute,
            onDismiss = { timeTarget = null },
            onConfirm = { hour, minute ->
                val picked = TimeOfDay.of(hour, minute)
                when (target) {
                    DayTimeTarget.START -> start = picked
                    DayTimeTarget.END -> end = picked
                    DayTimeTarget.OFF -> offTime = picked
                }
                timeTarget = null
            },
        )
    }
}

@Composable
private fun OffChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
