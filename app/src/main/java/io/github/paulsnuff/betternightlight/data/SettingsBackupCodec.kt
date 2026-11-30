package io.github.paulsnuff.betternightlight.data

import io.github.paulsnuff.betternightlight.domain.LATITUDE_MAX
import io.github.paulsnuff.betternightlight.domain.LATITUDE_MIN
import io.github.paulsnuff.betternightlight.domain.LONGITUDE_MAX
import io.github.paulsnuff.betternightlight.domain.LONGITUDE_MIN
import io.github.paulsnuff.betternightlight.domain.MINUTES_PER_DAY
import io.github.paulsnuff.betternightlight.domain.TEMPERATURE_MAX_KELVIN
import io.github.paulsnuff.betternightlight.domain.TEMPERATURE_MIN_KELVIN
import io.github.paulsnuff.betternightlight.domain.model.AutomationLocationSource
import io.github.paulsnuff.betternightlight.domain.model.AutomationSchedule
import io.github.paulsnuff.betternightlight.domain.model.AutomationTrigger
import io.github.paulsnuff.betternightlight.domain.model.DayOverride
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MAX
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MIN
import io.github.paulsnuff.betternightlight.domain.model.ExtraDimDay
import io.github.paulsnuff.betternightlight.domain.model.PhaseTransition
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import org.json.JSONException
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant

/**
 * Settings read from a backup file. A null field means "not in the file", so
 * importing leaves that setting unchanged. Nullable schedule values that can
 * legitimately be empty (coordinates, boost Kelvin) use [Field] to tell
 * "absent" apart from "present but empty".
 */
data class SettingsBackup(
    val themeMode: AppThemeMode? = null,
    val dynamicColor: Boolean? = null,
    val language: AppLanguage? = null,
    val temperatureMethod: TemperatureMethod? = null,
    val timeFormat: TimeFormat? = null,
    val schedule: ScheduleBackup? = null,
)

data class ScheduleBackup(
    val enabled: Boolean? = null,
    val trigger: AutomationTrigger? = null,
    val locationSource: AutomationLocationSource? = null,
    val manualStartTime: TimeOfDay? = null,
    val manualEndTime: TimeOfDay? = null,
    val latitude: Field<Double>? = null,
    val longitude: Field<Double>? = null,
    val nightLightTemperatureKelvin: Int? = null,
    val boostEnabled: Boolean? = null,
    val boostTime: TimeOfDay? = null,
    val boostKelvin: Field<Int>? = null,
    val phaseTransition: PhaseTransition? = null,
    val offEnabled: Boolean? = null,
    val offTime: TimeOfDay? = null,
    /** All weekday overrides; when present it replaces the current set (an empty object clears it). */
    val dayOverrides: Map<DayOfWeek, DayOverride>? = null,
    /** All Extra Dim weekdays; when present it replaces the current set. */
    val extraDimDays: Map<DayOfWeek, ExtraDimDay>? = null,
    val extraDimLevel: Int? = null,
) {
    /** Returns [current] with every field present in the file replaced. */
    fun applyTo(current: AutomationSchedule): AutomationSchedule =
        current.copy(
            enabled = enabled ?: current.enabled,
            trigger = trigger ?: current.trigger,
            locationSource = locationSource ?: current.locationSource,
            manualStartTime = manualStartTime ?: current.manualStartTime,
            manualEndTime = manualEndTime ?: current.manualEndTime,
            latitude = if (latitude != null) latitude.value else current.latitude,
            longitude = if (longitude != null) longitude.value else current.longitude,
            nightLightTemperatureKelvin = nightLightTemperatureKelvin ?: current.nightLightTemperatureKelvin,
            boostEnabled = boostEnabled ?: current.boostEnabled,
            boostTime = boostTime ?: current.boostTime,
            boostKelvin = if (boostKelvin != null) boostKelvin.value else current.boostKelvin,
            phaseTransition = phaseTransition ?: current.phaseTransition,
            offEnabled = offEnabled ?: current.offEnabled,
            offTime = offTime ?: current.offTime,
            dayOverrides = dayOverrides ?: current.dayOverrides,
            extraDim =
                current.extraDim.copy(
                    days = extraDimDays ?: current.extraDim.days,
                    level = extraDimLevel ?: current.extraDim.level,
                ),
        )
}

/** A value that was present in the file; [value] may still be null (JSON null). */
data class Field<T>(
    val value: T?,
)

class SettingsBackupFormatException(
    message: String,
) : Exception(message)

/** Converts settings to and from the backup JSON format. Pure; no I/O. */
object SettingsBackupCodec {
    const val FORMAT = "betternightlight-fab-settings"
    const val VERSION = 1

    private const val KEY_FORMAT = "format"
    private const val KEY_VERSION = "version"
    private const val KEY_EXPORTED_AT = "exportedAt"
    private const val KEY_PREFERENCES = "preferences"
    private const val KEY_SCHEDULE = "schedule"

    fun encode(
        preferences: UserPreferences,
        schedule: AutomationSchedule,
        exportedAt: Instant,
    ): String {
        val preferencesJson =
            JSONObject()
                .put("themeMode", preferences.themeMode.name)
                .put("dynamicColor", preferences.dynamicColor)
                .put("language", preferences.language.name)
                .put("temperatureMethod", preferences.temperatureMethod.name)
                .put("timeFormat", preferences.timeFormat.name)

        val scheduleJson =
            JSONObject()
                .put("enabled", schedule.enabled)
                .put("trigger", schedule.trigger.name)
                .put("locationSource", schedule.locationSource.name)
                .put("manualStartMinutes", schedule.manualStartTime.minutes)
                .put("manualEndMinutes", schedule.manualEndTime.minutes)
                .put("latitude", schedule.latitude ?: JSONObject.NULL)
                .put("longitude", schedule.longitude ?: JSONObject.NULL)
                .put("temperatureKelvin", schedule.nightLightTemperatureKelvin)
                .put("boostEnabled", schedule.boostEnabled)
                .put("boostMinutes", schedule.boostTime.minutes)
                .put("boostKelvin", schedule.boostKelvin ?: JSONObject.NULL)
                .put("phaseTransition", schedule.phaseTransition.name)
                .put("offEnabled", schedule.offEnabled)
                .put("offMinutes", schedule.offTime.minutes)
                .put("dayOverrides", DayOverridesJson.encode(schedule.dayOverrides))
                .put("extraDimDays", ExtraDimDaysJson.encode(schedule.extraDim.days))
                .put("extraDimLevel", schedule.extraDim.level)

        return JSONObject()
            .put(KEY_FORMAT, FORMAT)
            .put(KEY_VERSION, VERSION)
            .put(KEY_EXPORTED_AT, exportedAt.toString())
            .put(KEY_PREFERENCES, preferencesJson)
            .put(KEY_SCHEDULE, scheduleJson)
            .toString(2)
    }

    /** Parses and validates the whole file; throws before anything is applied. */
    fun decode(text: String): SettingsBackup {
        val root =
            try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw SettingsBackupFormatException("Not a JSON file")
            }
        if (root.optString(KEY_FORMAT) != FORMAT) {
            throw SettingsBackupFormatException("Not a Better Night Light settings file")
        }
        val version = root.optInt(KEY_VERSION, -1)
        if (version !in 1..VERSION) {
            throw SettingsBackupFormatException("Unsupported settings file version: $version")
        }

        val preferences = root.optJSONObject(KEY_PREFERENCES)
        val schedule = root.optJSONObject(KEY_SCHEDULE)
        return SettingsBackup(
            themeMode = preferences?.enumOrNull<AppThemeMode>("themeMode"),
            dynamicColor = preferences?.booleanOrNull("dynamicColor"),
            language = preferences?.enumOrNull<AppLanguage>("language"),
            temperatureMethod = preferences?.enumOrNull<TemperatureMethod>("temperatureMethod"),
            timeFormat = preferences?.enumOrNull<TimeFormat>("timeFormat"),
            schedule = schedule?.let(::decodeSchedule),
        )
    }

    private fun decodeSchedule(json: JSONObject): ScheduleBackup =
        ScheduleBackup(
            enabled = json.booleanOrNull("enabled"),
            trigger = json.enumOrNull<AutomationTrigger>("trigger"),
            locationSource = json.enumOrNull<AutomationLocationSource>("locationSource"),
            manualStartTime = json.timeOrNull("manualStartMinutes"),
            manualEndTime = json.timeOrNull("manualEndMinutes"),
            latitude = json.nullableDoubleField("latitude", LATITUDE_MIN..LATITUDE_MAX),
            longitude = json.nullableDoubleField("longitude", LONGITUDE_MIN..LONGITUDE_MAX),
            nightLightTemperatureKelvin = json.kelvinOrNull("temperatureKelvin"),
            boostEnabled = json.booleanOrNull("boostEnabled"),
            boostTime = json.timeOrNull("boostMinutes"),
            boostKelvin =
                if (!json.has("boostKelvin")) {
                    null
                } else if (json.isNull("boostKelvin")) {
                    Field(null)
                } else {
                    Field(json.kelvinOrNull("boostKelvin"))
                },
            phaseTransition = json.enumOrNull<PhaseTransition>("phaseTransition"),
            offEnabled = json.booleanOrNull("offEnabled"),
            offTime = json.timeOrNull("offMinutes"),
            dayOverrides = json.dayOverridesOrNull("dayOverrides"),
            extraDimDays = json.extraDimDaysOrNull("extraDimDays"),
            extraDimLevel =
                if (!json.has("extraDimLevel") || json.isNull("extraDimLevel")) {
                    null
                } else {
                    json.intStrict("extraDimLevel").coerceIn(EXTRA_DIM_LEVEL_MIN, EXTRA_DIM_LEVEL_MAX)
                },
        )

    private fun JSONObject.dayOverridesOrNull(key: String): Map<DayOfWeek, DayOverride>? {
        if (!has(key) || isNull(key)) return null
        val overridesJson =
            optJSONObject(key)
                ?: throw SettingsBackupFormatException("$key must be an object")
        return try {
            DayOverridesJson.decode(overridesJson)
        } catch (e: IllegalArgumentException) {
            throw SettingsBackupFormatException("$key: ${e.message}")
        }
    }

    private fun JSONObject.extraDimDaysOrNull(key: String): Map<DayOfWeek, ExtraDimDay>? {
        if (!has(key) || isNull(key)) return null
        val daysJson =
            optJSONObject(key)
                ?: throw SettingsBackupFormatException("$key must be an object")
        return try {
            ExtraDimDaysJson.decode(daysJson)
        } catch (e: IllegalArgumentException) {
            throw SettingsBackupFormatException("$key: ${e.message}")
        }
    }

    private inline fun <reified T : Enum<T>> JSONObject.enumOrNull(key: String): T? {
        if (!has(key) || isNull(key)) return null
        val raw = getString(key)
        return enumValues<T>().firstOrNull { it.name == raw }
            ?: throw SettingsBackupFormatException("Unknown value \"$raw\" for $key")
    }

    private fun JSONObject.booleanOrNull(key: String): Boolean? {
        if (!has(key) || isNull(key)) return null
        return optBooleanStrict(key)
    }

    private fun JSONObject.optBooleanStrict(key: String): Boolean =
        when (val value = get(key)) {
            is Boolean -> value
            else -> throw SettingsBackupFormatException("$key must be true or false")
        }

    private fun JSONObject.timeOrNull(key: String): TimeOfDay? {
        if (!has(key) || isNull(key)) return null
        val minutes = intStrict(key)
        if (minutes !in 0 until MINUTES_PER_DAY) {
            throw SettingsBackupFormatException("$key must be between 0 and ${MINUTES_PER_DAY - 1}")
        }
        return TimeOfDay(minutes)
    }

    private fun JSONObject.kelvinOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return intStrict(key).coerceIn(TEMPERATURE_MIN_KELVIN, TEMPERATURE_MAX_KELVIN)
    }

    private fun JSONObject.nullableDoubleField(
        key: String,
        range: ClosedFloatingPointRange<Double>,
    ): Field<Double>? {
        if (!has(key)) return null
        if (isNull(key)) return Field(null)
        val value =
            (get(key) as? Number)?.toDouble()
                ?: throw SettingsBackupFormatException("$key must be a number")
        if (value !in range) {
            throw SettingsBackupFormatException("$key is out of range")
        }
        return Field(value)
    }

    private fun JSONObject.intStrict(key: String): Int =
        (get(key) as? Number)?.toInt()
            ?: throw SettingsBackupFormatException("$key must be a number")
}
