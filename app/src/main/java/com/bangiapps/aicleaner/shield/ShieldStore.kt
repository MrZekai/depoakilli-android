package com.bangiapps.aicleaner.shield

import android.content.Context
import java.io.File

/**
 * The shield's answers on this phone: a file's address, size and time with one
 * word ("receipt", "nothing found"). The text that was read is never written.
 */
class ShieldStore(private val file: File, private val maxEntries: Int = 20_000) {
    private var loaded: LinkedHashMap<String, ShieldAnswer>? = null
    private var dirty = false

    @Synchronized
    fun get(key: String): ShieldAnswer? = entries()[key]

    @Synchronized
    fun put(key: String, answer: ShieldAnswer) {
        val all = entries()
        // The user's own word stays, whatever a later reading says.
        if (all[key]?.verdict == ShieldVerdict.RELEASED && answer.verdict != ShieldVerdict.RELEASED) return
        all.remove(key)
        all[key] = answer
        dirty = true
    }

    @Synchronized
    fun save() {
        if (!dirty) return
        runCatching {
            val all = entries()
            val keep = all.entries.toList().takeLast(maxEntries)
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.bufferedWriter().use { out ->
                out.write("v${DocumentRules.VERSION}\n")
                keep.forEach { (key, a) -> out.write("${a.verdict.name}\t${a.kind?.name.orEmpty()}\t$key\n") }
            }
            if (temp.renameTo(file)) dirty = false
        }
    }

    @Synchronized
    fun clear() {
        loaded = LinkedHashMap()
        dirty = false
        file.delete()
    }

    private fun entries(): LinkedHashMap<String, ShieldAnswer> = loaded ?: read().also { loaded = it }

    private fun read(): LinkedHashMap<String, ShieldAnswer> {
        val result = LinkedHashMap<String, ShieldAnswer>()
        runCatching {
            if (!file.isFile) return result
            file.useLines { lines ->
                val iterator = lines.iterator()
                // After a rule change only the user's own releases stay valid.
                val sameRules = iterator.hasNext() && iterator.next() == "v${DocumentRules.VERSION}"
                iterator.forEach { line ->
                    val parts = line.split('\t', limit = 3)
                    if (parts.size < 3) return@forEach
                    val verdict = ShieldVerdict.entries.firstOrNull { it.name == parts[0] } ?: return@forEach
                    if (!sameRules && verdict != ShieldVerdict.RELEASED) return@forEach
                    result[parts[2]] = ShieldAnswer(verdict, DocumentKind.entries.firstOrNull { it.name == parts[1] })
                }
            }
        }
        return result
    }

    companion object {
        fun create(context: Context) = ShieldStore(File(context.applicationContext.noBackupFilesDir, "document_shield.txt"))
    }
}
