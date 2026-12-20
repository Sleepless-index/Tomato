package io.github.sleeplessindex.tomato.shizuku

import android.os.ParcelFileDescriptor
import android.os.RemoteException
import io.github.sleeplessindex.tomato.data.FileEntry
import io.github.sleeplessindex.tomato.data.FileOps
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class ShizukuFileOps(private val obtain: () -> IFileService) : FileOps {
    private fun <T> call(block: (IFileService) -> T): T {
        val service = obtain()
        return try {
            block(service)
        } catch (e: RemoteException) {
            throw IOException("Lost the connection to Shizuku", e)
        } catch (e: SecurityException) {
            throw IOException("Shizuku refused this request", e)
        }
    }

    override fun list(path: String): List<FileEntry> {
        val entries = call<List<RemoteEntry>?> { it.list(path) } ?: throw IOException("Can't read this folder")
        return entries.map { FileEntry(it.name, it.isDirectory, it.size, it.modified, it.childCount) }
    }

    override fun exists(path: String): Boolean = call { it.exists(path) }

    override fun isDirectory(path: String): Boolean = call { it.isDirectory(path) }

    override fun mkdir(path: String): Boolean = call { it.mkdir(path) }

    override fun delete(path: String): Boolean = call { it.delete(path) }

    override fun rename(from: String, to: String): Boolean = call { it.rename(from, to) }

    override fun openRead(path: String): InputStream {
        val descriptor = call<ParcelFileDescriptor?> { it.openRead(path) } ?: throw IOException("Can't read this file")
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor)
    }

    override fun openWrite(path: String): OutputStream {
        val descriptor = call<ParcelFileDescriptor?> { it.openWrite(path) } ?: throw IOException("Can't write this file")
        return ParcelFileDescriptor.AutoCloseOutputStream(descriptor)
    }
}
