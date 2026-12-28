package com.example.youtubeauto.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.example.youtubeauto.IUserService
import com.example.youtubeauto.ShizukuShellService
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.File
import kotlin.coroutines.resume

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

sealed interface ShizukuInstallResult {
    data object Success : ShizukuInstallResult
    data object PermissionRequired : ShizukuInstallResult
    data object NotReady : ShizukuInstallResult
    data class Error(val message: String) : ShizukuInstallResult
}

object ShizukuInstaller {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val PLAY_STORE_PACKAGE = "com.android.vending"
    const val REQUEST_CODE_SHIZUKU = 4102

    fun isInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun getStatus(context: Context): ShizukuStatus {
        if (!isInstalled(context)) return ShizukuStatus.NOT_INSTALLED
        val alive = try {
            Shizuku.pingBinder() && !Shizuku.isPreV11()
        } catch (_: Exception) {
            false
        }
        if (!alive) return ShizukuStatus.NOT_RUNNING

        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
        return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
        } catch (_: Exception) {
            // Ignored; UI re-checks status cleanly.
        }
    }

    fun registerListeners(
        onBinderChanged: () -> Unit,
        onPermissionResult: (Boolean) -> Unit
    ): Pair<Shizuku.OnBinderReceivedListener, Pair<Shizuku.OnBinderDeadListener, Shizuku.OnRequestPermissionResultListener>> {
        val received = Shizuku.OnBinderReceivedListener { onBinderChanged() }
        val dead = Shizuku.OnBinderDeadListener { onBinderChanged() }
        val permission = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                onPermissionResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        Shizuku.addBinderReceivedListenerSticky(received)
        Shizuku.addBinderDeadListener(dead)
        Shizuku.addRequestPermissionResultListener(permission)
        return received to (dead to permission)
    }

    fun unregisterListeners(
        received: Shizuku.OnBinderReceivedListener,
        dead: Shizuku.OnBinderDeadListener,
        permission: Shizuku.OnRequestPermissionResultListener
    ) {
        runCatching { Shizuku.removeBinderReceivedListener(received) }
        runCatching { Shizuku.removeBinderDeadListener(dead) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permission) }
    }

    suspend fun activateSelfWithPlayStoreSource(context: Context): ShizukuInstallResult {
        val apkPath = context.applicationInfo.sourceDir
        if (apkPath.isNullOrBlank()) {
            return ShizukuInstallResult.Error("Could not locate installed APK file on device.")
        }
        return installApkWithPlayStoreSource(context, File(apkPath))
    }

    suspend fun installApkWithPlayStoreSource(
        context: Context,
        apkFile: File
    ): ShizukuInstallResult = withContext(Dispatchers.IO) {
        when (getStatus(context)) {
            ShizukuStatus.NOT_INSTALLED, ShizukuStatus.NOT_RUNNING -> return@withContext ShizukuInstallResult.NotReady
            ShizukuStatus.PERMISSION_REQUIRED -> return@withContext ShizukuInstallResult.PermissionRequired
            ShizukuStatus.READY -> Unit
        }

        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return@withContext ShizukuInstallResult.Error("APK file not found or empty.")
        }

        val versionCode = AppUpdateManager.getInstalledVersionCode(context).toInt().coerceAtLeast(1)
        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuShellService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_installer")
            .tag("yt_auto_shizuku_installer")
            .version(versionCode)

        val pfd = try {
            ParcelFileDescriptor.open(apkFile, ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (e: Exception) {
            return@withContext ShizukuInstallResult.Error("Unable to open APK: ${e.message}")
        }

        try {
            val result = withTimeoutOrNull(45_000L) {
                runBoundInstall(args, pfd, apkFile.length())
            }
            result ?: ShizukuInstallResult.Error("Shizuku install timed out.")
        } finally {
            runCatching { pfd.close() }
        }
    }

    private suspend fun runBoundInstall(
        args: Shizuku.UserServiceArgs,
        pfd: ParcelFileDescriptor,
        sizeBytes: Long
    ): ShizukuInstallResult = suspendCancellableCoroutine { cont ->
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        val unbindOnce = java.util.concurrent.atomic.AtomicBoolean(false)
        var connectionRef: ServiceConnection? = null

        fun safeUnbind(conn: ServiceConnection?) {
            if (conn != null && unbindOnce.compareAndSet(false, true)) {
                runCatching { Shizuku.unbindUserService(args, conn, true) }
            }
        }

        fun finish(result: ShizukuInstallResult, conn: ServiceConnection?) {
            if (!finished.compareAndSet(false, true)) return
            safeUnbind(conn)
            if (cont.isActive) cont.resume(result)
        }

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (finished.get()) {
                    safeUnbind(this)
                    return
                }
                if (binder == null || !binder.isBinderAlive) {
                    finish(ShizukuInstallResult.Error("Shizuku service binder unavailable."), this)
                    return
                }
                val dupFd = try {
                    ParcelFileDescriptor.dup(pfd.fileDescriptor)
                } catch (e: Exception) {
                    finish(ShizukuInstallResult.Error(e.message ?: "Unable to duplicate APK descriptor."), this)
                    return
                }
                Thread {
                    val installResult = try {
                        try {
                            val service = IUserService.Stub.asInterface(binder)
                            val response = service.installApkFromFd(dupFd, sizeBytes, PLAY_STORE_PACKAGE)
                            if (response == "OK") {
                                ShizukuInstallResult.Success
                            } else {
                                ShizukuInstallResult.Error(
                                    response.removePrefix("ERR:").ifBlank { "Installation failed." }
                                )
                            }
                        } finally {
                            runCatching { dupFd.close() }
                        }
                    } catch (e: Exception) {
                        ShizukuInstallResult.Error(e.message ?: "Shizuku service call failed.")
                    }
                    finish(installResult, this)
                }.start()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                finish(ShizukuInstallResult.Error("Shizuku service disconnected."), this)
            }
        }
        connectionRef = connection

        cont.invokeOnCancellation {
            finished.set(true)
            safeUnbind(connection)
        }

        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) {
            finish(ShizukuInstallResult.Error(e.message ?: "Failed to bind Shizuku service."), connectionRef)
        }
    }
}
