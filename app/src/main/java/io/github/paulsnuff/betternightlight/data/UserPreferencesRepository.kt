package io.github.paulsnuff.betternightlight.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.paulsnuff.betternightlight.domain.DEFAULT_BOOST_TIME
import io.github.paulsnuff.betternightlight.domain.DEFAULT_MANUAL_END
import io.github.paulsnuff.betternightlight.domain.DEFAULT_MANUAL_START
import io.github.paulsnuff.betternightlight.domain.DEFAULT_OFF_TIME
import io.github.paulsnuff.betternightlight.domain.DEFAULT_SCHEDULE_TEMPERATURE_KELVIN
import io.github.paulsnuff.betternightlight.domain.MINUTES_PER_DAY
import io.github.paulsnuff.betternightlight.domain.model.AutomationLocationSource
import io.github.paulsnuff.betternightlight.domain.model.AutomationSchedule
import io.github.paulsnuff.betternightlight.domain.model.AutomationTrigger
import io.github.paulsnuff.betternightlight.domain.model.DayOverride
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MAX
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MIN
import io.github.paulsnuff.betternightlight.domain.model.ExtraDimSchedule
import io.github.paulsnuff.betternightlight.domain.model.PhaseTransition
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.IOException
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

private inline fun <reified T : Enum<T>> Preferences.readEnum(
    key: Preferences.Key<String>,
    default: T,
): T = this[key]?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

data class UserPreferences(
    val themeMode: AppThemeMode,
    val dynamicColor: Boolean,
    val language: AppLanguage,
    val temperatureMethod: TemperatureMethod,
    val timeFormat: TimeFormat,
)

interface UserPreferencesRepository {
    val userPreferencesFlow: Flow<UserPreferences>
    val automationScheduleFlow: Flow<AutomationSchedule>

    suspend fun updateThemeMode(themeMode: AppThemeMode)

    suspend fun updateDynamicColor(dynamicColor: Boolean)

    suspend fun updateLanguage(language: AppLanguage)

    suspend fun updateTemperatureMethod(method: TemperatureMethod)

    suspend fun updateTimeFormat(timeFormat: TimeFormat)

    suspend fun updateAutomationSchedule(schedule: AutomationSchedule)

    suspend fun lastLocationRefreshMillis(): Long?

    suspend fun markLocationRefreshed(epochMillis: Long)

    suspend fun isWizardCompleted(): Boolean

    suspend fun setWizardCompleted()
}

private object PreferencesKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val LANGUAGE = stringPreferencesKey("language")
    val TEMPERATURE_METHOD = stringPreferencesKey("temperature_method")
    val TIME_FORMAT = stringPreferencesKey("time_format")
    val WIZARD_COMPLETED = booleanPreferencesKey("wizard_completed")

    val AUTOMATION_ENABLED = booleanPreferencesKey("automation_enabled")
    val AUTOMATION_TRIGGER = stringPreferencesKey("automation_trigger")
    val AUTOMATION_LOCATION_SOURCE = stringPreferencesKey("automation_location_source")
    val AUTOMATION_START_MINUTES = intPreferencesKey("automation_start_minutes")
    val AUTOMATION_END_MINUTES = intPreferencesKey("automation_end_minutes")

    val AUTOMATION_LATITUDE = doublePreferencesKey("automation_latitude")
    val AUTOMATION_LONGITUDE = doublePreferencesKey("automation_longitude")
    val AUTOMATION_TEMPERATURE_KELVIN = intPreferencesKey("automation_temperature_kelvin")
    val AUTOMATION_BOOST_ENABLED = booleanPreferencesKey("automation_boost_enabled")
    val AUTOMATION_BOOST_MINUTES = intPreferencesKey("automation_boost_minutes")
    val AUTOMATION_BOOST_KELVIN = intPreferencesKey("automation_boost_kelvin")
    val AUTOMATION_PHASE_TRANSITION = stringPreferencesKey("automation_phase_transition")
    val AUTOMATION_OFF_ENABLED = booleanPreferencesKey("automation_off_enabled")
    val AUTOMATION_OFF_MINUTES = intPreferencesKey("automation_off_minutes")
    val AUTOMATION_DAY_OVERRIDES = stringPreferencesKey("automation_day_overrides")
    val EXTRA_DIM_DAYS = stringPreferencesKey("extra_dim_days")
    val EXTRA_DIM_LEVEL = intPreferencesKey("extra_dim_level")

    val LAST_LOCATION_REFRESH_MILLIS = longPreferencesKey("last_location_refresh_millis")
}

@Singleton
class UserPreferencesRepositoryImpl
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) : UserPreferencesRepository {
        private val preferencesData: Flow<Preferences> =
            dataStore.data
                .catch { exception ->
                    if (exception is IOException) {
                        emit(emptyPreferences())
                    } else {
                        throw exception
                    }
                }

        override val userPreferencesFlow: Flow<UserPreferences> =
            preferencesData
                .map { preferences ->
                    UserPreferences(
                        themeMode = preferences.readEnum(PreferencesKeys.THEME_MODE, AppThemeMode.SYSTEM),
                        dynamicColor = preferences[PreferencesKeys.DYNAMIC_COLOR] ?: false,
                        language = preferences.readEnum(PreferencesKeys.LANGUAGE, AppLanguage.AUTO),
                        temperatureMethod =
                            preferences.readEnum(PreferencesKeys.TEMPERATURE_METHOD, TemperatureMethod.STANDARD),
                        timeFormat = preferences.readEnum(PreferencesKeys.TIME_FORMAT, TimeFormat.TWENTY_FOUR_HOUR),
                    )
                }

        override suspend fun updateTemperatureMethod(method: TemperatureMethod) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.TEMPERATURE_METHOD] = method.name
            }
        }

        override suspend fun updateTimeFormat(timeFormat: TimeFormat) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.TIME_FORMAT] = timeFormat.name
            }
        }

        override suspend fun updateThemeMode(themeMode: AppThemeMode) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.THEME_MODE] = themeMode.name
            }
        }

        override suspend fun updateDynamicColor(dynamicColor: Boolean) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.DYNAMIC_COLOR] = dynamicColor
            }
        }

        override suspend fun updateLanguage(language: AppLanguage) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.LANGUAGE] = language.name
            }
        }

        override val automationScheduleFlow: Flow<AutomationSchedule> =
            preferencesData.map { preferences -> preferences.toAutomationSchedule() }

        override suspend fun updateAutomationSchedule(schedule: AutomationSchedule) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.AUTOMATION_ENABLED] = schedule.enabled
                preferences[PreferencesKeys.AUTOMATION_TRIGGER] = schedule.trigger.name
                preferences[PreferencesKeys.AUTOMATION_LOCATION_SOURCE] = schedule.locationSource.name
                preferences[PreferencesKeys.AUTOMATION_START_MINUTES] = schedule.manualStartTime.minutes
                preferences[PreferencesKeys.AUTOMATION_END_MINUTES] = schedule.manualEndTime.minutes

                if (schedule.latitude != null) {
                    preferences[PreferencesKeys.AUTOMATION_LATITUDE] = schedule.latitude
                } else {
                    preferences.remove(PreferencesKeys.AUTOMATION_LATITUDE)
                }
                if (schedule.longitude != null) {
                    preferences[PreferencesKeys.AUTOMATION_LONGITUDE] = schedule.longitude
                } else {
                    preferences.remove(PreferencesKeys.AUTOMATION_LONGITUDE)
                }

                preferences[PreferencesKeys.AUTOMATION_TEMPERATURE_KELVIN] = schedule.nightLightTemperatureKelvin
                preferences[PreferencesKeys.AUTOMATION_BOOST_ENABLED] = schedule.boostEnabled
                preferences[PreferencesKeys.AUTOMATION_BOOST_MINUTES] = schedule.boostTime.minutes

                if (schedule.boostKelvin != null) {
                    preferences[PreferencesKeys.AUTOMATION_BOOST_KELVIN] = schedule.boostKelvin
                } else {
                    preferences.remove(PreferencesKeys.AUTOMATION_BOOST_KELVIN)
                }

                preferences[PreferencesKeys.AUTOMATION_PHASE_TRANSITION] = schedule.phaseTransition.name
                preferences[PreferencesKeys.AUTOMATION_OFF_ENABLED] = schedule.offEnabled
                preferences[PreferencesKeys.AUTOMATION_OFF_MINUTES] = schedule.offTime.minutes

                val dayOverrides = schedule.dayOverrides.filterValues { !it.isEmpty }
                if (dayOverrides.isNotEmpty()) {
                    preferences[PreferencesKeys.AUTOMATION_DAY_OVERRIDES] =
                        DayOverridesJson.encode(dayOverrides).toString()
                } else {
                    preferences.remove(PreferencesKeys.AUTOMATION_DAY_OVERRIDES)
                }

                preferences[PreferencesKeys.EXTRA_DIM_DAYS] = ExtraDimDaysJson.encode(schedule.extraDim.days).toString()
                preferences[PreferencesKeys.EXTRA_DIM_LEVEL] = schedule.extraDim.level
            }
        }

        override suspend fun lastLocationRefreshMillis(): Long? =
            try {
                dataStore.data.first()[PreferencesKeys.LAST_LOCATION_REFRESH_MILLIS]
            } catch (_: IOException) {
                null
            }

        override suspend fun markLocationRefreshed(epochMillis: Long) {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.LAST_LOCATION_REFRESH_MILLIS] = epochMillis
            }
        }

        override suspend fun isWizardCompleted(): Boolean =
            try {
                dataStore.data.first()[PreferencesKeys.WIZARD_COMPLETED] ?: false
            } catch (_: IOException) {
                false
            }

        override suspend fun setWizardCompleted() {
            dataStore.edit { preferences ->
                preferences[PreferencesKeys.WIZARD_COMPLETED] = true
            }
        }
    }

private fun readTimeOfDay(
    preferences: Preferences,
    minutesKey: Preferences.Key<Int>,
    default: TimeOfDay,
): TimeOfDay {
    val minutes = preferences[minutesKey]
    return if (minutes != null && minutes in 0 until MINUTES_PER_DAY) {
        TimeOfDay(minutes)
    } else {
        default
    }
}

private fun Preferences.toAutomationSchedule(): AutomationSchedule {
    val trigger = readEnum(PreferencesKeys.AUTOMATION_TRIGGER, AutomationTrigger.MANUAL)
    val locationSource = readEnum(PreferencesKeys.AUTOMATION_LOCATION_SOURCE, AutomationLocationSource.MANUAL)
    val transition = readEnum(PreferencesKeys.AUTOMATION_PHASE_TRANSITION, PhaseTransition.GRADUAL)

    return AutomationSchedule(
        enabled = this[PreferencesKeys.AUTOMATION_ENABLED] ?: false,
        trigger = trigger,
        locationSource = locationSource,
        manualStartTime =
            readTimeOfDay(
                this,
                PreferencesKeys.AUTOMATION_START_MINUTES,
                default = DEFAULT_MANUAL_START,
            ),
        manualEndTime =
            readTimeOfDay(
                this,
                PreferencesKeys.AUTOMATION_END_MINUTES,
                default = DEFAULT_MANUAL_END,
            ),
        latitude = this[PreferencesKeys.AUTOMATION_LATITUDE],
        longitude = this[PreferencesKeys.AUTOMATION_LONGITUDE],
        nightLightTemperatureKelvin = this[PreferencesKeys.AUTOMATION_TEMPERATURE_KELVIN] ?: DEFAULT_SCHEDULE_TEMPERATURE_KELVIN,
        boostEnabled = this[PreferencesKeys.AUTOMATION_BOOST_ENABLED] ?: false,
        boostTime =
            readTimeOfDay(
                this,
                PreferencesKeys.AUTOMATION_BOOST_MINUTES,
                default = DEFAULT_BOOST_TIME,
            ),
        boostKelvin = this[PreferencesKeys.AUTOMATION_BOOST_KELVIN],
        phaseTransition = transition,
        offEnabled = this[PreferencesKeys.AUTOMATION_OFF_ENABLED] ?: false,
        offTime =
            readTimeOfDay(
                this,
                PreferencesKeys.AUTOMATION_OFF_MINUTES,
                default = DEFAULT_OFF_TIME,
            ),
        dayOverrides = readDayOverrides(this),
        extraDim = readExtraDim(this),
    )
}

private fun readExtraDim(preferences: Preferences): ExtraDimSchedule {
    val defaults = ExtraDimSchedule()
    // This app writes the value itself, so an unreadable one shouldn't happen; treat it as no days.
    val days =
        preferences[PreferencesKeys.EXTRA_DIM_DAYS]
            ?.let { raw -> runCatching { ExtraDimDaysJson.decode(JSONObject(raw)) }.getOrNull() }
            ?: defaults.days
    return ExtraDimSchedule(
        days = days,
        level =
            (preferences[PreferencesKeys.EXTRA_DIM_LEVEL] ?: defaults.level)
                .coerceIn(EXTRA_DIM_LEVEL_MIN, EXTRA_DIM_LEVEL_MAX),
    )
}

/** This app writes the value itself, so an unreadable one shouldn't happen; treat it as no overrides. */
private fun readDayOverrides(preferences: Preferences): Map<DayOfWeek, DayOverride> {
    val raw = preferences[PreferencesKeys.AUTOMATION_DAY_OVERRIDES] ?: return emptyMap()
    return runCatching { DayOverridesJson.decode(JSONObject(raw)) }.getOrDefault(emptyMap())
}
