package io.github.paulsnuff.betternightlight.shizuku

import android.content.Context
import android.os.IBinder
import android.util.Log
import androidx.annotation.Keep
import kotlin.system.exitProcess

@Keep
class ShizukuPermissionWorker : IShizukuWorker.Stub {
    @Keep
    constructor() : super()

    @Keep
    @Suppress("unused")
    constructor(context: Context?) : super()

    override fun exec(cmd: Array<String>): Int =
        runCatching {
            val process =
                ProcessBuilder(*cmd)
                    .redirectErrorStream(true)
                    .start()
            process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
        }.getOrDefault(-1)

    /**
     * Calls the hidden IColorDisplayManager.setNightDisplayColorTemperature as the
     * shell user. Unlike a Settings.Secure write, this path is not clamped to the
     * device's config_nightDisplayColorTemperatureMin. The method is resolved by
     * name, so no build-specific binder transaction code is assumed.
     */
    override fun setNightDisplayColorTemperature(kelvin: Int): Boolean =
        runCatching {
            val binder =
                Class
                    .forName("android.os.ServiceManager")
                    .getMethod("getService", String::class.java)
                    .invoke(null, COLOR_DISPLAY_SERVICE) as IBinder
            val colorDisplayManager =
                Class
                    .forName("android.hardware.display.IColorDisplayManager\$Stub")
                    .getMethod("asInterface", IBinder::class.java)
                    .invoke(null, binder)
            colorDisplayManager.javaClass
                .getMethod("setNightDisplayColorTemperature", Int::class.javaPrimitiveType)
                .invoke(colorDisplayManager, kelvin) as Boolean
        }.onFailure { Log.w(TAG, "setNightDisplayColorTemperature($kelvin) failed (${it.javaClass.simpleName})") }
            .getOrDefault(false)

    override fun destroy() {
        exitProcess(0)
    }

    private companion object {
        const val TAG = "BnlShizukuWorker"
        const val COLOR_DISPLAY_SERVICE = "color_display"
    }
}
