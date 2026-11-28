package io.github.paulsnuff.betternightlight.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.paulsnuff.betternightlight.domain.DispatcherProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads and writes settings backup files chosen through the system file picker.
 * Only persists data; side effects (locale, Shizuku, re-applying Night Light)
 * stay with the caller.
 */
@Singleton
class SettingsBackupManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val userPreferencesRepository: UserPreferencesRepository,
        private val dispatchers: DispatcherProvider,
        private val clock: Clock,
    ) {
        suspend fun exportTo(uri: Uri) {
            val json =
                SettingsBackupCodec.encode(
                    preferences = userPreferencesRepository.userPreferencesFlow.first(),
                    schedule = userPreferencesRepository.automationScheduleFlow.first(),
                    exportedAt = Instant.now(clock),
                )
            withContext(dispatchers.io) {
                val stream =
                    context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Can't open the file for writing")
                stream.bufferedWriter().use { it.write(json) }
            }
        }

        /**
         * Validates the whole file first, then overwrites every setting it contains.
         * Settings missing from the file are left unchanged. Returns what was applied.
         */
        suspend fun importFrom(uri: Uri): SettingsBackup {
            val text =
                withContext(dispatchers.io) {
                    val stream =
                        context.contentResolver.openInputStream(uri)
                            ?: throw IOException("Can't open the file for reading")
                    stream.bufferedReader().use { it.readText() }
                }
            val backup = SettingsBackupCodec.decode(text)

            backup.themeMode?.let { userPreferencesRepository.updateThemeMode(it) }
            backup.dynamicColor?.let { userPreferencesRepository.updateDynamicColor(it) }
            backup.language?.let { userPreferencesRepository.updateLanguage(it) }
            backup.temperatureMethod?.let { userPreferencesRepository.updateTemperatureMethod(it) }
            backup.timeFormat?.let { userPreferencesRepository.updateTimeFormat(it) }
            backup.schedule?.let { scheduleBackup ->
                val current = userPreferencesRepository.automationScheduleFlow.first()
                userPreferencesRepository.updateAutomationSchedule(scheduleBackup.applyTo(current))
            }
            return backup
        }
    }
