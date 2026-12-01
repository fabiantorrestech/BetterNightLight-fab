package io.github.paulsnuff.betternightlight.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.paulsnuff.betternightlight.domain.DispatcherProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps one Shizuku user-service worker bound for the app's lifetime so the
 * Deep temperature method doesn't spawn a new process on every 60 s tick.
 * Binds lazily on first use and rebinds after the worker dies.
 */
@Singleton
class ShizukuColorWorkerConnection
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val dispatchers: DispatcherProvider,
    ) {
        private val serviceArgs =
            Shizuku
                .UserServiceArgs(
                    ComponentName(context.packageName, ShizukuPermissionWorker::class.java.name),
                ).daemon(false)
                .tag(SERVICE_TAG)
                .processNameSuffix("color")
                .version(SERVICE_VERSION)

        private val bindMutex = Mutex()

        @Volatile
        private var worker: IShizukuWorker? = null

        @Volatile
        private var pendingBind: CompletableDeferred<IShizukuWorker?>? = null

        private val connection =
            object : ServiceConnection {
                override fun onServiceConnected(
                    name: ComponentName?,
                    binder: IBinder?,
                ) {
                    val connected =
                        if (binder != null && binder.pingBinder()) IShizukuWorker.Stub.asInterface(binder) else null
                    worker = connected
                    pendingBind?.complete(connected)
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    Log.d(TAG, "Color worker disconnected")
                    worker = null
                    pendingBind?.complete(null)
                }
            }

        /** True when Shizuku is running and this app holds its permission. */
        fun isAvailable(): Boolean =
            runCatching {
                Shizuku.pingBinder() &&
                    !Shizuku.isPreV11() &&
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)

        /**
         * Shows Shizuku's permission prompt when the binder is up but permission
         * hasn't been granted yet. Returns true when permission is (now) granted.
         */
        suspend fun requestPermissionIfNeeded(): Boolean {
            val binderUp = runCatching { Shizuku.pingBinder() && !Shizuku.isPreV11() }.getOrDefault(false)
            if (!binderUp) return false
            if (isAvailable()) return true

            val result = CompletableDeferred<Boolean>()
            val listener =
                Shizuku.OnRequestPermissionResultListener { code, grantResult ->
                    if (code == PERMISSION_REQUEST_CODE) {
                        result.complete(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
            Shizuku.addRequestPermissionResultListener(listener)
            return try {
                Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
                withTimeoutOrNull(PERMISSION_TIMEOUT) { result.await() } ?: false
            } finally {
                Shizuku.removeRequestPermissionResultListener(listener)
            }
        }

        /** Applies [kelvin] through the system service. False when Deep is unavailable. */
        suspend fun setTemperature(kelvin: Int): Boolean {
            if (!isAvailable()) return false
            val boundWorker = getOrBindWorker() ?: return false
            return withContext(dispatchers.io) {
                runCatching { boundWorker.setNightDisplayColorTemperature(kelvin) }
                    .onFailure {
                        Log.w(TAG, "Color worker call failed; will rebind next time (${it.javaClass.simpleName})")
                        worker = null
                    }.getOrDefault(false)
            }
        }

        /** Releases the worker process, e.g. after switching back to Standard. */
        fun release() {
            runCatching { Shizuku.unbindUserService(serviceArgs, connection, true) }
            worker = null
        }

        private suspend fun getOrBindWorker(): IShizukuWorker? =
            bindMutex.withLock {
                worker?.takeIf { it.asBinder().pingBinder() }?.let { return@withLock it }

                val deferred = CompletableDeferred<IShizukuWorker?>()
                pendingBind = deferred
                try {
                    Shizuku.bindUserService(serviceArgs, connection)
                    withTimeoutOrNull(BIND_TIMEOUT) { deferred.await() }
                } catch (e: Throwable) {
                    Log.w(TAG, "bindUserService failed (${e.javaClass.simpleName})")
                    null
                } finally {
                    pendingBind = null
                }
            }

        private companion object {
            const val TAG = "BnlShizukuColor"
            const val SERVICE_TAG = "color_worker"

            // Bumped from the permission worker's version 1 because the AIDL gained a method.
            const val SERVICE_VERSION = 2
            const val PERMISSION_REQUEST_CODE = 7912
            val BIND_TIMEOUT = 8.seconds
            val PERMISSION_TIMEOUT = 60.seconds
        }
    }
