package io.github.sleeplessindex.tomato.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sleeplessindex.tomato.data.Clipboard
import io.github.sleeplessindex.tomato.data.FileItem
import io.github.sleeplessindex.tomato.data.Volumes
import io.github.sleeplessindex.tomato.shizuku.ShizukuAccess
import io.github.sleeplessindex.tomato.shizuku.ShizukuStatus
import io.github.sleeplessindex.tomato.ui.theme.TomatoColors
import kotlinx.coroutines.launch

private sealed interface ExplorerDialog {
    data object NewFolder : ExplorerDialog
    data class Rename(val item: FileItem) : ExplorerDialog
    data class Delete(val count: Int) : ExplorerDialog
}

@Composable
fun Explorer(vm: ExplorerViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val pagerState = rememberPagerState(pageCount = { vm.panes.size })
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<ExplorerDialog?>(null) }
    val volumes = remember { Volumes.discover(context) }
    val bookmarks = remember { Volumes.bookmarks() }
    val pane = vm.panes[pagerState.currentPage]
    val clipboard = vm.clipboard
    val showActionBar = pane.selected.isNotEmpty()
    val showPasteBar = !showActionBar && clipboard != null

    LaunchedEffect(Unit) { vm.refreshAll() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ShizukuAccess.refresh() }

    LaunchedEffect(ShizukuAccess.status) {
        if (ShizukuAccess.status == ShizukuStatus.Ready) vm.refreshAll()
    }

    LaunchedEffect(vm.message) {
        val text = vm.message
        if (text != null) {
            snackbar.showSnackbar(text)
            vm.consumeMessage()
        }
    }

    val canHandleBack = drawerState.isOpen || pane.selected.isNotEmpty() || pane.canGoUp || pagerState.currentPage > 0
    BackHandler(enabled = canHandleBack) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            pane.selected.isNotEmpty() -> pane.selected = emptySet()
            pane.canGoUp -> vm.up(pane)
            else -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            Sidebar(
                volumes = volumes,
                bookmarks = bookmarks,
                onOpen = { directory, volumeRoot ->
                    vm.openLocation(pane, directory, volumeRoot)
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(TomatoColors.Background),
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                PaneScreen(
                    vm = vm,
                    pane = vm.panes[page],
                    onMenu = { scope.launch { drawerState.open() } },
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (showActionBar || showPasteBar) 16.dp else 40.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PageDots(
                    count = vm.panes.size,
                    current = pagerState.currentPage,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                if (showActionBar) {
                    val single = vm.selectedItems(pane).singleOrNull()
                    ActionBar(
                        onCopy = { vm.copySelection(pane) },
                        onMove = { vm.cutSelection(pane) },
                        onShare = {
                            scope.launch {
                                vm.stage(context.cacheDir, vm.selectedFiles(pane))
                                    ?.let { FileActions.share(context, it) }
                            }
                        },
                        onRename = single?.let { item -> { dialog = ExplorerDialog.Rename(item) } },
                        onDelete = { dialog = ExplorerDialog.Delete(pane.selected.size) },
                    )
                } else if (clipboard != null) {
                    PasteBar(
                        clipboard = clipboard,
                        onClear = { vm.clearClipboard() },
                        onPaste = { vm.paste(pane) },
                    )
                }
            }

            if (!showActionBar && !showPasteBar) {
                FloatingActionButton(
                    onClick = { dialog = ExplorerDialog.NewFolder },
                    containerColor = TomatoColors.Accent,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New folder")
                }
            }

            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp),
            )
        }
    }

    when (val active = dialog) {
        null -> Unit
        ExplorerDialog.NewFolder -> NameDialog(
            title = "New folder",
            initial = "",
            confirm = "Create",
            onConfirm = { name ->
                vm.createFolder(pane, name)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is ExplorerDialog.Rename -> NameDialog(
            title = "Rename",
            initial = active.item.name,
            confirm = "Rename",
            onConfirm = { name ->
                vm.rename(pane, active.item, name)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is ExplorerDialog.Delete -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = TomatoColors.SurfaceHigh,
            title = { Text(if (active.count == 1) "Delete 1 item?" else "Delete ${active.count} items?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteSelected(pane)
                        dialog = null
                    },
                ) {
                    Text("Delete", color = TomatoColors.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TomatoColors.SurfaceHigh,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
                Text(confirm)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { index ->
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (index == current) TomatoColors.AccentSoft else TomatoColors.DotInactive),
            )
        }
    }
}

@Composable
private fun ActionBar(
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    Surface(
        color = TomatoColors.SurfaceHigh,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth().height(64.dp),
    ) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BarAction(Icons.Outlined.ContentCopy, "Copy", Color.White, onCopy)
            BarAction(Icons.Outlined.ContentCut, "Move", Color.White, onMove)
            BarAction(Icons.Outlined.Share, "Share", Color.White, onShare)
            if (onRename != null) {
                BarAction(Icons.Outlined.DriveFileRenameOutline, "Rename", Color.White, onRename)
            }
            BarAction(Icons.Outlined.Delete, "Delete", TomatoColors.Danger, onDelete)
        }
    }
}

@Composable
private fun RowScope.BarAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(text = label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun PasteBar(clipboard: Clipboard, onClear: () -> Unit, onPaste: () -> Unit) {
    val count = clipboard.files.size
    Surface(
        color = TomatoColors.SurfaceHigh,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth().height(64.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TomatoColors.AccentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (clipboard.move) Icons.Outlined.ContentCut else Icons.Outlined.ContentCopy,
                    contentDescription = null,
                    tint = TomatoColors.AccentSoft,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (count == 1) "1 item" else "$count items",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${if (clipboard.move) "Cut" else "Copied"} from ${clipboard.sourceLabel}",
                    color = TomatoColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear clipboard", tint = TomatoColors.TextMuted)
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TomatoColors.Accent)
                    .clickable(onClick = onPaste),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste", tint = Color.White)
            }
        }
    }
}
