package com.example.showroom.crash

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Global uncaught exception handler that persists the last crash report (including app version,
 * timestamp, device info, and full stack trace) and launches [CrashLogActivity] so the user can
 * copy or send the log directly to tecwagnerti@gmail.com.
 */
object CrashReporter {
    const val SUPPORT_EMAIL = "tecwagnerti@gmail.com"
    const val EXTRA_REPORT = "extra_crash_report"
    const val EXTRA_VERSION = "extra_app_version"

    private const val PREFS = "apex_garage_crash_log"
    private const val KEY_LAST_REPORT = "last_crash_report"
    private const val KEY_LAST_VERSION = "last_crash_version"

    @Volatile
    private var installed = false

    fun getAppVersionLabel(context: Context): String {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "v${info.versionName ?: "1.0"} ($code)"
        } catch (_: Throwable) {
            "v1.0"
        }
    }

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val version = getAppVersionLabel(appCtx)
                val report = buildReport(version, thread, throwable)
                saveReport(appCtx, report, version)
                val intent = Intent(appCtx, CrashLogActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    putExtra(EXTRA_REPORT, report)
                    putExtra(EXTRA_VERSION, version)
                }
                appCtx.startActivity(intent)
                Thread.sleep(220L)
            } catch (_: Throwable) {
                previousHandler?.uncaughtException(thread, throwable)
            } finally {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    fun consumePendingReport(context: Context): Pair<String, String>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val report = prefs.getString(KEY_LAST_REPORT, null) ?: return null
        val version = prefs.getString(KEY_LAST_VERSION, getAppVersionLabel(context)) ?: getAppVersionLabel(context)
        return report to version
    }

    fun clearPendingReport(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_REPORT)
            .remove(KEY_LAST_VERSION)
            .apply()
    }

    private fun saveReport(context: Context, report: String, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_REPORT, report)
            .putString(KEY_LAST_VERSION, version)
            .commit()
    }

    private fun buildReport(version: String, thread: Thread, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("=== COMBAT ROAD 2 - SUPER CRASH LOG ===")
            appendLine("Versão: $version")
            appendLine("Data/Hora: $stamp")
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("=============================")
            appendLine()
            append(sw.toString())
        }
    }
}
