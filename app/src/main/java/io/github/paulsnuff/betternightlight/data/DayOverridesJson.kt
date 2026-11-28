package io.github.paulsnuff.betternightlight.data

import io.github.paulsnuff.betternightlight.domain.MINUTES_PER_DAY
import io.github.paulsnuff.betternightlight.domain.model.DayOverride
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import org.json.JSONObject
import java.time.DayOfWeek

/**
 * JSON form of the per-weekday overrides, shared by the stored preference and the backup file:
 * `{"FRIDAY": {"startMinutes": 1380, "endMinutes": 480, "offEnabled": true, "offMinutes": 120}}`.
 * Every field of a day is optional.
 */
internal object DayOverridesJson {
    private const val KEY_START = "startMinutes"
    private const val KEY_END = "endMinutes"
    private const val KEY_OFF_ENABLED = "offEnabled"
    private const val KEY_OFF = "offMinutes"

    fun encode(overrides: Map<DayOfWeek, DayOverride>): JSONObject {
        val json = JSONObject()
        overrides
            .filterValues { !it.isEmpty }
            .toSortedMap()
            .forEach { (day, override) ->
                val dayJson = JSONObject()
                val start = override.manualStartTime
                val end = override.manualEndTime
                if (start != null && end != null) {
                    dayJson.put(KEY_START, start.minutes)
                    dayJson.put(KEY_END, end.minutes)
                }
                override.offEnabled?.let { dayJson.put(KEY_OFF_ENABLED, it) }
                override.offTime?.let { dayJson.put(KEY_OFF, it.minutes) }
                json.put(day.name, dayJson)
            }
        return json
    }

    /** Throws [IllegalArgumentException] on an unknown day or a bad value. */
    fun decode(json: JSONObject): Map<DayOfWeek, DayOverride> =
        json
            .keys()
            .asSequence()
            .associate { key ->
                val day =
                    DayOfWeek.entries.firstOrNull { it.name == key }
                        ?: throw IllegalArgumentException("Unknown weekday \"$key\"")
                val dayJson =
                    json.optJSONObject(key)
                        ?: throw IllegalArgumentException("$key must be an object")
                day to decodeDay(key, dayJson)
            }.filterValues { !it.isEmpty }

    private fun decodeDay(
        day: String,
        json: JSONObject,
    ): DayOverride {
        val start = json.timeOrNull(KEY_START, day)
        val end = json.timeOrNull(KEY_END, day)
        require((start == null) == (end == null)) { "$day needs both a start and an end time" }
        val offEnabled =
            if (!json.has(KEY_OFF_ENABLED) || json.isNull(KEY_OFF_ENABLED)) {
                null
            } else {
                json.get(KEY_OFF_ENABLED) as? Boolean
                    ?: throw IllegalArgumentException("$day.$KEY_OFF_ENABLED must be true or false")
            }
        return DayOverride(
            manualStartTime = start,
            manualEndTime = end,
            offEnabled = offEnabled,
            offTime = json.timeOrNull(KEY_OFF, day),
        )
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
