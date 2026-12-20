package io.github.sleeplessindex.tomato.shizuku

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class RemoteEntry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val childCount: Int,
) : Parcelable
