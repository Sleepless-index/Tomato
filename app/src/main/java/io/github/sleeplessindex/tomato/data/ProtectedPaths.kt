package io.github.sleeplessindex.tomato.data

import android.os.Build
import java.io.File

object ProtectedPaths {
    private val pattern = Regex("^/(storage/emulated/[0-9]+|storage/[^/]+|sdcard|storage/self/primary)/Android/(data|obb)(/.*)?$")

    fun isProtected(file: File, sdk: Int = Build.VERSION.SDK_INT): Boolean {
        if (sdk < Build.VERSION_CODES.R) return false
        return pattern.matches(file.absoluteFile.normalize().path)
    }
}
