package com.example.youtubeauto

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.annotation.Keep
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import kotlin.system.exitProcess

@Keep
class ShizukuShellService : IUserService.Stub {

    @Suppress("unused")
    constructor()

    @Suppress("unused")
    constructor(@Suppress("UNUSED_PARAMETER") context: Context)

    override fun installApkFromFd(
        apkFd: ParcelFileDescriptor?,
        sizeBytes: Long,
        installerPackage: String?
    ): String {
        val fd = apkFd ?: return "ERR:Missing APK descriptor"
        val installer = installerPackage?.trim().orEmpty()
        if (sizeBytes <= 0L || !installer.matches(Regex("[a-zA-Z0-9_.]+"))) {
            runCatching { fd.close() }
            return "ERR:Invalid install arguments"
        }

        var process: Process? = null
        var fdClosed = false
        return try {
            val started = ProcessBuilder(
                "pm", "install", "-r", "-i", installer, "-S", sizeBytes.toString()
            ).redirectErrorStream(true).start()
            process = started

            val outputBuffer = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    started.inputStream.bufferedReader().use { reader ->
                        outputBuffer.append(reader.readText())
                    }
                }
            }.apply { start() }

            val writeError = try {
                fdClosed = true
                ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
                    BufferedOutputStream(started.outputStream, 64 * 1024).use { output ->
                        BufferedInputStream(input, 64 * 1024).copyTo(output, 64 * 1024)
                        output.flush()
                    }
                }
                null
            } catch (e: Exception) {
                runCatching { started.outputStream.close() }
                e
            }

            readerThread.join(10_000L)
            val exitCode = started.waitFor()
            val output = outputBuffer.toString().trim()
            if (exitCode == 0) {
                "OK"
            } else {
                val reason = output.ifBlank { writeError?.message ?: "unknown failure" }
                "ERR:pm exited ($exitCode): $reason"
            }
        } catch (e: Exception) {
            process?.destroy()
            "ERR:${e.message ?: "Shizuku install error"}"
        } finally {
            if (!fdClosed) {
                runCatching { fd.close() }
            }
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
