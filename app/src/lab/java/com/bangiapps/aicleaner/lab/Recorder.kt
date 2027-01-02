package com.bangiapps.aicleaner.lab

import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogWindowProvider
import com.bangiapps.aicleaner.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.WeakHashMap

/** Numbers the floating button and the panel show; written on the main thread. */
internal class LabLive {
    var fps by mutableStateOf<Int?>(null)
    var taps by mutableIntStateOf(0)
    var problems by mutableIntStateOf(0)
    var panelOpen by mutableStateOf(false)
}

internal class SlowFrame(val at: String, val screen: String, val millis: Float, val parts: String, val after: String)

/** One tap and what came of it. */
internal class Tap(val target: Target, val x: Int, val y: Int, val upNanos: Long, val screen: String, val long: Boolean) {
    @Volatile
    var answeredMillis: Int? = null
}

internal class Recorder(private val app: Application) {
    val live = LabLive()
    val folder = File(app.filesDir, "lab").apply { mkdirs() }
    private val log = File(folder, "akis.txt")
    private val older = File(folder, "akis-eski.txt")
    private val main = Handler(Looper.getMainLooper())
    private val thread = HandlerThread("test-lab", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
    private val work = Handler(thread.looper)
    private val startedAt = SystemClock.elapsedRealtime()

    @Volatile
    var screen = "acilis"
        private set

    @Volatile
    private var visible = false

    @Volatile
    private var lastTap: Tap? = null

    // Everything below is touched only on the lab thread.
    private val stats = LinkedHashMap<String, FrameStats>()
    private val slow = ArrayList<SlowFrame>()
    private val answers = ArrayList<Int>()
    private val problems = ArrayList<String>()
    private val recentTaps = ArrayDeque<Pair<Long, Tap>>()
    private var deadTaps = 0
    private var freezes = 0

    // Main thread only.
    private val hooked = WeakHashMap<Window, Boolean>()
    private var activity: Activity? = null

    fun start() {
        rotate()
        write("BASLADI", "${BuildConfig.VERSION_NAME} derleme ${BuildConfig.LAB_BUILD}")
        work.post { earlierExits() }
        catchCrashes()
        app.registerActivityLifecycleCallbacks(Life())
        Watchdog().apply { isDaemon = true }.start()
        main.postDelayed(::tick, TICK_MILLIS)
    }

    // ---- what the app tells

    fun screen(name: String) {
        if (name == screen) return
        val from = screen
        screen = name
        write("EKRAN", "$from -> $name")
    }

    fun event(text: String) = write("OLAY", maskFiles(text))

    fun problem(text: String) {
        write("SORUN", text)
        work.post {
            if (problems.size < MAX_PROBLEMS) problems += "${clock()} [$screen] $text"
            val count = problems.size
            main.post { live.problems = count }
        }
    }

    // ---- taps

    fun tapped(tap: Tap) {
        main.post { live.taps++ }
        lastTap = tap
        val started = SystemClock.uptimeMillis()
        work.post {
            recentTaps.addLast(started to tap)
            while (recentTaps.isNotEmpty() && started - recentTaps.first().first > RAGE_MILLIS) recentTaps.removeFirst()
            val near = recentTaps.count { (_, other) -> kotlin.math.abs(other.x - tap.x) < NEAR_PX && kotlin.math.abs(other.y - tap.y) < NEAR_PX }
            if (near == 3) problem("UST USTE DOKUNUS: 3 kez ${tap.target.describe()} (${tap.x},${tap.y})")
        }
        work.postDelayed({
            val answer = tap.answeredMillis
            val went = if (screen != tap.screen) " -> $screen" else ""
            val how = if (tap.long) "UZUN BASTI" else "DOKUNDU"
            write(how, "${tap.target.describe()} (${tap.x},${tap.y}) tepki ${answer?.let { "$it ms" } ?: "yok"}$went", tap.screen)
            if (answer != null && tap.target.kind != Target.Kind.NOTHING) {
                answers += answer
                if (answer > SLOW_ANSWER_MILLIS) problem("GEC TEPKI: ${tap.target.describe()} $answer ms")
            }
            if (tap.target.kind == Target.Kind.NOTHING) {
                deadTaps++
                write("BOS", "dokunulan yerde dugme yok: ${tap.target.describe()} (${tap.x},${tap.y})", tap.screen)
            }
        }, ANSWER_WAIT_MILLIS)
    }

    fun swiped(text: String) = write("KAYDIRDI", text)

    // ---- frames

    private val frames = Window.OnFrameMetricsAvailableListener { _, raw, _ ->
        if (raw.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
        val vsync = raw.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        val total = raw.getMetric(FrameMetrics.TOTAL_DURATION)
        val millis = total / 1e6f
        val budget = if (Build.VERSION.SDK_INT >= 31) raw.getMetric(FrameMetrics.DEADLINE) / 1e6f else 1000f / refreshRate
        stats.getOrPut(screen) { FrameStats() }.add(vsync, millis, budget)
        lastTap?.let { tap ->
            if (tap.answeredMillis == null && vsync >= tap.upNanos) tap.answeredMillis = ((vsync + total - tap.upNanos) / 1_000_000L).toInt()
        }
        if (millis > SLOW_FRAME_MILLIS) {
            fun part(name: String, id: Int) = name + " " + Math.round(raw.getMetric(id) / 1e6f)
            val parts = listOfNotNull(
                part("bekleme", FrameMetrics.UNKNOWN_DELAY_DURATION),
                part("girdi", FrameMetrics.INPUT_HANDLING_DURATION),
                part("hareket", FrameMetrics.ANIMATION_DURATION),
                part("yerlesim", FrameMetrics.LAYOUT_MEASURE_DURATION),
                part("cizim", FrameMetrics.DRAW_DURATION),
                part("esitleme", FrameMetrics.SYNC_DURATION),
                part("komut", FrameMetrics.COMMAND_ISSUE_DURATION),
                part("gonderme", FrameMetrics.SWAP_BUFFERS_DURATION),
                if (Build.VERSION.SDK_INT >= 31) part("ekran-karti", FrameMetrics.GPU_DURATION) else null,
            ).joinToString(", ")
            slow += SlowFrame(clock(), screen, millis, parts, lastTap?.target?.describe().orEmpty())
            if (slow.size > KEEP_SLOW * 2) keepWorst()
        }
    }

    private fun keepWorst() {
        val worst = slow.sortedByDescending { it.millis }.take(KEEP_SLOW)
        slow.clear()
        slow += worst
    }

    @Volatile
    private var refreshRate = 60f

    // ---- windows: the page itself and every dialog over it

    private fun hook(window: Window, inDialog: Boolean) {
        if (hooked.put(window, true) != null) return
        window.callback = TouchWatch(window, this)
        window.addOnFrameMetricsAvailableListener(frames, work)
        val host = activity as? ComponentActivity ?: return
        val decor = window.decorView
        // A small dialog would grow to fit the button; only full pages get it.
        val metrics = host.resources.displayMetrics
        if (!inDialog || (decor.width >= metrics.widthPixels * .9f && decor.height >= metrics.heightPixels * .8f)) addLabButton(window, host, this)
    }

    private fun tick() {
        main.postDelayed(::tick, TICK_MILLIS)
        if (!visible || live.panelOpen) return
        for (view in WindowInspector.getGlobalWindowViews()) dialogWindow(view)?.let { hook(it, inDialog = true) }
        work.post {
            val now = stats[screen]?.fps()
            main.post { if (live.fps != now) live.fps = now }
        }
        if (++ticks % MEMORY_EVERY == 0) work.post { write("BELLEK", memory()) }
    }

    private var ticks = 0

    private fun dialogWindow(view: View): Window? {
        if (view is DialogWindowProvider) return view.window
        if (view is ViewGroup) for (index in 0 until view.childCount.coerceAtMost(4)) dialogWindow(view.getChildAt(index))?.let { return it }
        return null
    }

    private inner class Life : Application.ActivityLifecycleCallbacks {
        private val own = "com.bangiapps.aicleaner.MainActivity"

        override fun onActivityPostCreated(a: Activity, state: Bundle?) {
            if (a.javaClass.name != own) return
            activity = a
            refreshRate = a.display?.refreshRate ?: 60f
            write("CIHAZ", device(a))
            hook(a.window, inDialog = false)
        }

        override fun onActivityResumed(a: Activity) {
            if (a.javaClass.name == own) {
                visible = true
                write("ONDE", "")
            } else {
                // Ads are only noted, never touched.
                write("BASKA SAYFA", a.javaClass.simpleName + " acildi")
            }
        }

        override fun onActivityPaused(a: Activity) {
            if (a.javaClass.name != own) {
                write("BASKA SAYFA", a.javaClass.simpleName + " kapandi")
                return
            }
            visible = false
            write("ARKADA", "")
            work.post { stats.forEach { (name, s) -> append(line("OZET", row(name, s), name)) } }
        }

        override fun onActivityDestroyed(a: Activity) {
            if (activity === a) activity = null
        }

        override fun onActivityCreated(a: Activity, state: Bundle?) = Unit
        override fun onActivityStarted(a: Activity) = Unit
        override fun onActivityStopped(a: Activity) = Unit
        override fun onActivitySaveInstanceState(a: Activity, out: Bundle) = Unit
    }

    // ---- freezes, crashes, earlier ends

    /** Notes what the main thread was doing while it did not answer. */
    private inner class Watchdog : Thread("test-lab-nobetci") {
        override fun run() {
            while (true) {
                sleep(WATCH_MILLIS)
                if (!visible) continue
                val asked = SystemClock.uptimeMillis()
                val answered = java.util.concurrent.CountDownLatch(1)
                main.post { answered.countDown() }
                if (answered.await(FREEZE_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS)) continue
                val stack = Looper.getMainLooper().thread.stackTrace.take(18).joinToString("\n") { "      $it" }
                answered.await()
                val took = SystemClock.uptimeMillis() - asked
                if (!visible) continue
                work.post { freezes++ }
                problem("DONMA $took ms, o sirada:\n$stack")
            }
        }
    }

    private fun catchCrashes() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { where, error ->
            runCatching { log.appendText(line("COKME", "${where.name}\n" + error.stackTraceToString().take(8_000))) }
            before?.uncaughtException(where, error)
        }
    }

    /** How the app ended the last times: crash, no answer (ANR), no memory. */
    private fun earlierExits() {
        val store = app.getSharedPreferences("test_lab", Context.MODE_PRIVATE)
        val seen = store.getLong("exit", 0L)
        val exits = app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 10).filter { it.timestamp > seen }
        exits.sortedBy { it.timestamp }.forEach { exit ->
            val bad = exit.reason in setOf(ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_LOW_MEMORY)
            val name = when (exit.reason) {
                ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "COKTU"
                ApplicationExitInfo.REASON_ANR -> "CEVAP VERMEDI (ANR)"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "BELLEK YETMEDI"
                else -> "kapandi, neden ${exit.reason}"
            }
            val trace = if (exit.reason == ApplicationExitInfo.REASON_ANR) {
                runCatching { exit.traceInputStream?.bufferedReader()?.useLines { lines -> lines.dropWhile { !it.startsWith("\"main\"") }.take(40).joinToString("\n") } }.getOrNull().orEmpty()
            } else {
                ""
            }
            val text = "ONCEKI ACILIS: $name, ${stamp(exit.timestamp)} ${exit.description.orEmpty()}\n$trace".trim()
            if (bad) problem(text) else append(line("ONCEKI", text))
        }
        exits.maxOfOrNull { it.timestamp }?.let { store.edit().putLong("exit", it).apply() }
    }

    // ---- marks

    private var shot: Bitmap? = null

    /** Keeps a picture of the page before the panel covers it. */
    fun openPanel(window: Window) {
        val view = window.decorView
        if (view.width <= 0 || view.height <= 0) {
            live.panelOpen = true
            return
        }
        val half = Bitmap.createBitmap(view.width / 2, view.height / 2, Bitmap.Config.ARGB_8888)
        PixelCopy.request(window, half, { done ->
            shot = half.takeIf { done == PixelCopy.SUCCESS }
            live.panelOpen = true
        }, main)
    }

    fun mark(note: String) {
        val picture = shot
        val name = "isaret-" + SimpleDateFormat("HHmmss", Locale.ROOT).format(Date()) + ".jpg"
        problem("ISARETLEDIN: ${note.ifBlank { "(not yok)" }} [resim: ${if (picture != null) name else "yok"}]")
        if (picture != null) {
            work.post {
                folder.listFiles { file -> file.name.startsWith("isaret-") }?.sortedBy { it.lastModified() }?.dropLast(MAX_SHOTS - 1)?.forEach { it.delete() }
                File(folder, name).outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            }
        }
    }

    // ---- report

    /** Builds the text on the lab thread and hands it over on the main thread. */
    fun report(ready: (summary: String, full: String) -> Unit) {
        work.post {
            keepWorst()
            val summary = buildString {
                appendLine("TEST LAB RAPORU, derleme ${BuildConfig.LAB_BUILD}, ${stamp(System.currentTimeMillis())}")
                appendLine(activity?.let(::device) ?: "")
                val minutes = (SystemClock.elapsedRealtime() - startedAt) / 60_000f
                appendLine("Bu acilis: %.1f dk, dokunus %d, bos dokunus %d, donma %d, sorun %d".format(Locale.ROOT, minutes, live.taps, deadTaps, freezes, problems.size))
                if (answers.isNotEmpty()) {
                    val sorted = answers.sorted()
                    appendLine("Dokunusa tepki: ortanca ${sorted[sorted.size / 2]} ms, en kotu ${sorted.last()} ms")
                }
                appendLine(memory())
                appendLine()
                appendLine("EKRANLAR")
                stats.entries.sortedByDescending { it.value.frames }.take(20).forEach { appendLine(row(it.key, it.value)) }
                appendLine()
                appendLine("SORUNLAR")
                if (problems.isEmpty()) appendLine("yok")
                problems.forEach { appendLine(it) }
                appendLine()
                appendLine("EN YAVAS KARELER")
                slow.sortedByDescending { it.millis }.take(KEEP_SLOW).forEach {
                    appendLine("${it.at} [${it.screen}] ${Math.round(it.millis)} ms ({${it.parts}}) son dokunus: ${it.after}")
                }
            }
            val flow = (if (older.exists()) older.readText() else "") + log.readText()
            val full = summary + "\nAKIS (en yeni altta)\n" + flow
            main.post { ready(summary, full) }
        }
    }

    fun pictures(): List<File> = folder.listFiles { file -> file.name.startsWith("isaret-") }?.sortedBy { it.name }.orEmpty()

    fun clear() {
        live.taps = 0
        live.problems = 0
        live.fps = null
        work.post {
            stats.clear()
            slow.clear()
            answers.clear()
            problems.clear()
            deadTaps = 0
            freezes = 0
            older.delete()
            log.delete()
            pictures().forEach { it.delete() }
            append(line("SIFIRLANDI", ""))
        }
    }

    private fun row(name: String, s: FrameStats): String =
        "$name: kare ${s.frames}, hareket ${s.fps()?.let { "$it FPS" } ?: "-"}, geciken %${s.latePercent}, 100 ms ustu ${s.stuck}, ortanca ${s.percentile(.5f)} ms, %95 ${s.percentile(.95f)} ms, en kotu ${Math.round(s.worst)} ms"

    private fun device(a: Activity): String {
        val metrics = a.resources.displayMetrics
        val memory = ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val power = app.getSystemService(PowerManager::class.java)
        val disk = StatFs(app.filesDir.path)
        return "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), " +
            "ekran ${metrics.widthPixels}x${metrics.heightPixels} ${Math.round(a.display?.refreshRate ?: 0f)} Hz, bellek ${memory.totalMem / 1_000_000_000f} GB, " +
            "bos alan ${disk.availableBytes / 1_000_000_000L}/${disk.totalBytes / 1_000_000_000L} GB, dil ${a.resources.configuration.locales[0]}, yazi x${a.resources.configuration.fontScale}, " +
            "animasyon ${if (ValueAnimator.areAnimatorsEnabled()) "acik" else "KAPALI"}, pil tasarrufu ${if (power.isPowerSaveMode) "ACIK" else "kapali"}, isinma ${power.currentThermalStatus}"
    }

    private fun memory(): String {
        val java = Runtime.getRuntime()
        return "Bellek: uygulama ${(java.totalMemory() - java.freeMemory()) / 1_000_000} MB, sinir ${java.maxMemory() / 1_000_000} MB, yerel ${Debug.getNativeHeapAllocatedSize() / 1_000_000} MB"
    }

    // ---- file

    private fun write(kind: String, text: String, on: String = screen) {
        val ready = line(kind, text, on)
        work.post { append(ready) }
    }

    private fun line(kind: String, text: String, on: String = screen) = "${clock()} [$on] $kind $text\n"

    private fun append(text: String) {
        runCatching { log.appendText(text) }
        if (log.length() > MAX_LOG) rotate()
    }

    private fun rotate() {
        if (log.length() <= MAX_LOG) return
        older.delete()
        log.renameTo(older)
    }

    private fun clock(): String = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(Date())
    private fun stamp(at: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(at))

    private companion object {
        const val TICK_MILLIS = 700L
        const val MEMORY_EVERY = 30
        const val WATCH_MILLIS = 250L
        const val FREEZE_MILLIS = 450L
        const val ANSWER_WAIT_MILLIS = 1_200L
        const val SLOW_ANSWER_MILLIS = 250
        const val RAGE_MILLIS = 2_500L
        const val NEAR_PX = 90
        const val SLOW_FRAME_MILLIS = 50f
        const val KEEP_SLOW = 25
        const val MAX_PROBLEMS = 120
        const val MAX_SHOTS = 8
        const val MAX_LOG = 1_500_000L
    }
}
