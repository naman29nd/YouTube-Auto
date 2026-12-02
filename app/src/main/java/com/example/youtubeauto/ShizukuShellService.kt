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

        return try {
            val process = ProcessBuilder(
                "pm", "install", "-r", "-i", installer, "-S", sizeBytes.toString()
            ).redirectErrorStream(true).start()

            ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
                BufferedOutputStream(process.outputStream, 64 * 1024).use { output ->
                    BufferedInputStream(input, 64 * 1024).copyTo(output, 64 * 1024)
                    output.flush()
                }
            }

            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            val exitCode = process.waitFor()
            if (exitCode == 0 || output.contains("Success", ignoreCase = true)) {
                "OK"
            } else {
                "ERR:pm exited ($exitCode): ${output.ifBlank { "unknown failure" }}"
            }
        } catch (e: Exception) {
            "ERR:${e.message ?: "Shizuku install error"}"
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
