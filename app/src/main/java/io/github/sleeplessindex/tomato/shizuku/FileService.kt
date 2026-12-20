package io.github.sleeplessindex.tomato.shizuku

import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.system.exitProcess

class FileService : IFileService.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun list(path: String): MutableList<RemoteEntry>? {
        val children = File(path).listFiles() ?: return null
        return children.mapTo(ArrayList(children.size)) { child ->
            val directory = child.isDirectory
            RemoteEntry(
                name = child.name,
                isDirectory = directory,
                size = if (directory) 0L else child.length(),
                modified = child.lastModified(),
                childCount = if (directory) child.list()?.size ?: 0 else 0,
            )
        }
    }

    override fun exists(path: String): Boolean = File(path).exists()

    override fun isDirectory(path: String): Boolean = File(path).isDirectory

    override fun mkdir(path: String): Boolean = File(path).mkdir()

    override fun delete(path: String): Boolean = File(path).deleteRecursively()

    override fun rename(from: String, to: String): Boolean = File(from).renameTo(File(to))

    override fun openRead(path: String): ParcelFileDescriptor? =
        runCatching { ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()

    override fun openWrite(path: String): ParcelFileDescriptor? = runCatching {
        ParcelFileDescriptor.open(
            File(path),
            ParcelFileDescriptor.MODE_WRITE_ONLY or
                ParcelFileDescriptor.MODE_CREATE or
                ParcelFileDescriptor.MODE_TRUNCATE,
        )
    }.getOrNull()
}
