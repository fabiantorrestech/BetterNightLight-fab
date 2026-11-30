package io.github.paulsnuff.betternightlight.ui.screens.home.automation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.paulsnuff.betternightlight.R
import io.github.paulsnuff.betternightlight.data.extraDimStrengthRange
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MAX
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MIN
import io.github.paulsnuff.betternightlight.domain.model.ExtraDimDay
import io.github.paulsnuff.betternightlight.domain.model.ExtraDimSchedule
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import io.github.paulsnuff.betternightlight.ui.components.IconBubble
import io.github.paulsnuff.betternightlight.ui.screens.home.AutomationActions
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Which time picker is open: [day]'s on time or off time. */
private data class ExtraDimTimeTarget(
    val day: DayOfWeek,
    val isOn: Boolean,
)

/** Fork: Android's Extra Dim, switched on and off at its own times on each weekday. */
@Composable
internal fun ExtraDimSection(
    schedule: ExtraDimSchedule,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: AutomationActions,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "extraDimExpandRotation",
    )
    val locale = Locale.getDefault()
    val week = remember(locale) { localeWeek(locale) }
    var timeTarget by remember { mutableStateOf<ExtraDimTimeTarget?>(null) }

    val scheduledDays = schedule.days.values.count { it.isScheduled }
    val summary =
        if (scheduledDays == 0) {
            stringResource(R.string.home_extra_dim_summary_none)
        } else {
            pluralStringResource(R.plurals.home_extra_dim_summary_days, scheduledDays, scheduledDays)
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column {
            ListItem(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .clickable { onExpandedChange(!expanded) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { IconBubble(icon = Icons.Rounded.BrightnessLow) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.home_extra_dim_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                supportingContent = {
                    if (!expanded) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                trailingContent = {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription =
                            stringResource(
                                if (expanded) R.string.home_extra_dim_collapse else R.string.home_extra_dim_expand,
                            ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                            Modifier
                                .size(24.dp)
                                .graphicsLayer { rotationZ = rotation },
                    )
                },
            )

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(animationSpec = tween(200)) + expandVertically(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(150)) + shrinkVertically(animationSpec = tween(150)),
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    ExtraDimHeaderRow()
                    week.forEach { day ->
                        ExtraDimDayRow(
                            day = day,
                            config = schedule.day(day),
                            locale = locale,
                            onChange = { actions.onExtraDimDayChange(day, it) },
                            onTimeClick = { isOn -> timeTarget = ExtraDimTimeTarget(day, isOn) },
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    ExtraDimIntensity(
                        level = schedule.level,
                        onLevelChange = actions.onExtraDimLevelChange,
                    )

                    Text(
                        text = stringResource(R.string.home_extra_dim_manual_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    timeTarget?.let { target ->
        val config = schedule.day(target.day)
        val initial = if (target.isOn) config.onTime else config.offTime
        val dayName = target.day.getDisplayName(TextStyle.FULL, locale)
        TimePickerDialogHost(
            title =
                stringResource(
                    if (target.isOn) R.string.home_extra_dim_on_title else R.string.home_extra_dim_off_title,
                    dayName,
                ),
            initialHour = initial.hour,
            initialMinute = initial.minute,
            onDismiss = { timeTarget = null },
            onConfirm = { hour, minute ->
                val picked = TimeOfDay.of(hour, minute)
                // Picking a time also switches that time on.
                val updated =
                    if (target.isOn) {
                        config.copy(onEnabled = true, onTime = picked)
                    } else {
                        config.copy(offEnabled = true, offTime = picked)
                    }
                actions.onExtraDimDayChange(target.day, updated)
                timeTarget = null
            },
        )
    }
}

private val DAY_LABEL_WIDTH = 44.dp

@Composable
private fun ExtraDimHeaderRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.width(DAY_LABEL_WIDTH)) {}
        listOf(R.string.home_extra_dim_column_on, R.string.home_extra_dim_column_off).forEach { label ->
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun ExtraDimDayRow(
    day: DayOfWeek,
    config: ExtraDimDay,
    locale: Locale,
    onChange: (ExtraDimDay) -> Unit,
    onTimeClick: (isOn: Boolean) -> Unit,
) {
    val fullName = day.getDisplayName(TextStyle.FULL, locale)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = day.getDisplayName(TextStyle.SHORT, locale),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(DAY_LABEL_WIDTH),
        )
        ToggleTime(
            checked = config.onEnabled,
            time = config.onTime,
            nextDay = false,
            description = stringResource(R.string.home_extra_dim_on_title, fullName),
            onCheckedChange = { onChange(config.copy(onEnabled = it)) },
            onTimeClick = { onTimeClick(true) },
            modifier = Modifier.weight(1f),
        )
        ToggleTime(
            checked = config.offEnabled,
            time = config.offTime,
            nextDay = config.offEnabled && config.offIsNextDay,
            description = stringResource(R.string.home_extra_dim_off_title, fullName),
            onCheckedChange = { onChange(config.copy(offEnabled = it)) },
            onTimeClick = { onTimeClick(false) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ToggleTime(
    checked: Boolean,
    time: TimeOfDay,
    nextDay: Boolean,
    description: String,
    onCheckedChange: (Boolean) -> Unit,
    onTimeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = description },
        )
        Column(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onTimeClick)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Text(
                text = formatTime(time.hour, time.minute),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = if (checked) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.6f),
            )
            if (nextDay) {
                Text(
                    text = stringResource(R.string.home_extra_dim_next_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ExtraDimIntensity(
    level: Int,
    onLevelChange: (Int) -> Unit,
) {
    val strengthRange = remember { extraDimStrengthRange() }
    var sliderValue by remember(level) { mutableFloatStateOf(level.toFloat()) }
    val shownLevel = sliderValue.roundToInt()
    val valueLabel =
        if (strengthRange != null) {
            val percent = strengthRange.first + (strengthRange.last - strengthRange.first) * shownLevel / EXTRA_DIM_LEVEL_MAX
            stringResource(R.string.home_extra_dim_intensity_value, percent)
        } else {
            stringResource(R.string.home_extra_dim_level_value, shownLevel)
        }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_extra_dim_intensity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { onLevelChange(sliderValue.roundToInt()) },
            valueRange = EXTRA_DIM_LEVEL_MIN.toFloat()..EXTRA_DIM_LEVEL_MAX.toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
