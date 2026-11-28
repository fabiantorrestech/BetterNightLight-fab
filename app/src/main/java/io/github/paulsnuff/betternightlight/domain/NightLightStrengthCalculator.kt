package io.github.paulsnuff.betternightlight.domain

import io.github.paulsnuff.betternightlight.domain.model.AutomationSchedule
import io.github.paulsnuff.betternightlight.domain.model.AutomationTrigger
import io.github.paulsnuff.betternightlight.domain.model.forNightOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

private const val FALLBACK_SUNSET_HOUR = 18
private const val FALLBACK_SUNRISE_HOUR = 6

fun resolvedBoostKelvin(schedule: AutomationSchedule): Int =
    schedule.boostKelvin
        ?: (schedule.nightLightTemperatureKelvin - BOOST_FALLBACK_OFFSET_KELVIN)
            .coerceIn(TEMPERATURE_MIN_KELVIN, TEMPERATURE_MAX_KELVIN)

fun nightWindowMinutes(
    schedule: AutomationSchedule,
    date: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): Pair<Int, Int> =
    when (schedule.trigger) {
        AutomationTrigger.MANUAL -> {
            schedule.manualStartTime.minutes to schedule.manualEndTime.minutes
        }

        AutomationTrigger.LOCATION -> {
            if (schedule.latitude != null && schedule.longitude != null) {
                val sunTimes =
                    SunTimesCalculator.compute(
                        schedule.latitude,
                        schedule.longitude,
                        date,
                        zone,
                    )
                val start =
                    (sunTimes.sunset?.hour ?: FALLBACK_SUNSET_HOUR) * 60 +
                        (sunTimes.sunset?.minute ?: 0)
                val end =
                    (sunTimes.sunrise?.hour ?: FALLBACK_SUNRISE_HOUR) * 60 +
                        (sunTimes.sunrise?.minute ?: 0)
                start.coerceIn(0, MINUTES_PER_DAY) to end.coerceIn(0, MINUTES_PER_DAY)
            } else {
                DEFAULT_MANUAL_START.minutes to DEFAULT_MANUAL_END.minutes
            }
        }
    }

/**
 * The Kelvin to apply now, or null when Night Light should be off.
 *
 * Fork: with per-weekday overrides, a night belongs to the day it starts on. Before
 * midnight's end time, the night that started yesterday (with yesterday's override) is
 * still running; otherwise tonight's schedule applies. Without overrides both are the
 * same schedule, so this matches upstream exactly.
 */
fun computeCurrentNightLightStrength(
    schedule: AutomationSchedule,
    resolvedBoostKelvin: Int = resolvedBoostKelvin(schedule),
    nowMinute: Int,
    today: DayOfWeek,
): Int? {
    val lastNight = schedule.forNightOf(today.minus(1))
    val (lastNightStart, lastNightEnd) = nightWindowMinutes(lastNight)
    val lastNightCrossesMidnight = lastNightStart > lastNightEnd
    if (lastNightCrossesMidnight && nowMinute < lastNightEnd) {
        return computeStrengthForNight(lastNight, resolvedBoostKelvin, nowMinute)
    }

    val tonight = schedule.forNightOf(today)
    val (tonightStart, tonightEnd) = nightWindowMinutes(tonight)
    val isTonightsMorningPart = tonightStart > tonightEnd && nowMinute < tonightEnd
    if (isTonightsMorningPart) {
        // These minutes belong to the night that started yesterday, which has already ended.
        return null
    }
    return computeStrengthForNight(tonight, resolvedBoostKelvin, nowMinute)
}

private fun computeStrengthForNight(
    schedule: AutomationSchedule,
    resolvedBoostKelvin: Int,
    nowMinute: Int,
): Int? {
    val (baseStartMinutes, baseEndMinutes) = nightWindowMinutes(schedule)

    return computeEffectiveKelvin(
        EffectiveKelvinInput(
            nowMinute = nowMinute,
            baseStartMinutes = baseStartMinutes,
            baseEndMinutes = baseEndMinutes,
            baseKelvin = schedule.nightLightTemperatureKelvin,
            boostEnabled = schedule.boostEnabled,
            boostStartMinutes = schedule.boostTime.minutes,
            boostKelvin = resolvedBoostKelvin,
            offEnabled = schedule.offEnabled,
            offMinutes = schedule.offTime.minutes,
            phaseTransition = schedule.phaseTransition,
        ),
    )
}
