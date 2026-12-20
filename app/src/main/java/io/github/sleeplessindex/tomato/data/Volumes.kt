package io.github.sleeplessindex.tomato.data

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import java.io.File

object Volumes {
    fun internalRoot(): File = Environment.getExternalStorageDirectory()

    fun discover(context: Context): List<Volume> {
        val internal = internalRoot()
        val removable = ContextCompat.getExternalFilesDirs(context, null)
            .drop(1)
            .filterNotNull()
            .map { File(it.absolutePath.substringBefore("/Android/")) }
            .filter { it.canRead() && it.path != internal.path }
            .distinctBy { it.path }
        val result = mutableListOf(volume("Internal storage", internal))
        removable.forEachIndexed { index, root ->
            val label = if (removable.size == 1) "SD card" else "SD card ${index + 1}"
            result += volume(label, root)
        }
        return result
    }

    fun bookmarks(): List<Bookmark> {
        val internal = internalRoot()
        return listOf(
            "Download" to Environment.DIRECTORY_DOWNLOADS,
            "DCIM" to Environment.DIRECTORY_DCIM,
            "Pictures" to Environment.DIRECTORY_PICTURES,
            "Documents" to Environment.DIRECTORY_DOCUMENTS,
            "Music" to Environment.DIRECTORY_MUSIC,
            "Movies" to Environment.DIRECTORY_MOVIES,
        )
            .map { (label, type) -> Bookmark(label, Environment.getExternalStoragePublicDirectory(type), internal) }
            .filter { it.directory.isDirectory } + protectedBookmarks(internal)
    }

    private fun protectedBookmarks(internal: File): List<Bookmark> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return listOf("Android/data" to "Android/data", "Android/obb" to "Android/obb")
            .map { (label, path) -> Bookmark(label, File(internal, path), internal) }
    }

    private fun volume(label: String, root: File): Volume {
        val stat = runCatching { StatFs(root.path) }.getOrNull()
        return Volume(
            label = label,
            root = root,
            totalBytes = stat?.totalBytes ?: 0L,
            freeBytes = stat?.availableBytes ?: 0L,
        )
    }
}
