package com.example.planarm

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.util.Date

/**
 * Menyimpan jejak crash terakhir ke file supaya bisa dilihat dan dibagikan dari layar Akun,
 * tanpa perlu kabel / adb. Setelah menyimpan, crash tetap diteruskan ke penangan bawaan Android.
 */
object CrashReporter {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 12_000

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val report = buildString {
                    appendLine("PlanarM ${BuildConfig.VERSION_NAME} ${BuildConfig.VERSION_CODENAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Waktu: ${Date()}")
                    appendLine(
                        "Perangkat: ${Build.MANUFACTURER} ${Build.MODEL}, " +
                            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                    )
                    appendLine("Thread: ${thread.name}")
                    appendLine()
                    append(Log.getStackTraceString(error))
                }
                File(app.filesDir, FILE_NAME).writeText(report.take(MAX_CHARS))
            } catch (_: Throwable) {
                // Gagal menyimpan laporan tidak boleh menutupi crash aslinya
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? =
        File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    fun clear(context: Context) {
        File(context.filesDir, FILE_NAME).delete()
    }
}
