package io.github.sleeplessindex.tomato.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.sleeplessindex.tomato.data.FileKind
import io.github.sleeplessindex.tomato.ui.theme.TileTone
import io.github.sleeplessindex.tomato.ui.theme.TileTones

fun FileKind.tone(): TileTone = when (this) {
    FileKind.Folder -> TileTones.Folder
    FileKind.Image -> TileTones.Image
    FileKind.Video -> TileTones.Video
    FileKind.Audio -> TileTones.Audio
    FileKind.Document -> TileTones.Document
    FileKind.Archive -> TileTones.Archive
    FileKind.Code -> TileTones.Code
    FileKind.Other -> TileTones.Other
}

fun FileKind.icon(): ImageVector = when (this) {
    FileKind.Folder -> Icons.Outlined.Folder
    FileKind.Image -> Icons.Outlined.Image
    FileKind.Video -> Icons.Outlined.Movie
    FileKind.Audio -> Icons.Outlined.MusicNote
    FileKind.Document -> Icons.Outlined.Description
    FileKind.Archive -> Icons.Outlined.FolderZip
    FileKind.Code -> Icons.Outlined.Code
    FileKind.Other -> Icons.Outlined.InsertDriveFile
}
