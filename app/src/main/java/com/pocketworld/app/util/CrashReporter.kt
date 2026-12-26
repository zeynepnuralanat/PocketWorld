package com.pocketworld.app.util

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.content.getSystemService
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pocketworld.app.BuildConfig
import com.pocketworld.app.R
import java.io.File
import java.util.Date

/** Only for debug builds: saves the reason of a crash and shows it on the next launch. */
object CrashReporter {

    private const val CRASH_FILE = "last_crash.txt"
    private const val PREFS = "crash_reporter"
    private const val KEY_SEEN = "seen_exit_timestamp"

    private val REPORTED_REASONS = setOf(
        ApplicationExitInfo.REASON_CRASH,
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_ANR,
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
        17 // REASON_MEMORY_LIMITER (Android 17 QPR2+)
    )

    fun install(app: Application) {
        if (!BuildConfig.DEBUG) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(app.filesDir, CRASH_FILE).writeText(
                    "${Date()}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                        "Thread: ${thread.name}\n\n${Log.getStackTraceString(error)}"
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun showLastProblem(activity: Activity) {
        if (!BuildConfig.DEBUG) return
        val report = StringBuilder()
        val crashFile = File(activity.filesDir, CRASH_FILE)
        if (crashFile.exists()) {
            report.append(crashFile.readText())
            crashFile.delete()
        }
        lastExitReason(activity)?.let {
            if (report.isNotEmpty()) report.append("\n\n")
            report.append(it)
        }
        if (report.isEmpty()) return

        val text = report.toString().take(6000)
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.crash_title)
            .setMessage(text)
            .setPositiveButton(R.string.crash_copy) { _, _ ->
                activity.getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText("Pocket World", text))
                Toast.makeText(activity, R.string.crash_copied, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun lastExitReason(activity: Activity): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val am = activity.getSystemService<ActivityManager>() ?: return null
        val info = runCatching { am.getHistoricalProcessExitReasons(activity.packageName, 0, 1).firstOrNull() }.getOrNull() ?: return null
        val prefs = activity.getSharedPreferences(PREFS, 0)
        if (info.timestamp <= prefs.getLong(KEY_SEEN, 0)) return null
        prefs.edit().putLong(KEY_SEEN, info.timestamp).apply()
        if (info.reason !in REPORTED_REASONS) return null
        val trace = if (info.reason == ApplicationExitInfo.REASON_ANR || info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
            runCatching { info.traceInputStream?.bufferedReader()?.use { r -> r.readText().take(2500) } }.getOrNull()
        } else null
        return buildString {
            append("Exit: reason=${info.reason}, status=${info.status}\n")
            append("Description: ${info.description}\n")
            append("Time: ${Date(info.timestamp)}\n")
            append("Memory: pss=${info.pss / 1024} MB, rss=${info.rss / 1024} MB\n")
            append("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            if (!trace.isNullOrBlank()) append("\n\n").append(trace)
        }
    }
}
