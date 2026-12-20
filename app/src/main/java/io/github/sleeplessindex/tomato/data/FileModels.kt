package io.github.sleeplessindex.tomato.data

import java.io.File

enum class FileKind { Folder, Image, Video, Audio, Document, Archive, Code, Other }

enum class SortOrder(val label: String) {
    Date("Date"),
    Name("Name"),
    Size("Size"),
}

data class FileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val childCount: Int,
    val kind: FileKind,
) {
    val path: String get() = file.absolutePath
}

data class DateGroup(val title: String, val items: List<FileItem>)

data class Clipboard(val files: List<File>, val move: Boolean, val sourceLabel: String)

data class Crumb(val label: String, val file: File)

data class Volume(val label: String, val root: File, val totalBytes: Long, val freeBytes: Long)

data class Bookmark(val label: String, val directory: File, val volumeRoot: File)
