package io.github.sleeplessindex.tomato.data

import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

object LocalFiles {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif")
    private val videoExtensions = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v")
    private val audioExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus", "wma")
    private val documentExtensions =
        setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "rtf", "odt", "csv", "epub")
    private val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "apk")
    private val codeExtensions = setOf(
        "kt", "java", "js", "ts", "json", "xml", "html", "css", "py", "rs", "go", "c", "cpp", "h",
        "sh", "yml", "yaml", "toml", "gpx", "sha256", "gradle", "kts",
    )

    fun kindOf(file: File): FileKind = kindOf(file.name, file.isDirectory)

    fun kindOf(name: String, isDirectory: Boolean): FileKind {
        if (isDirectory) return FileKind.Folder
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (extension) {
            in imageExtensions -> FileKind.Image
            in videoExtensions -> FileKind.Video
            in audioExtensions -> FileKind.Audio
            in documentExtensions -> FileKind.Document
            in archiveExtensions -> FileKind.Archive
            in codeExtensions -> FileKind.Code
            else -> FileKind.Other
        }
    }

    fun toItem(file: File): FileItem {
        val directory = file.isDirectory
        return FileItem(
            file = file,
            name = file.name,
            isDirectory = directory,
            size = if (directory) 0L else file.length(),
            modified = file.lastModified(),
            childCount = if (directory) file.list()?.size ?: 0 else 0,
            kind = kindOf(file),
        )
    }

    fun list(directory: File, showHidden: Boolean, order: SortOrder): List<FileItem> {
        val children = directory.listFiles() ?: throw IOException("Can't read this folder")
        val items = children
            .filter { showHidden || !it.name.startsWith(".") }
            .map { toItem(it) }
        return sort(items, order)
    }

    fun sort(items: List<FileItem>, order: SortOrder): List<FileItem> = when (order) {
        SortOrder.Date -> items.sortedByDescending { it.modified }
        SortOrder.Name -> items.sortedWith(
            compareByDescending<FileItem> { it.isDirectory }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )
        SortOrder.Size -> items.sortedWith(
            compareByDescending<FileItem> { it.isDirectory }
                .thenByDescending { it.size },
        )
    }

    fun bucketOf(modified: Long, now: Long, zone: ZoneId): String {
        val date = Instant.ofEpochMilli(modified).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today)
        return when {
            days <= 0L -> "Today"
            days == 1L -> "Yesterday"
            days < 7L -> "This week"
            days < 30L -> "This month"
            else -> "Earlier"
        }
    }

    fun group(
        items: List<FileItem>,
        order: SortOrder,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DateGroup> {
        if (items.isEmpty()) return emptyList()
        if (order != SortOrder.Date) return listOf(DateGroup("", items))
        return items
            .groupBy { bucketOf(it.modified, now, zone) }
            .map { (title, grouped) -> DateGroup(title, grouped) }
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024
        var index = 0
        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }
        val pattern = if (value >= 100) "%.0f" else "%.1f"
        return String.format(Locale.US, pattern, value) + " " + units[index]
    }

    fun uniqueTarget(directory: File, name: String, exists: (File) -> Boolean = { it.exists() }): File {
        val first = File(directory, name)
        if (!exists(first)) return first
        val parsed = File(name)
        var base = parsed.nameWithoutExtension
        var extension = parsed.extension.let { if (it.isEmpty()) "" else ".$it" }
        if (base.isEmpty()) {
            base = name
            extension = ""
        }
        var counter = 1
        while (true) {
            val candidate = File(directory, "$base ($counter)$extension")
            if (!exists(candidate)) return candidate
            counter++
        }
    }

    fun copy(source: File, destinationDir: File): File {
        require(destinationDir.isDirectory) { "Destination is not a folder" }
        require(!isSameOrInside(destinationDir, source)) { "Can't copy a folder into itself" }
        val target = uniqueTarget(destinationDir, source.name)
        if (source.isDirectory) {
            check(source.copyRecursively(target)) { "Copy failed" }
        } else {
            source.copyTo(target)
        }
        return target
    }

    fun move(source: File, destinationDir: File): File {
        require(destinationDir.isDirectory) { "Destination is not a folder" }
        if (source.canonicalFile.parentFile == destinationDir.canonicalFile) return source
        require(!isSameOrInside(destinationDir, source)) { "Can't move a folder into itself" }
        val target = uniqueTarget(destinationDir, source.name)
        if (source.renameTo(target)) return target
        val copied = copy(source, destinationDir)
        if (!delete(source)) throw IOException("Couldn't remove the original")
        return copied
    }

    fun delete(file: File): Boolean = file.deleteRecursively()

    fun rename(file: File, newName: String): File {
        val name = validName(newName)
        if (name == file.name) return file
        val target = File(file.parentFile, name)
        require(!target.exists()) { "\"$name\" already exists" }
        check(file.renameTo(target)) { "Couldn't rename" }
        return target
    }

    fun createFolder(parent: File, name: String): File {
        val valid = validName(name)
        val target = File(parent, valid)
        require(!target.exists()) { "\"$valid\" already exists" }
        check(target.mkdir()) { "Couldn't create the folder" }
        return target
    }

    fun validName(raw: String): String {
        val name = raw.trim()
        require(name.isNotEmpty() && !name.contains('/') && name != "." && name != "..") { "Invalid name" }
        return name
    }

    private fun isSameOrInside(child: File, parent: File): Boolean {
        val childPath = child.canonicalFile
        val parentPath = parent.canonicalFile
        return childPath == parentPath || childPath.path.startsWith(parentPath.path + File.separator)
    }
}
