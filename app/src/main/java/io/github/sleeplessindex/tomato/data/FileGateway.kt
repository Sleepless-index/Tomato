package io.github.sleeplessindex.tomato.data

import java.io.File
import java.io.IOException

class FileGateway(
    private val remote: FileOps,
    private val protectedCheck: (File) -> Boolean = { ProtectedPaths.isProtected(it) },
    private val local: FileOps = LocalOps,
) {
    fun isRemote(file: File): Boolean = protectedCheck(file)

    private fun opsFor(file: File): FileOps = if (isRemote(file)) remote else local

    fun list(directory: File, showHidden: Boolean, order: SortOrder): List<FileItem> {
        if (!isRemote(directory)) return LocalFiles.list(directory, showHidden, order)
        val items = remote.list(directory.path)
            .filter { showHidden || !it.name.startsWith(".") }
            .map {
                FileItem(
                    file = File(directory, it.name),
                    name = it.name,
                    isDirectory = it.isDirectory,
                    size = if (it.isDirectory) 0L else it.size,
                    modified = it.modified,
                    childCount = it.childCount,
                    kind = LocalFiles.kindOf(it.name, it.isDirectory),
                )
            }
        return LocalFiles.sort(items, order)
    }

    fun copy(source: File, destinationDir: File): File {
        if (!isRemote(source) && !isRemote(destinationDir)) return LocalFiles.copy(source, destinationDir)
        require(opsFor(destinationDir).isDirectory(destinationDir.path)) { "Destination is not a folder" }
        require(!isSameOrInside(destinationDir, source)) { "Can't copy a folder into itself" }
        val target = uniqueTarget(destinationDir, source.name)
        copyTree(source, target)
        return target
    }

    fun move(source: File, destinationDir: File): File {
        if (!isRemote(source) && !isRemote(destinationDir)) return LocalFiles.move(source, destinationDir)
        require(opsFor(destinationDir).isDirectory(destinationDir.path)) { "Destination is not a folder" }
        if (source.absoluteFile.normalize().parentFile == destinationDir.absoluteFile.normalize()) return source
        require(!isSameOrInside(destinationDir, source)) { "Can't move a folder into itself" }
        if (isRemote(source) && isRemote(destinationDir)) {
            val target = uniqueTarget(destinationDir, source.name)
            if (remote.rename(source.path, target.path)) return target
        }
        val copied = copy(source, destinationDir)
        if (!delete(source)) throw IOException("Couldn't remove the original")
        return copied
    }

    fun delete(file: File): Boolean = opsFor(file).delete(file.path)

    fun rename(file: File, newName: String): File {
        if (!isRemote(file)) return LocalFiles.rename(file, newName)
        val name = LocalFiles.validName(newName)
        if (name == file.name) return file
        val target = File(file.parentFile, name)
        require(!remote.exists(target.path)) { "\"$name\" already exists" }
        check(remote.rename(file.path, target.path)) { "Couldn't rename" }
        return target
    }

    fun createFolder(parent: File, name: String): File {
        if (!isRemote(parent)) return LocalFiles.createFolder(parent, name)
        val valid = LocalFiles.validName(name)
        val target = File(parent, valid)
        require(!remote.exists(target.path)) { "\"$valid\" already exists" }
        check(remote.mkdir(target.path)) { "Couldn't create the folder" }
        return target
    }

    fun stage(file: File, stagingDir: File): File {
        if (!isRemote(file) || remote.isDirectory(file.path)) return file
        check(stagingDir.isDirectory || stagingDir.mkdirs()) { "Couldn't prepare a temporary folder" }
        val target = LocalFiles.uniqueTarget(stagingDir, file.name)
        remote.openRead(file.path).use { input ->
            local.openWrite(target.path).use { output -> input.copyTo(output) }
        }
        return target
    }

    private fun uniqueTarget(directory: File, name: String): File =
        LocalFiles.uniqueTarget(directory, name) { opsFor(it).exists(it.path) }

    private fun copyTree(source: File, target: File) {
        val from = opsFor(source)
        val to = opsFor(target)
        if (from.isDirectory(source.path)) {
            check(to.mkdir(target.path)) { "Copy failed" }
            from.list(source.path).forEach { copyTree(File(source, it.name), File(target, it.name)) }
        } else {
            from.openRead(source.path).use { input ->
                to.openWrite(target.path).use { output -> input.copyTo(output) }
            }
        }
    }

    private fun isSameOrInside(child: File, parent: File): Boolean {
        val childPath = child.absoluteFile.normalize().path
        val parentPath = parent.absoluteFile.normalize().path
        return childPath == parentPath || childPath.startsWith(parentPath + File.separator)
    }
}
