package com.royorange.foodpiration.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PhotoStore(private val context: Context) {
    private val directory = File(context.filesDir, "food_photos")

    suspend fun import(uri: Uri, previousPath: String?): String = withContext(Dispatchers.IO) {
        directory.mkdirs()
        discardPendingInternal(previousPath)
        val target = File(directory, "pending-${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use(input::copyTo) }
            ?: error("无法读取所选照片")
        target.absolutePath
    }

    suspend fun promote(path: String?, uuid: String): String? = withContext(Dispatchers.IO) {
        val source = path?.let(::File) ?: return@withContext null
        if (!isPending(source) || !source.isFile) return@withContext path
        directory.mkdirs()
        val target = File(directory, "$uuid-${System.currentTimeMillis()}.${source.extension.ifBlank { "jpg" }}")
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
        target.absolutePath
    }

    suspend fun discardPending(path: String?) = withContext(Dispatchers.IO) { discardPendingInternal(path) }

    suspend fun deleteIfReplaced(oldPath: String?, newPath: String?) = withContext(Dispatchers.IO) {
        if (oldPath != null && oldPath != newPath) File(oldPath).delete()
    }

    suspend fun delete(path: String?) = withContext(Dispatchers.IO) { path?.let(::File)?.delete() }

    suspend fun cleanupOrphans(referencedPaths: Set<String>, now: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        if (!directory.isDirectory) return@withContext 0
        val cutoff = now - ORPHAN_GRACE_MS
        directory.listFiles().orEmpty().count { file ->
            file.isFile && file.absolutePath !in referencedPaths && file.lastModified() < cutoff && file.delete()
        }
    }

    private fun discardPendingInternal(path: String?) {
        path?.let(::File)?.takeIf(::isPending)?.delete()
    }

    private fun isPending(file: File) = file.parentFile == directory && file.name.startsWith("pending-")

    companion object { const val ORPHAN_GRACE_MS = 24L * 60 * 60 * 1000 }
}
