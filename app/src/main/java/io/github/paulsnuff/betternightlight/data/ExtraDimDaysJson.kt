package io.github.paulsnuff.betternightlight.data

import io.github.paulsnuff.betternightlight.domain.MINUTES_PER_DAY
import io.github.paulsnuff.betternightlight.domain.model.ExtraDimDay
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import org.json.JSONObject
import java.time.DayOfWeek

/**
 * Fork: JSON form of the Extra Dim weekdays, shared by the stored preference and the backup file:
 * `{"FRIDAY": {"onEnabled": true, "onMinutes": 1380, "offEnabled": false, "offMinutes": 360}}`.
 * A missing day or field uses the [ExtraDimDay] default.
 */
internal object ExtraDimDaysJson {
    private const val KEY_ON_ENABLED = "onEnabled"
    private const val KEY_ON = "onMinutes"
    private const val KEY_OFF_ENABLED = "offEnabled"
    private const val KEY_OFF = "offMinutes"

    fun encode(days: Map<DayOfWeek, ExtraDimDay>): JSONObject {
        val json = JSONObject()
        days.toSortedMap().forEach { (day, config) ->
            json.put(
                day.name,
                JSONObject()
                    .put(KEY_ON_ENABLED, config.onEnabled)
                    .put(KEY_ON, config.onTime.minutes)
                    .put(KEY_OFF_ENABLED, config.offEnabled)
                    .put(KEY_OFF, config.offTime.minutes),
            )
        }
        return json
    }

    /** Throws [IllegalArgumentException] on an unknown day or a bad value. */
    fun decode(json: JSONObject): Map<DayOfWeek, ExtraDimDay> =
        json.keys().asSequence().associate { key ->
            val day =
                DayOfWeek.entries.firstOrNull { it.name == key }
                    ?: throw IllegalArgumentException("Unknown weekday \"$key\"")
            val dayJson =
                json.optJSONObject(key)
                    ?: throw IllegalArgumentException("$key must be an object")
            day to decodeDay(key, dayJson)
        }

    private fun decodeDay(
        day: String,
        json: JSONObject,
    ): ExtraDimDay {
        val defaults = ExtraDimDay()
        return ExtraDimDay(
            onEnabled = json.booleanOrNull(KEY_ON_ENABLED, day) ?: defaults.onEnabled,
            onTime = json.timeOrNull(KEY_ON, day) ?: defaults.onTime,
            offEnabled = json.booleanOrNull(KEY_OFF_ENABLED, day) ?: defaults.offEnabled,
            offTime = json.timeOrNull(KEY_OFF, day) ?: defaults.offTime,
        )
    }

    private fun JSONObject.booleanOrNull(
        key: String,
        day: String,
    ): Boolean? {
        if (!has(key) || isNull(key)) return null
        return get(key) as? Boolean
            ?: throw IllegalArgumentException("$day.$key must be true or false")
    }

    private fun JSONObject.timeOrNull(
        key: String,
        day: String,
    ): TimeOfDay? {
        if (!has(key) || isNull(key)) return null
        val minutes =
            (get(key) as? Number)?.toInt()
                ?: throw IllegalArgumentException("$day.$key must be a number")
        require(minutes in 0 until MINUTES_PER_DAY) {
            "$day.$key must be between 0 and ${MINUTES_PER_DAY - 1}"
        }
        return TimeOfDay(minutes)
    }
}
