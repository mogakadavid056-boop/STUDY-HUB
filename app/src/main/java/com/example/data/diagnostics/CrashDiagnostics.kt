package com.example.data.diagnostics

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticEvent(
    val timestampMs: Long,
    val category: String,
    val severity: String,
    val message: String
)

/**
 * Lightweight, privacy-safe diagnostics buffer for tracking database recovery,
 * AI routing/API errors, document import failures, and media playback issues.
 * Masks any API keys or bearer tokens automatically.
 */
object CrashDiagnostics {
    private const val TAG = "TheophiluxDiag"
    private const val MAX_EVENTS = 100

    private val lock = Any()
    private val events = ArrayDeque<DiagnosticEvent>(MAX_EVENTS)

    fun record(category: String, message: String, severity: String = "INFO", throwable: Throwable? = null) {
        val raw = if (throwable != null) {
            val errDetail = throwable.localizedMessage ?: throwable::class.java.simpleName
            "$message ($errDetail)"
        } else {
            message
        }
        val clean = sanitize(raw)
        synchronized(lock) {
            if (events.size >= MAX_EVENTS) {
                events.removeFirst()
            }
            events.addLast(
                DiagnosticEvent(
                    timestampMs = System.currentTimeMillis(),
                    category = category,
                    severity = severity,
                    message = clean
                )
            )
        }
        try {
            when (severity) {
                "ERROR" -> Log.e(TAG, "[$category] $clean", throwable)
                "WARN" -> Log.w(TAG, "[$category] $clean")
                else -> Log.i(TAG, "[$category] $clean")
            }
        } catch (_: Throwable) {
            // Unit tests without Android Log stubs
        }
    }

    fun recentEvents(limit: Int = 25): List<DiagnosticEvent> = synchronized(lock) {
        events.toList().takeLast(limit).reversed()
    }

    fun formatSummaryReport(limit: Int = 15): String {
        val items = recentEvents(limit)
        if (items.isEmpty()) return "No warnings or errors recorded in this session."
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return items.joinToString("\n") { ev ->
            "${fmt.format(Date(ev.timestampMs))} [${ev.severity}/${ev.category}] ${ev.message}"
        }
    }

    fun clear() = synchronized(lock) {
        events.clear()
    }

    /**
     * Creates a timestamped local backup of a SQLite database file if it exists and looks non-empty,
     * ensuring student study records are preserved before any manual recovery attempt.
     */
    fun backupDatabaseFile(context: Context, dbName: String): File? {
        return try {
            val dbFile = context.getDatabasePath(dbName)
            if (!dbFile.exists() || dbFile.length() == 0L) return null
            val backupDir = File(context.filesDir, "db_backups").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val backupFile = File(backupDir, "${dbName}_$stamp.bak")
            dbFile.copyTo(backupFile, overwrite = true)
            // Prune older backups, keeping latest 3
            backupDir.listFiles()
                ?.filter { it.name.startsWith("${dbName}_") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(3)
                ?.forEach { it.delete() }
            record("DATABASE", "Created safe database backup: ${backupFile.name}")
            backupFile
        } catch (t: Throwable) {
            record("DATABASE", "Failed to back up database $dbName", severity = "WARN", throwable = t)
            null
        }
    }

    internal fun sanitize(input: String): String {
        return input
            .replace(Regex("sk-or-[A-Za-z0-9_-]{8,}"), "sk-or-***")
            .replace(Regex("AIza[A-Za-z0-9_-]{8,}"), "AIza***")
            .replace(Regex("Bearer\\s+[A-Za-z0-9._-]+", RegexOption.IGNORE_CASE), "Bearer ***")
            .take(500)
    }
}
