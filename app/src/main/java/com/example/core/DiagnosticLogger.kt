package com.example.core

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class DiagnosticLogger(context: Context) {
    private val logFile = File(context.applicationContext.filesDir, "comeback_logs.txt")
    private val executor = Executors.newSingleThreadExecutor()
    private val lock = Any()
    private val maxLines = 200

    fun log(tag: String, message: String) {
        val timestamp = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
        val line = "[$timestamp][$tag] $message"
        executor.execute {
            try {
                synchronized(lock) {
                    val existing = if (logFile.exists()) logFile.readLines() else emptyList()
                    val updated = (existing + line).takeLast(maxLines)
                    logFile.writeText(updated.joinToString("\n"))
                }
            } catch (_: Throwable) {
                // Never crash on logging
            }
        }
    }

    fun readLines(): List<String> {
        return try {
            synchronized(lock) {
                if (logFile.exists()) logFile.readLines().takeLast(maxLines) else emptyList()
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun getLogFile(): File = logFile

    fun clear() {
        executor.execute {
            try {
                synchronized(lock) {
                    if (logFile.exists()) logFile.writeText("")
                }
            } catch (_: Throwable) {
            }
        }
    }
}
