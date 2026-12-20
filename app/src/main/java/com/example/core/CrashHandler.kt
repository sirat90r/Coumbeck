package com.example.core

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CrashHandler private constructor(
    private val context: Context,
    private val logger: DiagnosticLogger,
    private val defaultHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val report = buildString {
                appendLine("Time: $ts")
                appendLine("Thread: ${thread.name}")
                appendLine("Error: ${throwable.javaClass.simpleName}: ${throwable.message}")
                appendLine("--- Stack Trace ---")
                append(sw.toString())
            }
            getCrashFile(context).writeText(report)
            logger.log("CRASH", "${throwable.javaClass.simpleName}: ${throwable.message}")
        } catch (_: Throwable) {
        } finally {
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val FILE_NAME = "last_crash.txt"

        fun install(context: Context, logger: DiagnosticLogger) {
            try {
                val current = Thread.getDefaultUncaughtExceptionHandler()
                if (current !is CrashHandler) {
                    Thread.setDefaultUncaughtExceptionHandler(
                        CrashHandler(context.applicationContext, logger, current)
                    )
                }
            } catch (_: Throwable) {
            }
        }

        fun getCrashFile(context: Context): File =
            File(context.applicationContext.filesDir, FILE_NAME)

        fun readLastCrash(context: Context): String? {
            return try {
                val f = getCrashFile(context)
                if (f.exists()) f.readText().takeIf { it.isNotBlank() } else null
            } catch (_: Throwable) {
                null
            }
        }

        fun clearLastCrash(context: Context) {
            try {
                val f = getCrashFile(context)
                if (f.exists()) f.delete()
            } catch (_: Throwable) {
            }
        }
    }
}
