package io.github.sleeplessindex.tomato.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.sleeplessindex.tomato.data.FileItem
import io.github.sleeplessindex.tomato.data.FileKind
import io.github.sleeplessindex.tomato.data.LocalFiles
import io.github.sleeplessindex.tomato.data.ProtectedPaths
import io.github.sleeplessindex.tomato.data.SortOrder
import io.github.sleeplessindex.tomato.shizuku.ShizukuAccess
import io.github.sleeplessindex.tomato.shizuku.ShizukuStatus
import io.github.sleeplessindex.tomato.ui.theme.TomatoColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SelectAllTint = Color(0xFFCDBFFF)

@Composable
fun PaneScreen(vm: ExplorerViewModel, pane: PaneState, onMenu: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visible = remember(pane.items, pane.query) {
        val needle = pane.query?.trim().orEmpty()
        if (needle.isEmpty()) pane.items else pane.items.filter { it.name.contains(needle, ignoreCase = true) }
    }
    val groups = remember(visible, vm.order) {
        LocalFiles.group(visible, vm.order, System.currentTimeMillis())
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        PaneHeader(vm, pane, onMenu)
        Breadcrumbs(vm, pane)
        HorizontalDivider(color = TomatoColors.Divider)
        if (visible.isEmpty()) {
            val needsShizuku = pane.error != null &&
                ProtectedPaths.isProtected(pane.directory) &&
                ShizukuAccess.status != ShizukuStatus.Ready
            val text = when {
                pane.error != null -> pane.error.orEmpty()
                !pane.query.isNullOrBlank() -> "No matches"
                else -> "This folder is empty"
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (needsShizuku) {
                    ShizukuPrompt(ShizukuAccess.status)
                } else {
                    Text(text, color = TomatoColors.TextMuted, fontSize = 15.sp)
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 168.dp)) {
                groups.forEachIndexed { index, group ->
                    if (group.title.isNotEmpty()) {
                        item(key = "header:${group.title}") { GroupHeader(group.title) }
                    }
                    items(group.items, key = { it.path }) { item ->
                        FileRow(
                            item = item,
                            selected = item.path in pane.selected,
                            onClick = {
                                if (pane.selected.isNotEmpty()) {
                                    vm.toggle(pane, item)
                                } else if (item.isDirectory) {
                                    vm.navigate(pane, item.file)
                                } else {
                                    scope.launch {
                                        vm.stage(context.cacheDir, listOf(item.file))
                                            ?.firstOrNull()
                                            ?.let { FileActions.open(context, it) }
                                    }
                                }
                            },
                            onLongClick = { vm.toggle(pane, item) },
                        )
                    }
                    if (index < groups.lastIndex) {
                        item(key = "divider:${group.title}") {
                            HorizontalDivider(color = TomatoColors.Divider)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShizukuPrompt(status: ShizukuStatus) {
    val context = LocalContext.current
    val (message, action) = when (status) {
        ShizukuStatus.Unavailable -> "Android/data needs Shizuku. Start the Shizuku service, then come back." to "Open Shizuku"
        ShizukuStatus.NeedsPermission -> "Allow Tomato in Shizuku to browse Android/data." to "Grant access"
        else -> "Connecting to Shizuku" to null
    }
    Column(
        modifier = Modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(message, color = TomatoColors.TextMuted, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (action != null) {
            Button(
                onClick = {
                    if (status == ShizukuStatus.Unavailable) {
                        if (!ShizukuAccess.launchShizuku(context)) {
                            Toast.makeText(context, "Shizuku isn't installed", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        ShizukuAccess.requestPermission()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TomatoColors.Accent,
                    contentColor = Color.White,
                ),
            ) {
                Text(action)
            }
        }
    }
}

@Composable
private fun PaneHeader(vm: ExplorerViewModel, pane: PaneState, onMenu: () -> Unit) {
    val selecting = pane.selected.isNotEmpty()
    val searching = pane.query != null
    Surface(
        color = if (selecting) TomatoColors.AccentContainer else TomatoColors.Surface,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(56.dp),
    ) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                selecting -> SelectionHeader(vm, pane)
                searching -> SearchHeader(pane)
                else -> NormalHeader(vm, pane, onMenu)
            }
        }
    }
}

@Composable
private fun RowScope.NormalHeader(vm: ExplorerViewModel, pane: PaneState, onMenu: () -> Unit) {
    IconButton(onClick = onMenu) {
        Icon(Icons.Outlined.Menu, contentDescription = "Open menu", tint = TomatoColors.AccentSoft)
    }
    Column(Modifier.weight(1f).padding(start = 4.dp)) {
        Text(
            text = "My Files",
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Text(
            text = summary(pane.items),
            color = TomatoColors.TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
    IconButton(onClick = { pane.query = "" }) {
        Icon(Icons.Outlined.Search, contentDescription = "Search", tint = TomatoColors.AccentSoft)
    }
    OverflowMenu(vm)
}

@Composable
private fun RowScope.SelectionHeader(vm: ExplorerViewModel, pane: PaneState) {
    IconButton(onClick = { pane.selected = emptySet() }) {
        Icon(Icons.Outlined.Close, contentDescription = "Clear selection", tint = Color.White)
    }
    Text(
        text = "${pane.selected.size} selected",
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.weight(1f).padding(start = 4.dp),
    )
    IconButton(onClick = { vm.selectAll(pane) }) {
        Icon(Icons.Outlined.SelectAll, contentDescription = "Select all", tint = SelectAllTint)
    }
}

@Composable
private fun RowScope.SearchHeader(pane: PaneState) {
    val focusRequester = remember { FocusRequester() }
    IconButton(onClick = { pane.query = null }) {
        Icon(Icons.Outlined.Close, contentDescription = "Close search", tint = TomatoColors.AccentSoft)
    }
    BasicTextField(
        value = pane.query.orEmpty(),
        onValueChange = { pane.query = it },
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
        cursorBrush = SolidColor(TomatoColors.AccentSoft),
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 4.dp)
            .focusRequester(focusRequester),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (pane.query.isNullOrEmpty()) {
                    Text("Search in this folder", color = TomatoColors.TextMuted, fontSize = 18.sp)
                }
                inner()
            }
        },
    )
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

@Composable
private fun OverflowMenu(vm: ExplorerViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "More options", tint = TomatoColors.AccentSoft)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Show hidden files") },
                trailingIcon = { if (vm.showHidden) Icon(Icons.Outlined.Check, contentDescription = null) },
                onClick = {
                    vm.toggleHidden()
                    open = false
                },
            )
            HorizontalDivider(color = TomatoColors.Divider)
            SortOrder.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text("Sort by ${option.label.lowercase(Locale.ROOT)}") },
                    trailingIcon = { if (vm.order == option) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        vm.changeOrder(option)
                        open = false
                    },
                )
            }
            HorizontalDivider(color = TomatoColors.Divider)
            DropdownMenuItem(
                text = { Text("Refresh") },
                onClick = {
                    vm.refreshAll()
                    open = false
                },
            )
        }
    }
}

@Composable
private fun Breadcrumbs(vm: ExplorerViewModel, pane: PaneState) {
    val crumbs = remember(pane.directory, pane.volumeRoot) { vm.crumbs(pane) }
    val scroll = rememberScrollState()
    LaunchedEffect(crumbs) { scroll.animateScrollTo(scroll.maxValue) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .horizontalScroll(scroll)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEachIndexed { index, crumb ->
            if (index > 0) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = TomatoColors.TextFaint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = crumb.label.uppercase(Locale.ROOT),
                color = if (index == crumbs.lastIndex) TomatoColors.AccentSoft else TomatoColors.TextFaint,
                fontSize = 14.sp,
                fontWeight = if (index == crumbs.lastIndex) FontWeight.Medium else FontWeight.Normal,
                letterSpacing = 0.3.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { vm.navigate(pane, crumb.file) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun GroupHeader(title: String) {
    Box(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterStart) {
        Text(text = title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(item: FileItem, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val tone = item.kind.tone()
    val tileShape: Shape = if (selected) CircleShape else RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) TomatoColors.AccentContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(tileShape)
                .background(if (selected) TomatoColors.Accent else tone.container),
            contentAlignment = Alignment.Center,
        ) {
            when {
                selected -> Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                item.kind == FileKind.Image && !ProtectedPaths.isProtected(item.file) -> AsyncImage(
                    model = item.file,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Icon(
                    imageVector = item.kind.icon(),
                    contentDescription = null,
                    tint = tone.content,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (item.isDirectory) itemsLabel(item.childCount) else LocalFiles.formatSize(item.size),
                    color = TomatoColors.TextMuted,
                    fontSize = 13.sp,
                )
                Text(
                    text = formatDate(item.modified),
                    color = TomatoColors.TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

private val sameYearFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
private val otherYearFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

private fun formatDate(millis: Long): String {
    val dateTime = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val format = if (dateTime.year == ZonedDateTime.now().year) sameYearFormat else otherYearFormat
    return format.format(dateTime)
}

private fun itemsLabel(count: Int): String = if (count == 1) "1 item" else "$count items"

private fun summary(items: List<FileItem>): String {
    val folders = items.count { it.isDirectory }
    val files = items.size - folders
    val parts = mutableListOf<String>()
    if (folders > 0) parts += if (folders == 1) "1 folder" else "$folders folders"
    if (files > 0) parts += if (files == 1) "1 file" else "$files files"
    return if (parts.isEmpty()) "Empty" else parts.joinToString(", ")
}
