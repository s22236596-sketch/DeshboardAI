package com.deshboard.ai

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.ComponentCallbacks2
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.widget.Toast
import java.io.File
import java.util.Date
import kotlin.concurrent.thread

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        thread(name = "crash-report") { CrashLog.report(this) }
        StallWatch.start(this)
    }

    /** App went to the background or memory is low: picture cache can be loaded again later. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) Pics.clear()
    }
}

/** Why the app closed last time, written to Downloads/DeshboardAI/crash-*.txt. No chat text or keys are added by this. */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(ctx: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                File(ctx.filesDir, FILE).writeText("${Date()} thread=${t.name}\n" + e.stackTraceToString().take(12_000))
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun report(ctx: Context) {
        try {
            val prefs = ctx.getSharedPreferences("deshboard", Context.MODE_PRIVATE)
            val seen = prefs.getLong("crashSeen", 0L)
            var newest = seen
            val out = StringBuilder()
            if (Build.VERSION.SDK_INT >= 30) {
                val bad = setOf(
                    ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR,
                    ApplicationExitInfo.REASON_LOW_MEMORY, ApplicationExitInfo.REASON_SIGNALED,
                    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE, ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE
                )
                ctx.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 8)
                    .filter { it.timestamp > seen && it.reason in bad }
                    .forEach { x ->
                        newest = maxOf(newest, x.timestamp)
                        out.append("${Date(x.timestamp)} reason=${x.reason} status=${x.status} rssMB=${x.rss / 1024} ${x.description.orEmpty()}\n")
                        if (x.reason == ApplicationExitInfo.REASON_ANR) {
                            x.traceInputStream?.bufferedReader()?.use { out.append(it.readText().take(8_000)).append('\n') }
                        }
                    }
            }
            val stack = File(ctx.filesDir, FILE)
            if (stack.exists()) {
                out.append('\n').append(stack.readText())
                stack.delete()
            }
            val crashed = out.isNotBlank()
            val stall = File(ctx.filesDir, StallWatch.FILE)
            if (stall.exists()) {
                out.append("\n--- UI atka tha (main thread band raha) ---\n").append(stall.readText())
                stall.delete()
            }
            if (out.isBlank()) return
            prefs.edit().putLong("crashSeen", newest).apply()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, "${if (crashed) "crash" else "stall"}-${System.currentTimeMillis()}.txt")
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DeshboardAI")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(out.toString().toByteArray()) }
                android.os.Handler(ctx.mainLooper).post {
                    Toast.makeText(ctx, if (crashed) "Pichli baar app band hua tha. Report Downloads/DeshboardAI me hai." else "UI kuch der atka tha. Report Downloads/DeshboardAI me hai.", Toast.LENGTH_LONG).show()
                }
            }
        } catch (_: Throwable) {
            // A crash reporter must never crash the app.
        }
    }
}

/** Notes when the UI thread was stuck for over 3 s, with the exact code it was stuck in. It goes into the next report. */
object StallWatch {
    const val FILE = "stall.txt"
    @Volatile private var pong = 0L

    fun start(ctx: Context) {
        val main = Handler(Looper.getMainLooper())
        val mainThread = Looper.getMainLooper().thread
        val file = File(ctx.filesDir, FILE)
        thread(name = "stall-watch", isDaemon = true) {
            var lastNote = 0L
            while (true) {
                val sent = SystemClock.uptimeMillis()
                main.post { pong = sent }
                try { Thread.sleep(2500) } catch (_: InterruptedException) { return@thread }
                if (pong >= sent) continue
                // Look again: a pause of the whole process is not a stuck UI thread.
                try { Thread.sleep(500) } catch (_: InterruptedException) { return@thread }
                if (pong >= sent || sent - lastNote < 20_000) continue
                lastNote = sent
                try {
                    if (file.length() < 20_000) {
                        file.appendText("${Date()} atka\n" + mainThread.stackTrace.take(30).joinToString("\n") { "  at $it" } + "\n")
                    }
                } catch (_: Throwable) {
                }
            }
        }
    }
}
