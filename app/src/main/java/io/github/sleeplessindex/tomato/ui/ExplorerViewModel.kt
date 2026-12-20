package io.github.sleeplessindex.tomato.ui

import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.sleeplessindex.tomato.data.Clipboard
import io.github.sleeplessindex.tomato.data.Crumb
import io.github.sleeplessindex.tomato.data.FileGateway
import io.github.sleeplessindex.tomato.data.FileItem
import io.github.sleeplessindex.tomato.data.SortOrder
import io.github.sleeplessindex.tomato.shizuku.ShizukuAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PaneState(initialRoot: File, initialDirectory: File) {
    var volumeRoot by mutableStateOf(initialRoot)
    var directory by mutableStateOf(initialDirectory)
    var items by mutableStateOf<List<FileItem>>(emptyList())
    var selected by mutableStateOf<Set<String>>(emptySet())
    var query by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)

    val canGoUp: Boolean get() = directory.path != volumeRoot.path
}

class ExplorerViewModel : ViewModel() {
    private val storageRoot: File = Environment.getExternalStorageDirectory()
    private val gateway = FileGateway(ShizukuAccess.fileOps())

    val panes: List<PaneState> = listOf(
        PaneState(storageRoot, storageRoot),
        PaneState(storageRoot, downloadsOrRoot()),
    )

    var showHidden by mutableStateOf(false)
        private set

    var order by mutableStateOf(SortOrder.Date)
        private set

    var clipboard by mutableStateOf<Clipboard?>(null)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    private fun downloadsOrRoot(): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return if (downloads.isDirectory) downloads else storageRoot
    }

    fun refreshAll() {
        panes.forEach { refresh(it) }
    }

    fun refresh(pane: PaneState) {
        val directory = pane.directory
        val hidden = showHidden
        val sort = order
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { gateway.list(directory, hidden, sort) }
            }
            if (pane.directory != directory) return@launch
            result
                .onSuccess {
                    pane.items = it
                    pane.error = null
                }
                .onFailure {
                    pane.items = emptyList()
                    pane.error = it.message ?: "Can't read this folder"
                }
            val present = pane.items.mapTo(HashSet()) { it.path }
            pane.selected = pane.selected.filterTo(HashSet()) { it in present }
        }
    }

    fun navigate(pane: PaneState, directory: File) {
        pane.directory = directory
        pane.selected = emptySet()
        pane.query = null
        refresh(pane)
    }

    fun openLocation(pane: PaneState, directory: File, volumeRoot: File) {
        pane.volumeRoot = volumeRoot
        navigate(pane, directory)
    }

    fun up(pane: PaneState) {
        if (!pane.canGoUp) return
        val parent = pane.directory.parentFile ?: return
        navigate(pane, parent)
    }

    fun crumbs(pane: PaneState): List<Crumb> {
        val root = pane.volumeRoot
        val label = if (root.path == storageRoot.path) "Internal memory" else root.name.ifEmpty { "Storage" }
        val result = mutableListOf(Crumb(label, root))
        val relative = runCatching { pane.directory.relativeTo(root).path }.getOrDefault("")
        var current = root
        relative.split(File.separatorChar)
            .filter { it.isNotEmpty() && it != "." }
            .forEach { segment ->
                current = File(current, segment)
                result += Crumb(segment, current)
            }
        return result
    }

    fun toggle(pane: PaneState, item: FileItem) {
        pane.selected = if (item.path in pane.selected) pane.selected - item.path else pane.selected + item.path
    }

    fun selectAll(pane: PaneState) {
        pane.selected = pane.items.mapTo(HashSet()) { it.path }
    }

    fun selectedItems(pane: PaneState): List<FileItem> =
        pane.items.filter { it.path in pane.selected }

    fun selectedFiles(pane: PaneState): List<File> =
        selectedItems(pane).map { it.file }

    fun toggleHidden() {
        showHidden = !showHidden
        refreshAll()
    }

    fun changeOrder(newOrder: SortOrder) {
        order = newOrder
        refreshAll()
    }

    fun copySelection(pane: PaneState) = stash(pane, move = false)

    fun cutSelection(pane: PaneState) = stash(pane, move = true)

    private fun stash(pane: PaneState, move: Boolean) {
        val files = selectedFiles(pane)
        if (files.isEmpty()) return
        clipboard = Clipboard(files, move, crumbs(pane).last().label)
        pane.selected = emptySet()
    }

    fun clearClipboard() {
        clipboard = null
    }

    fun paste(pane: PaneState) {
        val clip = clipboard ?: return
        val destination = pane.directory
        viewModelScope.launch {
            val failures = withContext(Dispatchers.IO) {
                clip.files.count { file ->
                    runCatching {
                        if (clip.move) gateway.move(file, destination) else gateway.copy(file, destination)
                    }.isFailure
                }
            }
            if (clip.move) clipboard = null
            message = if (failures == 0) {
                "Pasted ${countLabel(clip.files.size)}"
            } else {
                "$failures of ${clip.files.size} failed"
            }
            refreshAll()
        }
    }

    fun deleteSelected(pane: PaneState) {
        val files = selectedFiles(pane)
        if (files.isEmpty()) return
        viewModelScope.launch {
            val failures = withContext(Dispatchers.IO) { files.count { !runCatching { gateway.delete(it) }.getOrDefault(false) } }
            pane.selected = emptySet()
            message = if (failures == 0) {
                "Deleted ${countLabel(files.size)}"
            } else {
                "$failures of ${files.size} couldn't be deleted"
            }
            refreshAll()
        }
    }

    fun rename(pane: PaneState, item: FileItem, newName: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { gateway.rename(item.file, newName) } }
            pane.selected = emptySet()
            message = result.exceptionOrNull()?.message
            refreshAll()
        }
    }

    fun createFolder(pane: PaneState, name: String) {
        val parent = pane.directory
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { gateway.createFolder(parent, name) } }
            message = result.exceptionOrNull()?.message
            refreshAll()
        }
    }

    suspend fun stage(cacheDir: File, files: List<File>): List<File>? {
        if (files.none { gateway.isRemote(it) }) return files
        val staging = File(cacheDir, "staged")
        val result = withContext(Dispatchers.IO) {
            runCatching {
                staging.deleteRecursively()
                files.map { gateway.stage(it, staging) }
            }
        }
        message = result.exceptionOrNull()?.let { it.message ?: "Couldn't read the file" }
        return result.getOrNull()
    }

    fun consumeMessage() {
        message = null
    }

    private fun countLabel(count: Int): String = if (count == 1) "1 item" else "$count items"
}
