package com.bangiapps.aicleaner.diagnostics

import android.content.Context
import android.util.Log

/**
 * Local-only diagnostic logging. No crash or usage data leaves the device.
 * Values are counts, sizes, kinds and error codes: never a file name or path.
 */
internal object AppDiagnostics {
    fun initialize(@Suppress("UNUSED_PARAMETER") context: Context) {
        Log.i(TAG, "Local-only diagnostics initialized.")
    }

    fun breadcrumb(
        name: String,
        data: Map<String, Any> = emptyMap(),
    ) {
        val details = data.entries
            .sortedBy { it.key }
            .joinToString(separator = ",") { (key, value) -> "$key=$value" }
        Log.d(TAG, if (details.isBlank()) name else "$name [$details]")
    }

    fun captureException(
        throwable: Throwable,
        stage: String,
        data: Map<String, Any> = emptyMap(),
    ) {
        val details = data.entries
            .sortedBy { it.key }
            .joinToString(separator = ",") { (key, value) -> "$key=$value" }
        // Audit 2.0 v64, item 7: an error code (the exception type), never its
        // message or stack trace: those can hold file names and paths.
        val code = "code=" + throwable.javaClass.simpleName
        Log.e(TAG, if (details.isBlank()) "$stage [$code]" else "$stage [$code,$details]")
    }

    private const val TAG = "AppDiagnostics"
}
