package io.github.sleeplessindex.tomato.data

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

data class FileEntry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val childCount: Int,
)

interface FileOps {
    fun list(path: String): List<FileEntry>
    fun exists(path: String): Boolean
    fun isDirectory(path: String): Boolean
    fun mkdir(path: String): Boolean
    fun delete(path: String): Boolean
    fun rename(from: String, to: String): Boolean
    fun openRead(path: String): InputStream
    fun openWrite(path: String): OutputStream
}

object LocalOps : FileOps {
    override fun list(path: String): List<FileEntry> {
        val children = File(path).listFiles() ?: throw IOException("Can't read this folder")
        return children.map { child ->
            val directory = child.isDirectory
            FileEntry(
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

    override fun openRead(path: String): InputStream = FileInputStream(path)

    override fun openWrite(path: String): OutputStream = FileOutputStream(path)
}
