package io.github.paulsnuff.betternightlight.data

import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.paulsnuff.betternightlight.domain.DispatcherProvider
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MAX
import io.github.paulsnuff.betternightlight.domain.model.EXTRA_DIM_LEVEL_MIN
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fork: switches Android's Extra Dim ("reduce bright colors") through Settings.Secure,
 * which needs the same WRITE_SECURE_SETTINGS grant as Night Light.
 */
@Singleton
class ExtraDimController
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val permissionGate: PermissionGate,
        private val dispatchers: DispatcherProvider,
    ) {
        private val appContext = context.applicationContext

        /** Writes the level first when turning on, so Extra Dim never flashes at the old level. */
        suspend fun apply(
            active: Boolean,
            level: Int,
        ): Boolean {
            if (!permissionGate.ensurePermission()) return false
            return withContext(dispatchers.io) {
                runCatching {
                    val resolver = appContext.contentResolver
                    val levelWritten =
                        !active ||
                            Settings.Secure.putInt(
                                resolver,
                                KEY_LEVEL,
                                level.coerceIn(EXTRA_DIM_LEVEL_MIN, EXTRA_DIM_LEVEL_MAX),
                            )
                    levelWritten && Settings.Secure.putInt(resolver, KEY_ACTIVATED, if (active) 1 else 0)
                }.getOrDefault(false)
            }
        }

        private companion object {
            const val KEY_ACTIVATED = "reduce_bright_colors_activated"
            const val KEY_LEVEL = "reduce_bright_colors_level"
        }
    }

/**
 * The device's Extra Dim strength range in percent (how much dimmer the screen gets at
 * level 0 and level 100), from the framework's config; null when the device doesn't expose it.
 */
fun extraDimStrengthRange(): IntRange? {
    val resources = Resources.getSystem()

    fun integerOrNull(name: String): Int? {
        val id = resources.getIdentifier(name, "integer", "android")
        return if (id == 0) null else runCatching { resources.getInteger(id) }.getOrNull()
    }
    val min = integerOrNull("config_reduceBrightColorsStrengthMin") ?: return null
    val max = integerOrNull("config_reduceBrightColorsStrengthMax") ?: return null
    return if (min in 0..max && max <= 100) min..max else null
}
