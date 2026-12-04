package com.lexicon

import android.app.Application
import android.util.Log
import com.lexicon.engine.CrashReporter
import com.lexicon.engine.OOMMonitor

class LexiconApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        runCatching {
            // Offline by default: keep diagnostics local, never upload on launch.
            CrashReporter.get(this).install()
            OOMMonitor.get(this).register()
        }

        runCatching { DailyWordReminder.restore(this) }

        @Suppress("DEPRECATION")
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: Exception) {
            "1.0.0"
        }
        Log.d(TAG, "LexiconApplication initialised — v$versionName")
    }

    companion object {
        private const val TAG = "Lexicon"
    }
}
