package com.atelier.wardrobe.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Copies a picked photo into [dir] on the IO dispatcher. Returns null when the source
 * stream is null, empty or unreadable so the caller can show an inline error instead of
 * crashing. [openInput] is invoked once and its stream is always closed.
 */
suspend fun copyPickedPhoto(
    dir: File,
    fileName: String,
    openInput: () -> InputStream?
): File? = withContext(Dispatchers.IO) {
    try {
        val stream = openInput() ?: return@withContext null
        stream.use { ins ->
            dir.mkdirs()
            val dest = File(dir, fileName)
            dest.outputStream().use { out -> ins.copyTo(out) }
            if (dest.length() == 0L) {
                dest.delete()
                null
            } else {
                dest
            }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
