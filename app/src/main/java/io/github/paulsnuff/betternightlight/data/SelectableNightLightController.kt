package io.github.paulsnuff.betternightlight.data

import android.util.Log
import io.github.paulsnuff.betternightlight.domain.NightLightController
import io.github.paulsnuff.betternightlight.domain.TEMPERATURE_MAX_KELVIN
import io.github.paulsnuff.betternightlight.domain.TEMPERATURE_MIN_KELVIN
import io.github.paulsnuff.betternightlight.shizuku.ShizukuColorWorkerConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes color temperature writes to the method the user picked in Settings.
 *
 * - STANDARD: the upstream Settings.Secure write, unchanged.
 * - DEEP: the direct system call through Shizuku. If Shizuku isn't usable, falls
 *   back to the Standard write, raises [deepUnavailable], and retries Deep on the
 *   next call (the automation service ticks every 60 s).
 *
 * On/off and auto mode always use the Standard write; only temperature is clamped.
 */
@Singleton
class SelectableNightLightController
    @Inject
    constructor(
        private val standardController: SettingsSecureNightLightController,
        private val colorWorker: ShizukuColorWorkerConnection,
        private val userPreferencesRepository: UserPreferencesRepository,
    ) : NightLightController {
        private val _deepUnavailable = MutableStateFlow(false)
        val deepUnavailable: StateFlow<Boolean> = _deepUnavailable.asStateFlow()

        override suspend fun setActivated(activated: Boolean): Boolean = standardController.setActivated(activated)

        override suspend fun setAutoMode(mode: Int): Boolean = standardController.setAutoMode(mode)

        override suspend fun setColorTemperature(kelvin: Int): Boolean {
            val method = userPreferencesRepository.userPreferencesFlow.first().temperatureMethod
            if (method == TemperatureMethod.STANDARD) {
                _deepUnavailable.value = false
                return standardController.setColorTemperature(kelvin)
            }

            val clamped = kelvin.coerceIn(TEMPERATURE_MIN_KELVIN, TEMPERATURE_MAX_KELVIN)
            if (colorWorker.setTemperature(clamped)) {
                _deepUnavailable.value = false
                return true
            }

            Log.w(TAG, "Deep method unavailable; falling back to the standard write for $clamped K")
            _deepUnavailable.value = true
            return standardController.setColorTemperature(kelvin)
        }

        private companion object {
            const val TAG = "BnlSelectableController"
        }
    }
