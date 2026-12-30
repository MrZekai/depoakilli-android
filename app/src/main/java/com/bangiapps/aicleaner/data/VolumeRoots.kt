package com.bangiapps.aicleaner.data

import java.io.File

/**
 * Which storage volume a path belongs to, from a list read once per scan.
 * StorageManager.getStorageVolume(file) is a system call per file, too slow for
 * a gallery with tens of thousands of photos.
 */
class VolumeRoots(directories: List<String>, private val fallback: String) {
    // The longest matching root wins (a volume mounted below another one).
    private val roots = directories.map { it.trimEnd('/') }.filter(String::isNotEmpty).sortedByDescending(String::length)

    fun of(file: File): String = file.absolutePath.let { path ->
        roots.firstOrNull { path == it || path.startsWith("$it/") } ?: fallback
    }
}
