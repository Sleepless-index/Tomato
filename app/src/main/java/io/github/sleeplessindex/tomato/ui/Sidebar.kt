package io.github.sleeplessindex.tomato.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sleeplessindex.tomato.data.Bookmark
import io.github.sleeplessindex.tomato.data.LocalFiles
import io.github.sleeplessindex.tomato.data.Volume
import io.github.sleeplessindex.tomato.ui.theme.TileTone
import io.github.sleeplessindex.tomato.ui.theme.TileTones
import io.github.sleeplessindex.tomato.ui.theme.TomatoColors
import java.io.File

@Composable
fun Sidebar(
    volumes: List<Volume>,
    bookmarks: List<Bookmark>,
    onOpen: (directory: File, volumeRoot: File) -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier.width(304.dp),
        drawerShape = RectangleShape,
        drawerContainerColor = TomatoColors.Background,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            SidebarBanner()
            Section(title = "Storage") {
                volumes.forEachIndexed { index, volume ->
                    if (index > 0) RowDivider()
                    val tone = if (index == 0) TileTones.Phone else TileTones.Card
                    val icon = if (index == 0) Icons.Outlined.PhoneAndroid else Icons.Outlined.SdCard
                    val subtitle = if (volume.totalBytes > 0) {
                        "${LocalFiles.formatSize(volume.freeBytes)} free of ${LocalFiles.formatSize(volume.totalBytes)}"
                    } else {
                        "Storage"
                    }
                    NavRow(
                        icon = icon,
                        tone = tone,
                        title = volume.label,
                        subtitle = subtitle,
                        onClick = { onOpen(volume.root, volume.root) },
                    ) {
                        if (volume.totalBytes > 0) {
                            val used = (volume.totalBytes - volume.freeBytes).toFloat() / volume.totalBytes.toFloat()
                            UsageRing(fraction = used.coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (bookmarks.isNotEmpty()) {
                Section(title = "Bookmarks") {
                    bookmarks.forEachIndexed { index, bookmark ->
                        if (index > 0) RowDivider()
                        NavRow(
                            icon = Icons.Outlined.Folder,
                            tone = TileTones.Folder,
                            title = bookmark.label,
                            subtitle = "Internal storage",
                            onClick = { onOpen(bookmark.directory, bookmark.volumeRoot) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SidebarBanner() {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp + top)
            .clip(RoundedCornerShape(bottomEnd = 24.dp))
            .background(TomatoColors.Banner),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = TomatoColors.BannerShapeA,
                radius = 95.dp.toPx(),
                center = Offset(20.dp.toPx(), 10.dp.toPx()),
            )
            drawCircle(
                color = TomatoColors.BannerShapeB,
                radius = 75.dp.toPx(),
                center = Offset(size.width - 10.dp.toPx(), 5.dp.toPx()),
            )
        }
        Text(
            text = "Tomato",
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by remember { mutableStateOf(true) }
    Column(Modifier.padding(horizontal = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title.uppercase(),
                color = TomatoColors.SectionTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.ChevronRight,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = TomatoColors.SectionTitle,
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TomatoColors.Surface),
                content = content,
            )
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(thickness = 2.dp, color = TomatoColors.Background)
}

@Composable
private fun NavRow(
    icon: ImageVector,
    tone: TileTone,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tone.content,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = TomatoColors.TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun UsageRing(fraction: Float) {
    Canvas(Modifier.size(36.dp)) {
        val strokeWidth = 4.dp.toPx()
        val inset = strokeWidth / 2
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = TomatoColors.Divider,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth),
        )
        drawArc(
            color = TomatoColors.AccentSoft,
            startAngle = -90f,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}
